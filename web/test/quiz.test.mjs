import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import {
  APP_ID,
  CATEGORIES,
  parseQuestionFile,
  planSession,
  recordAnswer,
  statsByCategory,
  overallStats,
  accuracyPercent,
  encodeBackup,
  decodeBackup,
} from "../quiz.mjs";

const sample = readFileSync(new URL("../../app/src/main/assets/sample_questions.json", import.meta.url), "utf8");

const question = (id, category, answerIndex = 0) => ({
  id,
  category,
  text: `${id} の問題`,
  choices: ["a", "b", "c", "d"],
  answerIndex,
  explanation: "",
  source: "",
  reviewed: false,
});

const file = (questions) => JSON.stringify({ schemaVersion: 1, app: "cad2-quiz-questions", questions });

test("同梱の問題を読み込める", () => {
  const result = parseQuestionFile(sample);
  assert.equal(result.ok, true, JSON.stringify(result.errors));
  assert.equal(result.questions.length, 100);
  for (const c of CATEGORIES) {
    assert.equal(result.questions.filter((q) => q.category === c.id).length, 25, c.id);
  }
});

test("壊れた問題は理由つきで読み込まない", () => {
  assert.deepEqual(parseQuestionFile("{"), { ok: false, errors: ["JSONとして読み込めません"] });
  const bad = parseQuestionFile(
    file([
      { ...question("x-1", "concept"), choices: ["a", "b", "c"] },
      { ...question("x-2", "concept"), answerIndex: 4 },
      { ...question("x-2", "unknown") },
    ]),
  );
  assert.equal(bad.ok, false);
  assert.deepEqual(bad.errors, [
    "問題1（x-1）: choices は空でない文字列を4個にしてください",
    "問題2（x-2）: answerIndex は0〜3の整数にしてください",
    "問題3: id「x-2」が重複しています",
    "問題3（x-2）: category が不正です",
  ]);
  const wrongApp = parseQuestionFile(JSON.stringify({ schemaVersion: 2, app: "other", questions: [] }));
  assert.deepEqual(wrongApp.errors, ['app は "cad2-quiz-questions" である必要があります', "新しい形式（schemaVersion 2）には対応していません"]);
});

test("分野を選ぶとその分野から最大10問を出題する", () => {
  const questions = [
    ...Array.from({ length: 12 }, (_, i) => question(`concept-${i}`, "concept")),
    ...Array.from({ length: 3 }, (_, i) => question(`data-${i}`, "data")),
  ];
  const concept = planSession(questions, {}, { category: "concept" });
  assert.equal(concept.length, 10);
  assert.ok(concept.every((q) => q.category === "concept"));
  assert.equal(new Set(concept.map((q) => q.id)).size, 10);
  assert.equal(planSession(questions, {}, { category: "data" }).length, 3);
  assert.equal(planSession(questions, {}, {}).length, 10);
});

test("復習待ちだけを選ぶと直近が不正解の問題だけが出る", () => {
  const questions = [question("a", "concept"), question("b", "concept"), question("c", "modeling")];
  let progress = {};
  progress.a = recordAnswer(undefined, "a", false, 1);
  progress.b = recordAnswer(undefined, "b", true, 1);
  progress.c = recordAnswer(undefined, "c", false, 1);
  assert.deepEqual(planSession(questions, progress, { reviewOnly: true }).map((q) => q.id).sort(), ["a", "c"]);
  assert.deepEqual(planSession(questions, progress, { category: "concept", reviewOnly: true }).map((q) => q.id), ["a"]);
  progress.a = recordAnswer(progress.a, "a", true, 2);
  assert.deepEqual(progress.a, { questionId: "a", lastCorrect: true, attempts: 2, correctCount: 1, lastAnsweredAt: 2 });
  assert.deepEqual(planSession(questions, progress, { category: "concept", reviewOnly: true }), []);
});

test("分野別と全体の正答率・復習待ちを数える", () => {
  const questions = [question("a", "concept"), question("b", "concept"), question("c", "modeling")];
  const progress = {
    a: { questionId: "a", lastCorrect: false, attempts: 3, correctCount: 1, lastAnsweredAt: 1 },
    c: { questionId: "c", lastCorrect: true, attempts: 1, correctCount: 1, lastAnsweredAt: 1 },
  };
  const stats = statsByCategory(questions, progress);
  assert.deepEqual(stats[0], { category: "concept", total: 2, attempts: 3, correct: 1, reviewPending: 1 });
  const overall = overallStats(stats);
  assert.deepEqual(overall, { category: null, total: 3, attempts: 4, correct: 2, reviewPending: 1 });
  assert.equal(accuracyPercent(overall), 50);
  assert.equal(accuracyPercent(stats[2]), null);
});

test("学習データは書き出して読み込むと元に戻る", () => {
  const progress = {
    b: { questionId: "b", lastCorrect: true, attempts: 2, correctCount: 2, lastAnsweredAt: 1733400000000 },
    a: { questionId: "a", lastCorrect: false, attempts: 1, correctCount: 0, lastAnsweredAt: 1733400000001 },
  };
  const text = encodeBackup(progress, 1733400000002);
  const parsed = JSON.parse(text);
  assert.equal(parsed.app, APP_ID);
  assert.equal(parsed.schemaVersion, 1);
  assert.deepEqual(parsed.progress.map((p) => p.questionId), ["a", "b"]);
  assert.deepEqual(decodeBackup(text), { ok: true, progress });
});

test("Android 版の書き出し形式を読み込める", () => {
  const android = `{
    "schemaVersion": 1,
    "app": "io.github.u3ryuta.cad2quiz",
    "exportedAt": 1733400000000,
    "progress": [
        {
            "questionId": "concept-0001",
            "lastCorrect": false,
            "attempts": 2,
            "correctCount": 1,
            "lastAnsweredAt": 1733400000000
        }
    ]
}`;
  const result = decodeBackup(android);
  assert.equal(result.ok, true);
  assert.equal(result.progress["concept-0001"].attempts, 2);
});

test("壊れた学習データは理由つきで読み込まない", () => {
  const wrap = (progress, extra = {}) => JSON.stringify({ schemaVersion: 1, app: APP_ID, progress, ...extra });
  const row = { questionId: "a", lastCorrect: true, attempts: 1, correctCount: 1, lastAnsweredAt: 1 };
  assert.equal(decodeBackup(wrap([row], { app: "other" })).error, "このアプリの学習データではありません");
  assert.equal(decodeBackup(wrap([row], { schemaVersion: 2 })).error, "新しい形式（schemaVersion 2）には対応していません");
  assert.equal(decodeBackup(wrap([row, row])).error, "履歴2: questionId「a」が重複しています");
  assert.equal(decodeBackup(wrap([{ ...row, attempts: 0 }])).error, "履歴1: attempts は1以上の整数にしてください");
  assert.equal(decodeBackup(wrap([{ ...row, correctCount: 2 }])).error, "履歴1: correctCount は0〜attemptsの整数にしてください");
  assert.equal(decodeBackup(wrap([{ ...row, lastAnsweredAt: "1" }])).error, "履歴1: lastAnsweredAt が不正です");
});
