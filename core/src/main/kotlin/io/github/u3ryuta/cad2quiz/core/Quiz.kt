package io.github.u3ryuta.cad2quiz.core

import kotlin.math.roundToInt
import kotlin.random.Random

enum class SessionMode { ALL, REVIEW_ONLY }

object SessionPlanner {
    const val DEFAULT_COUNT = 10

    fun plan(
        questions: List<Question>,
        progress: Map<String, Progress>,
        category: Category?,
        mode: SessionMode,
        count: Int = DEFAULT_COUNT,
        random: Random = Random.Default,
    ): List<Question> =
        questions
            .filter { category == null || it.category == category }
            .filter { mode == SessionMode.ALL || progress[it.id]?.lastCorrect == false }
            .shuffled(random)
            .take(count)
}

data class QuizSession(
    val questions: List<Question>,
    val index: Int = 0,
    val answers: List<Int> = emptyList(),
) {
    val finished: Boolean get() = index >= questions.size
    val current: Question? get() = questions.getOrNull(index)
    val selectedChoice: Int? get() = answers.getOrNull(index)
    val answered: Boolean get() = selectedChoice != null

    fun answer(choice: Int): QuizSession {
        val q = current ?: return this
        if (answered || choice !in q.choices.indices) return this
        return copy(answers = answers + choice)
    }

    fun next(): QuizSession =
        if (finished || !answered) this else copy(index = index + 1)

    val correctCount: Int
        get() = answers.withIndex().count { (i, c) -> questions[i].answerIndex == c }

    val wrongQuestions: List<Question>
        get() = answers.withIndex().filter { (i, c) -> questions[i].answerIndex != c }.map { questions[it.index] }
}

object ProgressUpdater {
    fun record(prev: Progress?, questionId: String, correct: Boolean, now: Long): Progress =
        Progress(
            questionId = questionId,
            lastCorrect = correct,
            attempts = (prev?.attempts ?: 0) + 1,
            correctCount = (prev?.correctCount ?: 0) + if (correct) 1 else 0,
            lastAnsweredAt = now,
        )
}

data class CategoryStats(
    val category: Category?,
    val total: Int,
    val attempts: Int,
    val correct: Int,
    val reviewPending: Int,
) {
    val accuracyPercent: Int? =
        if (attempts == 0) null else (correct * 100.0 / attempts).roundToInt()
}

object Stats {
    fun byCategory(questions: List<Question>, progress: Map<String, Progress>): List<CategoryStats> =
        Category.entries.map { category ->
            val inCategory = questions.filter { it.category == category }
            val rows = inCategory.mapNotNull { progress[it.id] }
            CategoryStats(
                category = category,
                total = inCategory.size,
                attempts = rows.sumOf { it.attempts },
                correct = rows.sumOf { it.correctCount },
                reviewPending = rows.count { !it.lastCorrect },
            )
        }

    fun overall(stats: List<CategoryStats>): CategoryStats =
        CategoryStats(
            category = null,
            total = stats.sumOf { it.total },
            attempts = stats.sumOf { it.attempts },
            correct = stats.sumOf { it.correct },
            reviewPending = stats.sumOf { it.reviewPending },
        )
}
