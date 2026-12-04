package io.github.u3ryuta.cad2quiz.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.u3ryuta.cad2quiz.core.Question
import io.github.u3ryuta.cad2quiz.core.QuizSession

private const val LETTERS = "ABCD"

@Composable
fun QuizScreen(
    session: QuizSession,
    onAnswer: (Int) -> Unit,
    onNext: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val question = session.current ?: return
    val selected = session.selectedChoice
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onQuit, modifier = Modifier.testTag("quiz_quit")) {
                Icon(Icons.Default.Close, contentDescription = "演習をやめる")
            }
            Text(
                "SEC.0${question.category.ordinal + 1} ${question.category.id.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Q.${(session.index + 1).toString().padStart(2, '0')} / ${session.questions.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.testTag("quiz_progress"),
            )
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    question.text,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 12.dp).testTag("quiz_text"),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
            question.choices.forEachIndexed { i, text ->
                ChoiceRow(
                    index = i,
                    text = text,
                    state = choiceState(question, selected, i),
                    enabled = selected == null,
                    onClick = { onAnswer(i) },
                )
            }
            if (selected != null) Feedback(question, selected)
        }
        if (selected != null) {
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("quiz_next"),
            ) {
                Text(if (session.index + 1 >= session.questions.size) "結果を見る" else "次へ")
            }
        }
    }
}

private enum class ChoiceState { Idle, Correct, CorrectChosen, WrongChosen }

private fun choiceState(question: Question, selected: Int?, index: Int): ChoiceState = when {
    selected == null -> ChoiceState.Idle
    index == question.answerIndex && index == selected -> ChoiceState.CorrectChosen
    index == question.answerIndex -> ChoiceState.Correct
    index == selected -> ChoiceState.WrongChosen
    else -> ChoiceState.Idle
}

@Composable
private fun ChoiceRow(index: Int, text: String, state: ChoiceState, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (color, label) = when (state) {
        ChoiceState.Idle -> scheme.outline to null
        ChoiceState.Correct -> scheme.tertiary to "✓ 正解"
        ChoiceState.CorrectChosen -> scheme.tertiary to "✓ 正解（あなたの解答）"
        ChoiceState.WrongChosen -> scheme.primary to "✗ あなたの解答"
    }
    val frame = if (state == ChoiceState.Idle) {
        Modifier.dashedBorder(color)
    } else {
        Modifier.background(scheme.surfaceVariant).border(BorderStroke(2.dp, color))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(frame)
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("choice_$index"),
        verticalArrangement = Arrangement.Center,
    ) {
        Row {
            Text("${LETTERS[index]}.", style = MaterialTheme.typography.labelLarge, color = if (state == ChoiceState.Idle) scheme.secondary else color)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun Feedback(question: Question, selected: Int) {
    val correct = selected == question.answerIndex
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
            .testTag("quiz_feedback"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            if (correct) "◯ 正解です" else "✕ 不正解です。正解は ${LETTERS[question.answerIndex]}",
            style = MaterialTheme.typography.titleSmall,
            color = if (correct) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
        )
        if (question.explanation.isNotBlank()) {
            Text(question.explanation, style = MaterialTheme.typography.bodyMedium)
        }
        val footer = buildList {
            if (question.source.isNotBlank()) add("出典: ${question.source}")
            if (!question.reviewed) add("未確認の問題")
        }
        if (footer.isNotEmpty()) {
            Text(footer.joinToString(" ・ "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ResultScreen(
    session: QuizSession,
    reviewPending: Int,
    onHome: () -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = session.questions.size
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("RESULT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 16.dp))
            Text("${session.correctCount} / $total 問正解", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("result_score"))
            val wrong = session.wrongQuestions
            if (wrong.isEmpty()) {
                Text("全問正解です", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.tertiary)
            } else {
                Text("間違えた問題（${wrong.size}問）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                wrong.forEach { q ->
                    Column(modifier = Modifier.fillMaxWidth().testTag("result_wrong_${q.id}")) {
                        Text(q.text, style = MaterialTheme.typography.bodyLarge)
                        Text("正解: ${LETTERS[q.answerIndex]}. ${q.choices[q.answerIndex]}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                        HorizontalDivider(modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        Column(modifier = Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reviewPending > 0) {
                Button(onClick = onReview, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("result_review")) {
                    Text("復習待ち $reviewPending 問を解く")
                }
            }
            OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("result_home")) {
                Text("ホームへ")
            }
        }
    }
}
