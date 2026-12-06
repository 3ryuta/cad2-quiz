export const APP_ID = "io.github.u3ryuta.cad2quiz";
export const QUESTION_APP = "cad2-quiz-questions";
export const SCHEMA_VERSION = 1;
export const CHOICE_COUNT = 4;
export const DEFAULT_COUNT = 10;

export const CATEGORIES = [
  { id: "concept", label: "CADの概念" },
  { id: "modeling", label: "機能とモデリング手法" },
  { id: "data", label: "データ管理と周辺知識" },
  { id: "utilization", label: "データの活用" },
];

const isObject = (v) => v !== null && typeof v === "object" && !Array.isArray(v);
const nonBlank = (v) => typeof v === "string" && v.trim() !== "";
const isInt = (v) => typeof v === "number" && Number.isInteger(v);

export function categoryLabel(id) {
  return CATEGORIES.find((c) => c.id === id)?.label ?? id;
}

export function parseQuestionFile(text) {
  let root;
  try {
    root = JSON.parse(text);
  } catch {
    return { ok: false, errors: ["JSONとして読み込めません"] };
  }
  if (!isObject(root)) return { ok: false, errors: ["JSONの最上位がオブジェクトではありません"] };
  const errors = [];
  if (root.app !== QUESTION_APP) errors.push(`app は "${QUESTION_APP}" である必要があります`);
  if (!isInt(root.schemaVersion)) errors.push("schemaVersion がありません");
  else if (root.schemaVersion < 1) errors.push("schemaVersion が不正です");
  else if (root.schemaVersion > SCHEMA_VERSION) errors.push(`新しい形式（schemaVersion ${root.schemaVersion}）には対応していません`);
  if (!Array.isArray(root.questions)) errors.push("questions の配列がありません");
  if (errors.length > 0) return { ok: false, errors };

  const questions = [];
  const seen = new Set();
  root.questions.forEach((q, index) => {
    const label = `問題${index + 1}`;
    if (!isObject(q)) {
      errors.push(`${label}: オブジェクトではありません`);
      return;
    }
    const id = nonBlank(q.id) ? q.id : null;
    if (id === null) errors.push(`${label}: id がありません`);
    else if (seen.has(id)) errors.push(`${label}: id「${id}」が重複しています`);
    else seen.add(id);
    const name = id !== null ? `${label}（${id}）` : label;
    const categoryOk = CATEGORIES.some((c) => c.id === q.category);
    if (!categoryOk) errors.push(`${name}: category が不正です`);
    const textOk = nonBlank(q.text);
    if (!textOk) errors.push(`${name}: text がありません`);
    const choicesOk = Array.isArray(q.choices) && q.choices.length === CHOICE_COUNT && q.choices.every(nonBlank);
    if (!choicesOk) errors.push(`${name}: choices は空でない文字列を${CHOICE_COUNT}個にしてください`);
    const answerOk = isInt(q.answerIndex) && q.answerIndex >= 0 && q.answerIndex < CHOICE_COUNT;
    if (!answerOk) errors.push(`${name}: answerIndex は0〜${CHOICE_COUNT - 1}の整数にしてください`);
    if (id !== null && categoryOk && textOk && choicesOk && answerOk) {
      questions.push({
        id,
        category: q.category,
        text: q.text,
        choices: [...q.choices],
        answerIndex: q.answerIndex,
        explanation: typeof q.explanation === "string" ? q.explanation : "",
        source: typeof q.source === "string" ? q.source : "",
        reviewed: q.reviewed === true,
      });
    }
  });
  return errors.length === 0 ? { ok: true, questions } : { ok: false, errors };
}

export function shuffle(items, random = Math.random) {
  const result = [...items];
  for (let i = result.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [result[i], result[j]] = [result[j], result[i]];
  }
  return result;
}

export function planSession(questions, progress, { category = null, reviewOnly = false, count = DEFAULT_COUNT, random = Math.random } = {}) {
  const pool = questions
    .filter((q) => category === null || q.category === category)
    .filter((q) => !reviewOnly || progress[q.id]?.lastCorrect === false);
  return shuffle(pool, random).slice(0, count);
}

export function recordAnswer(prev, questionId, correct, now) {
  return {
    questionId,
    lastCorrect: correct,
    attempts: (prev?.attempts ?? 0) + 1,
    correctCount: (prev?.correctCount ?? 0) + (correct ? 1 : 0),
    lastAnsweredAt: now,
  };
}

export function accuracyPercent(stats) {
  return stats.attempts === 0 ? null : Math.round((stats.correct * 100) / stats.attempts);
}

export function statsByCategory(questions, progress) {
  return CATEGORIES.map((c) => {
    const inCategory = questions.filter((q) => q.category === c.id);
    const rows = inCategory.map((q) => progress[q.id]).filter(Boolean);
    return {
      category: c.id,
      total: inCategory.length,
      attempts: rows.reduce((s, r) => s + r.attempts, 0),
      correct: rows.reduce((s, r) => s + r.correctCount, 0),
      reviewPending: rows.filter((r) => !r.lastCorrect).length,
    };
  });
}

export function overallStats(stats) {
  return stats.reduce(
    (acc, s) => ({
      category: null,
      total: acc.total + s.total,
      attempts: acc.attempts + s.attempts,
      correct: acc.correct + s.correct,
      reviewPending: acc.reviewPending + s.reviewPending,
    }),
    { category: null, total: 0, attempts: 0, correct: 0, reviewPending: 0 },
  );
}

export function encodeBackup(progress, exportedAt) {
  const rows = Object.values(progress)
    .sort((a, b) => (a.questionId < b.questionId ? -1 : a.questionId > b.questionId ? 1 : 0))
    .map((p) => ({
      questionId: p.questionId,
      lastCorrect: p.lastCorrect,
      attempts: p.attempts,
      correctCount: p.correctCount,
      lastAnsweredAt: p.lastAnsweredAt,
    }));
  return JSON.stringify({ schemaVersion: SCHEMA_VERSION, app: APP_ID, exportedAt, progress: rows }, null, 4);
}

export function decodeBackup(text) {
  let root;
  try {
    root = JSON.parse(text);
  } catch {
    return { ok: false, error: "JSONとして読み込めません" };
  }
  if (!isObject(root)) return { ok: false, error: "JSONの最上位がオブジェクトではありません" };
  if (root.app !== APP_ID) return { ok: false, error: "このアプリの学習データではありません" };
  if (!isInt(root.schemaVersion)) return { ok: false, error: "schemaVersion がありません" };
  if (root.schemaVersion < 1) return { ok: false, error: "schemaVersion が不正です" };
  if (root.schemaVersion > SCHEMA_VERSION) return { ok: false, error: `新しい形式（schemaVersion ${root.schemaVersion}）には対応していません` };
  if (!Array.isArray(root.progress)) return { ok: false, error: "progress の配列がありません" };
  const progress = {};
  for (const [index, row] of root.progress.entries()) {
    const label = `履歴${index + 1}`;
    if (!isObject(row)) return { ok: false, error: `${label}: オブジェクトではありません` };
    if (!nonBlank(row.questionId)) return { ok: false, error: `${label}: questionId がありません` };
    if (progress[row.questionId]) return { ok: false, error: `${label}: questionId「${row.questionId}」が重複しています` };
    if (typeof row.lastCorrect !== "boolean") return { ok: false, error: `${label}: lastCorrect が不正です` };
    if (!isInt(row.attempts) || row.attempts < 1) return { ok: false, error: `${label}: attempts は1以上の整数にしてください` };
    if (!isInt(row.correctCount) || row.correctCount < 0 || row.correctCount > row.attempts) {
      return { ok: false, error: `${label}: correctCount は0〜attemptsの整数にしてください` };
    }
    if (!isInt(row.lastAnsweredAt)) return { ok: false, error: `${label}: lastAnsweredAt が不正です` };
    progress[row.questionId] = {
      questionId: row.questionId,
      lastCorrect: row.lastCorrect,
      attempts: row.attempts,
      correctCount: row.correctCount,
      lastAnsweredAt: row.lastAnsweredAt,
    };
  }
  return { ok: true, progress };
}
