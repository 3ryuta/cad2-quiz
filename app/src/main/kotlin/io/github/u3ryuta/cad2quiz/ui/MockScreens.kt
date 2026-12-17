package io.github.u3ryuta.cad2quiz.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.u3ryuta.cad2quiz.core.MockExam
import io.github.u3ryuta.cad2quiz.core.MockResult
import io.github.u3ryuta.cad2quiz.core.MockSession
import io.github.u3ryuta.cad2quiz.core.QuestionType
import java.util.Locale

internal fun formatRemaining(ms: Long): String {
    val seconds = ((ms + 999) / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(Locale.US, seconds / 60, seconds % 60)
}

@Composable
fun MockExamScreen(
    session: MockSession,
    remainingMs: Long,
    onSelect: (Int) -> Unit,
    onClear: () -> Unit,
    onToggleFlag: () -> Unit,
    onGoTo: (Int) -> Unit,
    onSubmit: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showList by remember { mutableStateOf(false) }
    var showSubmit by remember { mutableStateOf(false) }
    var showQuit by remember { mutableStateOf(false) }
    BackHandler { showQuit = true }

    val question = session.current
    val selected = session.answers[session.index]
    val flagged = session.index in session.flags
    val lowTime = remainingMs < 5 * 60_000L

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { showQuit = true }, modifier = Modifier.testTag("mock_quit")) {
                Icon(Icons.Default.Close, contentDescription = "模擬試験をやめる")
            }
            Text(
                "MOCK EXAM",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "残り ${formatRemaining(remainingMs)}",
                style = MaterialTheme.typography.titleMedium,
                color = if (lowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("mock_timer"),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Q.${(session.index + 1).toString().padStart(2, '0')} / ${session.questions.size}　（回答済み ${session.answeredCount}）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f).testTag("mock_progress"),
            )
            TextButton(onClick = onToggleFlag, modifier = Modifier.testTag("mock_flag")) {
                Text(if (flagged) "★ 見直し中" else "☆ 見直し印")
            }
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuestionBody(question, showStatementMarks = false)
            question.choices.forEachIndexed { i, _ ->
                ChoiceRow(
                    label = choiceLabel(question, i),
                    text = choiceText(question, i),
                    state = if (selected == i) ChoiceState.Selected else ChoiceState.Idle,
                    enabled = true,
                    tag = "choice_$i",
                    onClick = { onSelect(i) },
                )
            }
            if (selected != null) {
                TextButton(onClick = onClear, modifier = Modifier.testTag("mock_clear")) { Text("解答を消す") }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            OutlinedButton(
                onClick = { onGoTo(session.index - 1) },
                enabled = session.index > 0,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mock_prev"),
            ) { Text("前へ") }
            OutlinedButton(
                onClick = { showList = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mock_list"),
            ) { Text("一覧") }
            OutlinedButton(
                onClick = { onGoTo(session.index + 1) },
                enabled = session.index < session.questions.size - 1,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mock_next"),
            ) { Text("次へ") }
        }
        Button(
            onClick = { showSubmit = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("mock_submit"),
        ) { Text("提出する") }
    }

    if (showList) {
        AlertDialog(
            onDismissRequest = { showList = false },
            title = { Text("問題の一覧") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("● 回答済み　○ 未回答　★ 見直し印", style = MaterialTheme.typography.labelSmall)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 360.dp),
                    ) {
                        itemsIndexed(session.questions) { i, _ ->
                            NumberChip(
                                number = i + 1,
                                answered = session.answers[i] != null,
                                flagged = i in session.flags,
                                current = i == session.index,
                                onClick = {
                                    onGoTo(i)
                                    showList = false
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showList = false }) { Text("閉じる") } },
        )
    }
    if (showSubmit) {
        AlertDialog(
            onDismissRequest = { showSubmit = false },
            title = { Text("提出しますか？") },
            text = {
                Text(
                    if (session.unansweredCount > 0) {
                        "未回答が ${session.unansweredCount} 問あります。未回答は不正解として採点されます。"
                    } else {
                        "すべての問題に回答しています。提出すると、解答は変更できません。"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSubmit = false
                        onSubmit()
                    },
                    modifier = Modifier.testTag("mock_submit_confirm"),
                ) { Text("提出する") }
            },
            dismissButton = { TextButton(onClick = { showSubmit = false }) { Text("戻る") } },
        )
    }
    if (showQuit) {
        AlertDialog(
            onDismissRequest = { showQuit = false },
            title = { Text("模擬試験をやめますか？") },
            text = { Text("やめると、この試験の結果は記録されず、再開もできません。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showQuit = false
                        onQuit()
                    },
                    modifier = Modifier.testTag("mock_quit_confirm"),
                ) { Text("やめる") }
            },
            dismissButton = { TextButton(onClick = { showQuit = false }) { Text("続ける") } },
        )
    }
}

@Composable
private fun NumberChip(number: Int, answered: Boolean, flagged: Boolean, current: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val frame = if (answered) {
        Modifier.background(scheme.surfaceVariant).border(if (current) 2.dp else 1.dp, if (current) scheme.primary else scheme.outline)
    } else {
        Modifier.dashedBorder(if (current) scheme.primary else scheme.outline)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .then(frame)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$number", style = MaterialTheme.typography.bodyMedium)
            Text(
                (if (answered) "●" else "○") + (if (flagged) "★" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (flagged) scheme.primary else scheme.secondary,
            )
        }
    }
}

@Composable
fun MockResultScreen(
    session: MockSession,
    result: MockResult,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onHome() }
    val wrong = session.questions.indices.filter { session.answers[it] != session.questions[it].answerIndex }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 16.dp)) {
                    Text("MOCK RESULT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Text(
                        if (result.passed) "◯ 合格" else "✕ 不合格",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (result.passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("mock_verdict"),
                    )
                    Text(
                        "得点 ${result.correct} / ${result.total}（${result.percent}%）　未回答 ${result.unanswered}問",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag("mock_score"),
                    )
                }
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().dashedBorder(MaterialTheme.colorScheme.outline).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    result.categories.forEach { c ->
                        val ok = c.total == 0 || c.correct * 100 >= c.total * MockExam.PASS_CATEGORY_PERCENT
                        Text(
                            "${c.category.label}　${c.correct} / ${c.total}（${c.percent}%）　${if (ok) "◯" else "✕"}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("mock_category_${c.category.id}"),
                        )
                    }
                    Text(
                        "合格の目安：総合${MockExam.PASS_TOTAL_PERCENT}%以上（${(MockExam.TOTAL * MockExam.PASS_TOTAL_PERCENT + 99) / 100}問以上）、かつ、各分野${MockExam.PASS_CATEGORY_PERCENT}%以上。公式の基準を参考にした、アプリ内の判定です。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (wrong.isNotEmpty()) {
                item {
                    Text("間違えた問題・未回答（${wrong.size}問）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
                items(wrong) { i ->
                    val q = session.questions[i]
                    val mine = session.answers[i]
                    Column(modifier = Modifier.fillMaxWidth().testTag("mock_wrong_${q.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("問${i + 1}　${q.category.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        if (q.type == QuestionType.FILL) {
                            Text(q.passage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(q.text, style = MaterialTheme.typography.bodyLarge)
                        if (q.type == QuestionType.COUNT4) StatementLines(q, showMarks = true)
                        Text("あなたの解答: ${if (mine == null) "未回答" else answerText(q, mine)}", style = MaterialTheme.typography.bodyMedium)
                        Text("正解: ${correctText(q)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                        if (q.explanation.isNotBlank()) {
                            Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onHome,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("mock_home"),
        ) { Text("ホームへ") }
    }
}
