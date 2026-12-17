package io.github.u3ryuta.cad2quiz.core

enum class Category(val id: String, val label: String) {
    CONCEPT("concept", "CADの概念"),
    MODELING("modeling", "機能とモデリング手法"),
    DATA("data", "データ管理と周辺知識"),
    UTILIZATION("utilization", "データの活用");

    companion object {
        fun fromId(id: String): Category? = entries.firstOrNull { it.id == id }
    }
}

enum class QuestionType(val id: String, val choiceCount: Int) {
    CHOICE4("choice4", 4),
    TRUE_FALSE("truefalse", 2),
    CHOICE3("choice3", 3),
    COUNT4("count4", 4),
    FILL("fill", 9);

    companion object {
        fun fromId(id: String): QuestionType? = entries.firstOrNull { it.id == id }
    }
}

data class Statement(val text: String, val correct: Boolean)

data class Question(
    val id: String,
    val category: Category,
    val text: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val source: String,
    val reviewed: Boolean,
    val type: QuestionType = QuestionType.CHOICE4,
    val statements: List<Statement> = emptyList(),
    val passage: String = "",
    val blank: String = "",
)

data class Progress(
    val questionId: String,
    val lastCorrect: Boolean,
    val attempts: Int,
    val correctCount: Int,
    val lastAnsweredAt: Long,
)
