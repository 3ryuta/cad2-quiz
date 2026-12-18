package io.github.u3ryuta.cad2quiz

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.u3ryuta.cad2quiz.core.BackupCodec
import io.github.u3ryuta.cad2quiz.core.BackupResult
import io.github.u3ryuta.cad2quiz.core.Category
import io.github.u3ryuta.cad2quiz.core.MockExam
import io.github.u3ryuta.cad2quiz.core.MockGrader
import io.github.u3ryuta.cad2quiz.core.MockRecord
import io.github.u3ryuta.cad2quiz.core.MockResult
import io.github.u3ryuta.cad2quiz.core.MockSession
import io.github.u3ryuta.cad2quiz.core.ParseResult
import io.github.u3ryuta.cad2quiz.core.Progress
import io.github.u3ryuta.cad2quiz.core.Question
import io.github.u3ryuta.cad2quiz.core.QuestionFileParser
import io.github.u3ryuta.cad2quiz.core.QuestionMerge
import io.github.u3ryuta.cad2quiz.core.QuizSession
import io.github.u3ryuta.cad2quiz.core.SessionMode
import io.github.u3ryuta.cad2quiz.core.SessionPlanner
import io.github.u3ryuta.cad2quiz.data.QuizRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class PendingQuestionImport(val questions: List<Question>, val conflicts: Int)

data class MockOutcome(val session: MockSession, val result: MockResult)

class MainViewModel(
    private val repo: QuizRepository,
    private val random: Random = Random.Default,
) : ViewModel() {

    val questions: StateFlow<List<Question>> =
        repo.questions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val progress: StateFlow<Map<String, Progress>> =
        repo.progress.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val mockResults: StateFlow<List<MockRecord>> =
        repo.mockResults.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _session = MutableStateFlow<QuizSession?>(null)
    val session: StateFlow<QuizSession?> = _session.asStateFlow()

    private val _mock = MutableStateFlow<MockSession?>(null)
    val mock: StateFlow<MockSession?> = _mock.asStateFlow()

    private val _mockOutcome = MutableStateFlow<MockOutcome?>(null)
    val mockOutcome: StateFlow<MockOutcome?> = _mockOutcome.asStateFlow()

    private val _remainingMs = MutableStateFlow(MockExam.DURATION_MS)
    val remainingMs: StateFlow<Long> = _remainingMs.asStateFlow()

    private var ticker: Job? = null

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _pendingQuestions = MutableStateFlow<PendingQuestionImport?>(null)
    val pendingQuestions: StateFlow<PendingQuestionImport?> = _pendingQuestions.asStateFlow()

    private val _pendingBackup = MutableStateFlow<BackupResult.Success?>(null)
    val pendingBackup: StateFlow<BackupResult.Success?> = _pendingBackup.asStateFlow()

    init {
        viewModelScope.launch { repo.syncBundledQuestions() }
    }

    suspend fun start(category: Category?, mode: SessionMode): Boolean {
        val picked = SessionPlanner.plan(
            questions = repo.loadQuestions(),
            progress = repo.loadProgress(),
            category = category,
            mode = mode,
            count = SessionPlanner.DEFAULT_COUNT,
            random = random,
        )
        if (picked.isEmpty()) {
            _message.value = if (mode == SessionMode.REVIEW_ONLY) {
                "復習待ちの問題はありません"
            } else {
                "出題できる問題がありません。設定から問題ファイルを読み込めます"
            }
            return false
        }
        _session.value = QuizSession(picked)
        return true
    }

    fun answer(choice: Int) {
        val before = _session.value ?: return
        val question = before.current ?: return
        val after = before.answer(choice)
        if (after === before) return
        _session.value = after
        viewModelScope.launch { repo.record(question, choice) }
    }

    fun next() {
        _session.update { it?.next() }
    }

    fun quit() {
        _session.value = null
    }

    suspend fun startMock(): Boolean {
        val picked = MockExam.plan(repo.loadQuestions(), random)
        if (picked.size < MockExam.TOTAL) {
            _message.value = "模擬試験に使える問題が足りません（${picked.size}/${MockExam.TOTAL}問）。設定から問題ファイルを読み込めます"
            return false
        }
        val session = MockSession.start(picked, SystemClock.elapsedRealtime())
        _mockOutcome.value = null
        _remainingMs.value = session.durationMs
        _mock.value = session
        startTicker(session)
        return true
    }

    private fun startTicker(session: MockSession) {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                val remaining = session.remainingMs(SystemClock.elapsedRealtime())
                _remainingMs.value = remaining
                if (remaining <= 0L) {
                    submitMock()
                    break
                }
                delay(500)
            }
        }
    }

    fun mockSelect(choice: Int) {
        _mock.update { it?.select(choice) }
    }

    fun mockClear() {
        _mock.update { it?.clearAnswer() }
    }

    fun mockToggleFlag() {
        _mock.update { it?.toggleFlag() }
    }

    fun mockGoTo(index: Int) {
        _mock.update { it?.goTo(index) }
    }

    fun submitMock() {
        val session = _mock.value ?: return
        ticker?.cancel()
        ticker = null
        val result = MockGrader.grade(session.questions, session.answers)
        _mockOutcome.value = MockOutcome(session, result)
        _mock.value = null
        viewModelScope.launch { repo.saveMockOutcome(session.questions, session.answers, result) }
    }

    fun quitMock() {
        ticker?.cancel()
        ticker = null
        _mock.value = null
    }

    fun clearMockOutcome() {
        _mockOutcome.value = null
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun importQuestionsText(text: String) {
        viewModelScope.launch {
            when (val result = QuestionFileParser.parse(text)) {
                is ParseResult.Failure -> {
                    val shown = result.errors.take(3).joinToString(" / ")
                    val rest = result.errors.size - 3
                    _message.value = "読み込めませんでした: $shown" + if (rest > 0) "（ほか${rest}件）" else ""
                }
                is ParseResult.Success -> {
                    if (result.questions.isEmpty()) {
                        _message.value = "問題が0件のファイルです"
                        return@launch
                    }
                    val conflicts = QuestionMerge.conflictingIds(repo.existingQuestionIds(), result.questions)
                    if (conflicts.isEmpty()) {
                        applyQuestionImport(result.questions)
                    } else {
                        _pendingQuestions.value = PendingQuestionImport(result.questions, conflicts.size)
                    }
                }
            }
        }
    }

    fun confirmQuestionImport() {
        val pending = _pendingQuestions.value ?: return
        _pendingQuestions.value = null
        viewModelScope.launch { applyQuestionImport(pending.questions) }
    }

    fun cancelQuestionImport() {
        _pendingQuestions.value = null
    }

    private suspend fun applyQuestionImport(list: List<Question>) {
        repo.importQuestions(list)
        _message.value = "${list.size}問を読み込みました"
    }

    suspend fun exportBackup(): String = repo.exportBackup()

    fun importBackupText(text: String) {
        when (val result = BackupCodec.decode(repo.appId, text)) {
            is BackupResult.Failure -> _message.value = "読み込めませんでした: ${result.message}"
            is BackupResult.Success -> _pendingBackup.value = result
        }
    }

    fun confirmBackupImport() {
        val pending = _pendingBackup.value ?: return
        _pendingBackup.value = null
        viewModelScope.launch {
            repo.replaceUserData(pending.progress, pending.mockResults)
            _message.value = "学習データを読み込みました（履歴${pending.progress.size}件、模擬試験${pending.mockResults.size}件）"
        }
    }

    fun cancelBackupImport() {
        _pendingBackup.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as QuizApp
                MainViewModel(app.repository)
            }
        }
    }
}
