package io.github.u3ryuta.cad2quiz.data

import android.content.Context
import androidx.room.withTransaction
import io.github.u3ryuta.cad2quiz.core.BackupCodec
import io.github.u3ryuta.cad2quiz.core.Category
import io.github.u3ryuta.cad2quiz.core.ParseResult
import io.github.u3ryuta.cad2quiz.core.Progress
import io.github.u3ryuta.cad2quiz.core.ProgressUpdater
import io.github.u3ryuta.cad2quiz.core.Question
import io.github.u3ryuta.cad2quiz.core.QuestionFileParser
import io.github.u3ryuta.cad2quiz.core.QuestionMerge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class QuizRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.dao()
    private val choicesSerializer = ListSerializer(String.serializer())

    val appId: String = context.packageName

    val questions: Flow<List<Question>> =
        dao.observeQuestions().map { rows -> rows.mapNotNull { toQuestion(it) } }

    val progress: Flow<Map<String, Progress>> =
        dao.observeProgress().map { rows -> rows.associate { it.questionId to toProgress(it) } }

    suspend fun loadQuestions(): List<Question> =
        dao.loadQuestions().mapNotNull { toQuestion(it) }

    suspend fun loadProgress(): Map<String, Progress> =
        dao.loadProgress().associate { it.questionId to toProgress(it) }

    suspend fun syncBundledQuestions() {
        val text = withContext(Dispatchers.IO) {
            context.assets.open(BUNDLED_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        val result = QuestionFileParser.parse(text)
        if (result !is ParseResult.Success) return
        val fresh = QuestionMerge.newQuestions(existingQuestionIds(), result.questions)
        if (fresh.isNotEmpty()) {
            dao.upsertQuestions(fresh.map { toEntity(it) })
        }
    }

    suspend fun existingQuestionIds(): Set<String> =
        dao.loadQuestions().map { it.id }.toSet()

    suspend fun importQuestions(list: List<Question>) {
        dao.upsertQuestions(list.map { toEntity(it) })
    }

    suspend fun record(question: Question, choice: Int) {
        val prev = dao.progressFor(question.id)?.let { toProgress(it) }
        val updated = ProgressUpdater.record(prev, question.id, choice == question.answerIndex, clock())
        dao.upsertProgress(toEntity(updated))
    }

    suspend fun exportBackup(): String =
        BackupCodec.encode(appId, loadProgress().values.toList(), clock())

    suspend fun replaceProgress(list: List<Progress>) {
        db.withTransaction {
            dao.clearProgress()
            dao.upsertProgressAll(list.map { toEntity(it) })
        }
    }

    private fun toEntity(q: Question) = QuestionEntity(
        id = q.id,
        category = q.category.id,
        text = q.text,
        choicesJson = Json.encodeToString(choicesSerializer, q.choices),
        answerIndex = q.answerIndex,
        explanation = q.explanation,
        source = q.source,
        reviewed = q.reviewed,
    )

    private fun toQuestion(e: QuestionEntity): Question? {
        val category = Category.fromId(e.category) ?: return null
        val choices = runCatching { Json.decodeFromString(choicesSerializer, e.choicesJson) }.getOrNull() ?: return null
        if (e.answerIndex !in choices.indices) return null
        return Question(e.id, category, e.text, choices, e.answerIndex, e.explanation, e.source, e.reviewed)
    }

    private fun toEntity(p: Progress) =
        ProgressEntity(p.questionId, p.lastCorrect, p.attempts, p.correctCount, p.lastAnsweredAt)

    private fun toProgress(e: ProgressEntity) =
        Progress(e.questionId, e.lastCorrect, e.attempts, e.correctCount, e.lastAnsweredAt)

    private companion object {
        const val BUNDLED_FILE = "sample_questions.json"
    }
}
