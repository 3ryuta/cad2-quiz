package io.github.u3ryuta.cad2quiz.core

import kotlin.math.roundToInt
import kotlin.random.Random

data class CategoryScore(val category: Category, val correct: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else (correct * 100.0 / total).roundToInt()
}

data class MockResult(
    val correct: Int,
    val total: Int,
    val unanswered: Int,
    val categories: List<CategoryScore>,
    val passed: Boolean,
) {
    val percent: Int get() = if (total == 0) 0 else (correct * 100.0 / total).roundToInt()
}

data class MockRecord(
    val finishedAt: Long,
    val correct: Int,
    val total: Int,
    val unanswered: Int,
    val passed: Boolean,
    val categories: List<CategoryScore>,
)

fun MockResult.toRecord(finishedAt: Long): MockRecord =
    MockRecord(finishedAt, correct, total, unanswered, passed, categories)

object MockExam {
    const val TOTAL = 60
    const val PER_CATEGORY = 15
    const val DURATION_MINUTES = 60
    const val DURATION_MS = DURATION_MINUTES * 60_000L
    const val PASS_TOTAL_PERCENT = 70
    const val PASS_CATEGORY_PERCENT = 50
    private const val FILL_QUOTA = 3

    private val quotas = listOf(
        QuestionType.TRUE_FALSE to 4,
        QuestionType.CHOICE3 to 4,
        QuestionType.COUNT4 to 4,
    )

    fun plan(questions: List<Question>, random: Random = Random.Default): List<Question> {
        val picked = mutableListOf<Question>()
        for (category in Category.entries) {
            val pool = questions.filter { it.category == category && it.type != QuestionType.CHOICE4 }
            val chosen = mutableListOf<Question>()
            for ((type, count) in quotas) {
                chosen += pool.filter { it.type == type }.shuffled(random).take(count)
            }
            chosen += pickFillGroups(pool.filter { it.type == QuestionType.FILL }, random)
            if (chosen.size < PER_CATEGORY) {
                val rest = pool.filter { it.type != QuestionType.FILL && it !in chosen }.shuffled(random)
                chosen += rest.take(PER_CATEGORY - chosen.size)
            }
            picked += chosen.take(PER_CATEGORY)
        }
        return arrange(picked, random)
    }

    private fun pickFillGroups(fills: List<Question>, random: Random): List<Question> {
        val groups = fills.groupBy { it.passage }.values
            .map { group -> group.sortedBy { it.blank } }
            .shuffled(random)
        val out = mutableListOf<Question>()
        for (group in groups) {
            if (out.size + group.size <= FILL_QUOTA) out += group
            if (out.size == FILL_QUOTA) break
        }
        return out
    }

    private fun arrange(picked: List<Question>, random: Random): List<Question> {
        val result = mutableListOf<Question>()
        for ((type, _) in quotas) {
            result += picked.filter { it.type == type }.shuffled(random)
        }
        val fillGroups = picked.filter { it.type == QuestionType.FILL }
            .groupBy { it.passage }.values
            .map { group -> group.sortedBy { it.blank } }
            .shuffled(random)
        fillGroups.forEach { result += it }
        return result
    }
}

object MockGrader {
    fun grade(questions: List<Question>, answers: List<Int?>): MockResult {
        require(questions.size == answers.size) { "問題と解答の数が一致しません" }
        val isCorrect = questions.indices.map { answers[it] == questions[it].answerIndex }
        val correct = isCorrect.count { it }
        val categories = Category.entries.map { category ->
            val indices = questions.indices.filter { questions[it].category == category }
            CategoryScore(category, indices.count { isCorrect[it] }, indices.size)
        }
        val passed = questions.isNotEmpty() &&
            correct * 100 >= questions.size * MockExam.PASS_TOTAL_PERCENT &&
            categories.all { it.total == 0 || it.correct * 100 >= it.total * MockExam.PASS_CATEGORY_PERCENT }
        return MockResult(correct, questions.size, answers.count { it == null }, categories, passed)
    }
}

data class MockSession(
    val questions: List<Question>,
    val answers: List<Int?>,
    val startedAtMs: Long,
    val flags: Set<Int> = emptySet(),
    val index: Int = 0,
    val durationMs: Long = MockExam.DURATION_MS,
) {
    val current: Question get() = questions[index]
    val answeredCount: Int get() = answers.count { it != null }
    val unansweredCount: Int get() = answers.size - answeredCount

    fun remainingMs(nowMs: Long): Long = (durationMs - (nowMs - startedAtMs)).coerceAtLeast(0L)

    fun isTimeUp(nowMs: Long): Boolean = remainingMs(nowMs) <= 0L

    fun select(choice: Int): MockSession {
        if (choice !in current.choices.indices) return this
        return copy(answers = answers.toMutableList().also { it[index] = choice })
    }

    fun clearAnswer(): MockSession =
        copy(answers = answers.toMutableList().also { it[index] = null })

    fun goTo(target: Int): MockSession =
        if (target in questions.indices) copy(index = target) else this

    fun next(): MockSession = goTo(index + 1)

    fun previous(): MockSession = goTo(index - 1)

    fun toggleFlag(): MockSession =
        copy(flags = if (index in flags) flags - index else flags + index)

    companion object {
        fun start(questions: List<Question>, nowMs: Long): MockSession =
            MockSession(questions, List(questions.size) { null }, nowMs)
    }
}
