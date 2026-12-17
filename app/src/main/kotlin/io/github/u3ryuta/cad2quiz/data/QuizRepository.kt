package io.github.u3ryuta.cad2quiz.data

import android.content.Context
import androidx.room.withTransaction
import io.github.u3ryuta.cad2quiz.core.BackupCodec
import io.github.u3ryuta.cad2quiz.core.Category
import io.github.u3ryuta.cad2quiz.core.MockRecord
import io.github.u3ryuta.cad2quiz.core.MockRecordCodec
import io.github.u3ryuta.cad2quiz.core.MockResult
import io.github.u3ryuta.cad2quiz.core.ParseResult
import io.github.u3ryuta.cad2quiz.core.Progress
import io.github.u3ryuta.cad2quiz.core.ProgressUpdater
import io.github.u3ryuta.cad2quiz.core.Question
import io.github.u3ryuta.cad2quiz.core.QuestionCodec
import io.github.u3ryuta.cad2quiz.core.QuestionFileParser
import io.github.u3ryuta.cad2quiz.core.QuestionMerge
import io.github.u3ryuta.cad2quiz.core.QuestionType
import io.github.u3ryuta.cad2quiz.core.toRecord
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

    val mockResults: Flow<List<MockRecord>> =
        dao.observeMockResults().map { rows -> rows.mapNotNull { toMockRecord(it) } }

    suspend fun loadQuestions(): List<Question> =
        dao.loadQuestions().mapNotNull { toQuestion(it) }

    suspend fun loadProgress(): Map<String, Progress> =
        dao.loadProgress().associate { it.questionId to toProgress(it) }

    suspend fun loadMockResults(): List<MockRecord> =
        dao.loadMockResults().mapNotNull { toMockRecord(it) }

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

    suspend fun saveMockOutcome(questions: List<Question>, answers: List<Int?>, result: MockResult) {
        val now = clock()
        db.withTransaction {
            questions.forEachIndexed { i, q ->
                val prev = dao.progressFor(q.id)?.let { toProgress(it) }
                val correct = answers[i] == q.answerIndex
                dao.upsertProgress(toEntity(ProgressUpdater.record(prev, q.id, correct, now)))
            }
            dao.insertMockResult(toEntity(result.toRecord(now)))
        }
    }

    suspend fun exportBackup(): String =
        BackupCodec.encode(appId, loadProgress().values.toList(), clock(), loadMockResults())

    suspend fun replaceUserData(progress: List<Progress>, mockResults: List<MockRecord>) {
        db.withTransaction {
            dao.clearProgress()
            dao.upsertProgressAll(progress.map { toEntity(it) })
            dao.clearMockResults()
            dao.insertMockResults(mockResults.map { toEntity(it) })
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
        type = q.type.id,
        statementsJson = QuestionCodec.statementsToJson(q.statements),
        passage = q.passage,
        blank = q.blank,
    )

    private fun toQuestion(e: QuestionEntity): Question? {
        val category = Category.fromId(e.category) ?: return null
        val type = QuestionType.fromId(e.type) ?: return null
        val choices = runCatching { Json.decodeFromString(choicesSerializer, e.choicesJson) }.getOrNull() ?: return null
        if (e.answerIndex !in choices.indices) return null
        val statements = QuestionCodec.statementsFromJson(e.statementsJson) ?: return null
        return Question(
            id = e.id,
            category = category,
            text = e.text,
            choices = choices,
            answerIndex = e.answerIndex,
            explanation = e.explanation,
            source = e.source,
            reviewed = e.reviewed,
            type = type,
            statements = statements,
            passage = e.passage,
            blank = e.blank,
        )
    }

    private fun toEntity(p: Progress) =
        ProgressEntity(p.questionId, p.lastCorrect, p.attempts, p.correctCount, p.lastAnsweredAt)

    private fun toProgress(e: ProgressEntity) =
        Progress(e.questionId, e.lastCorrect, e.attempts, e.correctCount, e.lastAnsweredAt)

    private fun toEntity(r: MockRecord) = MockResultEntity(
        finishedAt = r.finishedAt,
        correct = r.correct,
        total = r.total,
        unanswered = r.unanswered,
        passed = r.passed,
        categoriesJson = MockRecordCodec.categoriesToJson(r.categories),
    )

    private fun toMockRecord(e: MockResultEntity): MockRecord? {
        val categories = MockRecordCodec.categoriesFromJson(e.categoriesJson) ?: return null
        return MockRecord(e.finishedAt, e.correct, e.total, e.unanswered, e.passed, categories)
    }

    private companion object {
        const val BUNDLED_FILE = "sample_questions.json"
    }
}
