import {
  CATEGORIES,
  categoryLabel,
  parseQuestionFile,
  planSession,
  recordAnswer,
  statsByCategory,
  overallStats,
  accuracyPercent,
  encodeBackup,
  decodeBackup,
} from "./quiz.mjs";

const STORAGE_KEY = "cad2-quiz.progress";
const REPO_URL = "https://github.com/3ryuta/cad2-quiz";
const LETTERS = ["A", "B", "C", "D"];

const root = document.getElementById("app");
const state = {
  questions: [],
  progress: loadProgress(),
  category: null,
  session: null,
  notice: null,
};

function loadProgress() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return {};
    const result = decodeBackup(raw);
    return result.ok ? result.progress : {};
  } catch {
    return {};
  }
}

function saveProgress() {
  try {
    localStorage.setItem(STORAGE_KEY, encodeBackup(state.progress, Date.now()));
  } catch {
    state.notice = "このブラウザでは学習データを保存できません";
  }
}

function h(tag, attrs = {}, ...children) {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value === null || value === undefined || value === false) continue;
    if (key.startsWith("on")) el.addEventListener(key.slice(2), value);
    else if (key === "class") el.className = value;
    else el.setAttribute(key, value === true ? "" : value);
  }
  for (const child of children.flat()) {
    if (child === null || child === undefined || child === false) continue;
    el.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return el;
}

function render(...nodes) {
  root.replaceChildren(...nodes.filter((n) => n !== null && n !== undefined && n !== false));
  window.scrollTo(0, 0);
}

function accuracyText(stats) {
  const p = accuracyPercent(stats);
  return p === null ? "未解答" : `正答率 ${p}%`;
}

function noticeView() {
  if (!state.notice) return null;
  const text = state.notice;
  state.notice = null;
  return h("p", { class: "notice", role: "status" }, text);
}

function showHome() {
  state.session = null;
  const stats = statsByCategory(state.questions, state.progress);
  const overall = overallStats(stats);
  const selected = state.category;
  const pending = selected === null ? overall.reviewPending : stats.find((s) => s.category === selected).reviewPending;
  const option = (id, label, s) =>
    h(
      "button",
      {
        class: "choice category" + (selected === id ? " selected" : ""),
        "aria-pressed": selected === id ? "true" : "false",
        onclick: () => {
          state.category = id;
          showHome();
        },
      },
      h("span", { class: "label" }, label),
      h("span", { class: "meta" }, `${s.total}問 ・ ${accuracyText(s)} ・ 復習待ち ${s.reviewPending}問`),
    );
  render(
    h("header", { class: "bar" }, h("span", { class: "mono" }, "CAD2 QUIZ"), h("button", { class: "link", onclick: showSettings }, "設定")),
    noticeView(),
    h(
      "section",
      { class: "summary" },
      h("p", { class: "mono dim" }, "REVIEW"),
      h("p", { class: "big" }, `復習待ち ${overall.reviewPending} 問`),
      h("p", { class: "dim" }, `${accuracyText(overall)} ・ 解答 ${overall.attempts}回`),
    ),
    h("h2", { class: "rule" }, "分野"),
    h(
      "div",
      { class: "list" },
      option(null, "全分野", overall),
      CATEGORIES.map((c) => option(c.id, c.label, stats.find((s) => s.category === c.id))),
    ),
    h(
      "div",
      { class: "actions" },
      h("button", { class: "primary", onclick: () => startSession(false) }, "10問を解く"),
      h("button", { class: "secondary", disabled: pending === 0, onclick: () => startSession(true) }, `復習待ちだけを解く（${pending}問）`),
    ),
  );
}

function startSession(reviewOnly, questions) {
  const planned = questions ?? planSession(state.questions, state.progress, { category: state.category, reviewOnly });
  if (planned.length === 0) {
    state.notice = reviewOnly ? "復習待ちの問題はありません" : "この分野の問題がありません";
    showHome();
    return;
  }
  state.session = { questions: planned, index: 0, answers: [] };
  showQuestion();
}

function answer(choice) {
  const s = state.session;
  if (s.answers.length > s.index) return;
  const q = s.questions[s.index];
  s.answers.push(choice);
  const correct = q.answerIndex === choice;
  state.progress[q.id] = recordAnswer(state.progress[q.id], q.id, correct, Date.now());
  saveProgress();
  showQuestion();
}

function next() {
  const s = state.session;
  s.index += 1;
  if (s.index >= s.questions.length) showResult();
  else showQuestion();
}

function showQuestion() {
  const s = state.session;
  const q = s.questions[s.index];
  const selected = s.answers[s.index];
  const answered = selected !== undefined;
  const correct = answered && selected === q.answerIndex;
  const tags = [categoryLabel(q.category)];
  if (!q.reviewed) tags.push("未確認の問題");
  const choiceClass = (i) => {
    const classes = ["choice"];
    if (answered && i === q.answerIndex) classes.push("correct");
    else if (answered && i === selected) classes.push("wrong");
    return classes.join(" ");
  };
  const mark = (i) => {
    if (!answered) return null;
    if (i === q.answerIndex) return h("span", { class: "mark" }, "○ 正解");
    if (i === selected) return h("span", { class: "mark" }, "× あなたの解答");
    return null;
  };
  const isLast = s.index + 1 >= s.questions.length;
  render(
    h(
      "header",
      { class: "bar" },
      h("span", { class: "mono" }, `Q ${String(s.index + 1).padStart(2, "0")} / ${String(s.questions.length).padStart(2, "0")}`),
      h("button", { class: "link", onclick: quit }, "やめる"),
    ),
    h("p", { class: "tags dim" }, tags.join(" ・ ")),
    h("p", { class: "question" }, q.text),
    h(
      "div",
      { class: "list" },
      q.choices.map((c, i) =>
        h(
          "button",
          { class: choiceClass(i), disabled: answered, onclick: () => answer(i) },
          h("span", { class: "letter mono" }, LETTERS[i]),
          h("span", { class: "label" }, c),
          mark(i),
        ),
      ),
    ),
    answered
      ? h(
          "section",
          { class: "feedback " + (correct ? "ok" : "ng"), role: "status" },
          h("p", { class: "verdict" }, correct ? "○ 正解" : `× 不正解（正解は ${LETTERS[q.answerIndex]}）`),
          q.explanation ? h("p", {}, q.explanation) : null,
          q.source ? h("p", { class: "dim small" }, `出典：${q.source}`) : null,
        )
      : null,
    answered ? h("div", { class: "actions" }, h("button", { class: "primary", onclick: next }, isLast ? "結果を見る" : "次へ")) : null,
  );
}

function quit() {
  const s = state.session;
  if (s.answers.length === 0) {
    showHome();
    return;
  }
  s.questions = s.questions.slice(0, s.answers.length);
  showResult();
}

function showResult() {
  const s = state.session;
  const wrong = s.questions.filter((q, i) => s.answers[i] !== q.answerIndex);
  const correctCount = s.questions.length - wrong.length;
  render(
    h("header", { class: "bar" }, h("span", { class: "mono" }, "RESULT")),
    h(
      "section",
      { class: "summary" },
      h("p", { class: "big mono" }, `${correctCount} / ${s.questions.length}`),
      h("p", { class: "dim" }, wrong.length === 0 ? "全問正解です" : `不正解 ${wrong.length}問は復習待ちになりました`),
    ),
    wrong.length > 0 ? h("h2", { class: "rule" }, "間違えた問題") : null,
    wrong.length > 0
      ? h(
          "ul",
          { class: "wrong-list" },
          wrong.map((q) => h("li", {}, h("p", {}, q.text), h("p", { class: "dim small" }, `正解：${LETTERS[q.answerIndex]}. ${q.choices[q.answerIndex]}`))),
        )
      : null,
    h(
      "div",
      { class: "actions" },
      wrong.length > 0 ? h("button", { class: "secondary", onclick: () => startSession(true, wrong) }, "間違えた問題をもう一度") : null,
      h("button", { class: "primary", onclick: showHome }, "ホームへ"),
    ),
  );
}

function exportProgress() {
  const text = encodeBackup(state.progress, Date.now());
  const blob = new Blob([text], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  const d = new Date();
  const stamp = `${d.getFullYear()}${String(d.getMonth() + 1).padStart(2, "0")}${String(d.getDate()).padStart(2, "0")}`;
  const a = h("a", { href: url, download: `cad2-quiz-progress-${stamp}.json` });
  document.body.append(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

async function importProgress(event) {
  const file = event.target.files[0];
  if (!file) return;
  const result = decodeBackup(await file.text());
  if (!result.ok) {
    state.notice = `読み込めませんでした：${result.error}`;
    showSettings();
    return;
  }
  const count = Object.keys(result.progress).length;
  if (!confirm(`今の学習データを、ファイルの内容（${count}問分）で上書きします。よろしいですか？`)) {
    showSettings();
    return;
  }
  state.progress = result.progress;
  saveProgress();
  state.notice = `学習データを読み込みました（${count}問分）`;
  showSettings();
}

function clearProgress() {
  if (!confirm("このブラウザの学習データ（履歴と復習の状態）をすべて消します。よろしいですか？")) return;
  state.progress = {};
  saveProgress();
  state.notice = "学習データを消しました";
  showSettings();
}

function showSettings() {
  render(
    h("header", { class: "bar" }, h("span", { class: "mono" }, "SETTINGS"), h("button", { class: "link", onclick: showHome }, "戻る")),
    noticeView(),
    h("h2", { class: "rule" }, "学習データ"),
    h("p", { class: "dim small" }, "履歴と復習の状態は、このブラウザの中だけに保存します。Android 版と同じ形式の JSON で書き出し・読み込みができます。"),
    h(
      "div",
      { class: "actions stacked" },
      h("button", { class: "secondary", onclick: exportProgress }, "書き出す"),
      h("label", { class: "secondary button" }, "読み込む", h("input", { type: "file", accept: "application/json,.json", class: "hidden", onchange: importProgress })),
      h("button", { class: "secondary danger", onclick: clearProgress }, "すべて消す"),
    ),
    h("h2", { class: "rule" }, "アプリ情報"),
    h(
      "p",
      { class: "dim small" },
      `問題 ${state.questions.length}問（自作。公式の問題ではありません）。外部への送信はありません。`,
    ),
    h("p", { class: "small" }, h("a", { href: REPO_URL, rel: "noopener" }, "GitHub リポジトリ")),
  );
}

async function init() {
  render(h("p", { class: "dim" }, "読み込み中…"));
  try {
    const response = await fetch("questions.json", { cache: "no-cache" });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const result = parseQuestionFile(await response.text());
    if (!result.ok) throw new Error(result.errors.join(" / "));
    state.questions = result.questions;
    showHome();
  } catch (e) {
    render(h("p", { class: "notice" }, `問題を読み込めませんでした：${e.message}`));
  }
}

init();
