package io.github.u3ryuta.cad2quiz.core

fun question(
    id: String,
    category: Category = Category.CONCEPT,
    answerIndex: Int = 1,
    type: QuestionType = QuestionType.CHOICE4,
) = Question(
    id = id,
    category = category,
    text = "問題$id",
    choices = List(type.choiceCount) { ('a' + it).toString() },
    answerIndex = answerIndex,
    explanation = "解説",
    source = "自作",
    reviewed = true,
    type = type,
)

fun fillQuestion(id: String, category: Category, passage: String, blank: String) = Question(
    id = id,
    category = category,
    text = "（ $blank ）に当てはまる語句はどれか。",
    choices = List(9) { "語${it + 1}" },
    answerIndex = 0,
    explanation = "解説",
    source = "自作",
    reviewed = true,
    type = QuestionType.FILL,
    passage = passage,
    blank = blank,
)

fun progress(id: String, lastCorrect: Boolean, attempts: Int = 1, correct: Int = if (lastCorrect) 1 else 0) =
    Progress(id, lastCorrect, attempts, correct, 1000L)

fun validQuestionJson(extra: String = "") = """
{
  "schemaVersion": 1,
  "app": "cad2-quiz-questions",
  "questions": [
    {"id":"concept-1","category":"concept","text":"問題文","choices":["a","b","c","d"],"answerIndex":1,"explanation":"解説","source":"出典","reviewed":true}$extra
  ]
}
""".trimIndent()

fun v2Json(vararg questions: String) = """
{
  "schemaVersion": 2,
  "app": "cad2-quiz-questions",
  "questions": [${questions.joinToString(",")}]
}
""".trimIndent()
