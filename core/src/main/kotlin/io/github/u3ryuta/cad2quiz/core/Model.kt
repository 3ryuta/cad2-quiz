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

data class Question(
    val id: String,
    val category: Category,
    val text: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val source: String,
    val reviewed: Boolean,
)

data class Progress(
    val questionId: String,
    val lastCorrect: Boolean,
    val attempts: Int,
    val correctCount: Int,
    val lastAnsweredAt: Long,
)
