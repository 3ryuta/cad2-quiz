package io.github.u3ryuta.cad2quiz

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.u3ryuta.cad2quiz.core.MockExam
import io.github.u3ryuta.cad2quiz.core.SessionMode
import io.github.u3ryuta.cad2quiz.core.Stats
import io.github.u3ryuta.cad2quiz.ui.Cad2QuizTheme
import io.github.u3ryuta.cad2quiz.ui.HistoryScreen
import io.github.u3ryuta.cad2quiz.ui.HomeScreen
import io.github.u3ryuta.cad2quiz.ui.MockExamScreen
import io.github.u3ryuta.cad2quiz.ui.MockResultScreen
import io.github.u3ryuta.cad2quiz.ui.QuizScreen
import io.github.u3ryuta.cad2quiz.ui.ResultScreen
import io.github.u3ryuta.cad2quiz.ui.SettingsScreen
import kotlinx.coroutines.launch

private const val REPOSITORY_URL = "https://github.com/3ryuta/cad2-quiz"

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "ホーム", Icons.Default.Home),
    Tab("history", "履歴", Icons.Default.DateRange),
    Tab("settings", "設定", Icons.Default.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            Cad2QuizTheme { App() }
        }
    }
}

@Suppress("DEPRECATION")
private fun versionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

private fun openUrl(context: Context, url: String): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

private fun NavHostController.goHome() {
    navigate("home") {
        popUpTo("home") { inclusive = false }
        launchSingleTop = true
    }
}

@Composable
private fun App(vm: MainViewModel = viewModel(factory = MainViewModel.Factory)) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    val questions by vm.questions.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val mockResults by vm.mockResults.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val mock by vm.mock.collectAsStateWithLifecycle()
    val mockOutcome by vm.mockOutcome.collectAsStateWithLifecycle()
    val remainingMs by vm.remainingMs.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val pendingQuestions by vm.pendingQuestions.collectAsStateWithLifecycle()
    val pendingBackup by vm.pendingBackup.collectAsStateWithLifecycle()

    val stats = remember(questions, progress) { Stats.byCategory(questions, progress) }
    val overall = remember(stats) { Stats.overall(stats) }

    var showMockConfirm by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    val importQuestionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            readText(context, uri)
                .onSuccess { vm.importQuestionsText(it) }
                .onFailure { vm.showMessage("ファイルを読み込めませんでした（${it.message}）") }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            readText(context, uri)
                .onSuccess { vm.importBackupText(it) }
                .onFailure { vm.showMessage("ファイルを読み込めませんでした（${it.message}）") }
        }
    }
    var exportText by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val text = exportText
        exportText = null
        if (uri != null && text != null) scope.launch {
            writeText(context, uri, text)
                .onSuccess { vm.showMessage("書き出しました") }
                .onFailure { vm.showMessage("書き出せませんでした") }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(inner)) {
            composable("home") {
                HomeScreen(
                    stats = stats,
                    overall = overall,
                    lastMock = mockResults.firstOrNull(),
                    onStart = { category, mode ->
                        scope.launch { if (vm.start(category, mode)) nav.navigate("quiz") }
                    },
                    onStartMock = { showMockConfirm = true },
                )
            }
            composable("history") {
                HistoryScreen(stats = stats, overall = overall, mockResults = mockResults)
            }
            composable("settings") {
                SettingsScreen(
                    versionName = versionName(context),
                    repositoryUrl = REPOSITORY_URL,
                    onImportQuestions = { importQuestionsLauncher.launch(arrayOf("*/*")) },
                    onExportBackup = {
                        scope.launch {
                            exportText = vm.exportBackup()
                            exportLauncher.launch("cad2-quiz-backup.json")
                        }
                    },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("*/*")) },
                    onOpenRepository = {
                        if (!openUrl(context, REPOSITORY_URL)) vm.showMessage("ブラウザを開けませんでした")
                    },
                )
            }
            composable("quiz") {
                BackHandler { vm.quit() }
                LaunchedEffect(session == null, session?.finished) {
                    val s = session
                    when {
                        s == null -> nav.goHome()
                        s.finished -> nav.navigate("result") { popUpTo("quiz") { inclusive = true } }
                    }
                }
                session?.takeIf { !it.finished }?.let { s ->
                    QuizScreen(
                        session = s,
                        onAnswer = vm::answer,
                        onNext = vm::next,
                        onQuit = vm::quit,
                    )
                }
            }
            composable("result") {
                BackHandler { vm.quit() }
                LaunchedEffect(session == null) {
                    if (session == null) nav.goHome()
                }
                session?.takeIf { it.finished }?.let { s ->
                    ResultScreen(
                        session = s,
                        reviewPending = overall.reviewPending,
                        onHome = vm::quit,
                        onReview = {
                            scope.launch {
                                if (vm.start(null, SessionMode.REVIEW_ONLY)) {
                                    nav.navigate("quiz") { popUpTo("result") { inclusive = true } }
                                }
                            }
                        },
                    )
                }
            }
            composable("mock") {
                LaunchedEffect(mock == null, mockOutcome != null) {
                    when {
                        mockOutcome != null -> nav.navigate("mockresult") { popUpTo("mock") { inclusive = true } }
                        mock == null -> nav.goHome()
                    }
                }
                mock?.let { s ->
                    MockExamScreen(
                        session = s,
                        remainingMs = remainingMs,
                        onSelect = vm::mockSelect,
                        onClear = vm::mockClear,
                        onToggleFlag = vm::mockToggleFlag,
                        onGoTo = vm::mockGoTo,
                        onSubmit = vm::submitMock,
                        onQuit = vm::quitMock,
                    )
                }
            }
            composable("mockresult") {
                LaunchedEffect(mockOutcome == null) {
                    if (mockOutcome == null) nav.goHome()
                }
                mockOutcome?.let { o ->
                    MockResultScreen(
                        session = o.session,
                        result = o.result,
                        onHome = vm::clearMockOutcome,
                    )
                }
            }
        }
    }

    if (showMockConfirm) {
        AlertDialog(
            onDismissRequest = { showMockConfirm = false },
            title = { Text("模擬試験を始めますか？") },
            text = {
                Text("${MockExam.TOTAL}問・${MockExam.DURATION_MINUTES}分です。始めると、時間は止まりません。途中でやめると、結果は記録されず、再開もできません。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMockConfirm = false
                        scope.launch { if (vm.startMock()) nav.navigate("mock") }
                    },
                ) { Text("始める") }
            },
            dismissButton = { TextButton(onClick = { showMockConfirm = false }) { Text("やめる") } },
        )
    }
    pendingQuestions?.let { pending ->
        AlertDialog(
            onDismissRequest = vm::cancelQuestionImport,
            title = { Text("問題を上書きしますか？") },
            text = { Text("すでにある${pending.conflicts}問と同じidの問題が含まれています。上書きして${pending.questions.size}問を読み込みます。") },
            confirmButton = { TextButton(onClick = vm::confirmQuestionImport) { Text("上書きして読み込む") } },
            dismissButton = { TextButton(onClick = vm::cancelQuestionImport) { Text("やめる") } },
        )
    }
    pendingBackup?.let { pending ->
        AlertDialog(
            onDismissRequest = vm::cancelBackupImport,
            title = { Text("学習データを置き換えますか？") },
            text = {
                Text("今の履歴、復習の状態、模擬試験の履歴は、読み込む内容（履歴${pending.progress.size}件、模擬試験${pending.mockResults.size}件）で置き換わります。")
            },
            confirmButton = { TextButton(onClick = vm::confirmBackupImport) { Text("置き換える") } },
            dismissButton = { TextButton(onClick = vm::cancelBackupImport) { Text("やめる") } },
        )
    }
}
