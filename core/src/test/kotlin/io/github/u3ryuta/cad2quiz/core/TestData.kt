package io.github.u3ryuta.cad2quiz.core

fun question(
    id: String,
    category: Category = Category.CONCEPT,
    answerIndex: Int = 1,
) = Question(
    id = id,
    category = category,
    text = "問題$id",
    choices = listOf("a", "b", "c", "d"),
    answerIndex = answerIndex,
    explanation = "解説",
    source = "自作",
    reviewed = true,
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
