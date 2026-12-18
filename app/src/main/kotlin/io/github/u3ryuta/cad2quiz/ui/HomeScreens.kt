package io.github.u3ryuta.cad2quiz.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.u3ryuta.cad2quiz.core.Category
import io.github.u3ryuta.cad2quiz.core.CategoryStats
import io.github.u3ryuta.cad2quiz.core.MockRecord
import io.github.u3ryuta.cad2quiz.core.SessionMode

private fun accuracyText(stats: CategoryStats): String =
    stats.accuracyPercent?.let { "正答率 $it%" } ?: "未解答"

private fun sectionCode(category: Category): String =
    "SEC.0${category.ordinal + 1} ${category.id.uppercase()}"

private fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(ms))

private fun verdict(record: MockRecord): String = if (record.passed) "◯ 合格" else "✕ 不合格"

@Composable
fun HomeScreen(
    stats: List<CategoryStats>,
    overall: CategoryStats,
    lastMock: MockRecord?,
    onStart: (Category?, SessionMode) -> Unit,
    onStartMock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("CAD2 QUIZ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text("3次元CAD利用技術者試験 2級", style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dashedBorder(MaterialTheme.colorScheme.outline)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("REVIEW", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text("復習待ち ${overall.reviewPending} 問", style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = { onStart(null, SessionMode.REVIEW_ONLY) },
                    enabled = overall.reviewPending > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("start_review"),
                ) { Text("復習待ちだけを解く") }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dashedBorder(MaterialTheme.colorScheme.outline)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("MOCK EXAM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text("模擬試験　60問・60分", style = MaterialTheme.typography.headlineSmall)
                if (lastMock != null) {
                    Text(
                        "前回：${lastMock.correct} / ${lastMock.total}問　${verdict(lastMock)}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("home_last_mock"),
                    )
                }
                Button(
                    onClick = onStartMock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("start_mock"),
                ) { Text("模擬試験を始める") }
            }
        }
        item {
            Text("分野を選んで10問", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
        items(stats, key = { it.category?.id ?: "overall" }) { s ->
            val category = s.category ?: return@items
            MenuRow(
                tag = "category_${category.id}",
                code = sectionCode(category),
                title = category.label,
                detail = "${s.total}問 ・ ${accuracyText(s)}",
                badge = if (s.reviewPending > 0) "復習 ${s.reviewPending}" else null,
                enabled = s.total > 0,
                onClick = { onStart(category, SessionMode.ALL) },
            )
        }
        item {
            MenuRow(
                tag = "category_all",
                code = "ALL",
                title = "全分野",
                detail = "${overall.total}問 ・ ${accuracyText(overall)}",
                badge = null,
                enabled = overall.total > 0,
                onClick = { onStart(null, SessionMode.ALL) },
            )
        }
    }
}

@Composable
private fun MenuRow(
    tag: String,
    code: String,
    title: String,
    detail: String,
    badge: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .dashedBorder(MaterialTheme.colorScheme.outline)
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary.copy(alpha = alpha))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
        }
        if (badge != null) {
            Text(badge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun HistoryScreen(
    stats: List<CategoryStats>,
    overall: CategoryStats,
    mockResults: List<MockRecord>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("HISTORY", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text("履歴", style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dashedBorder(MaterialTheme.colorScheme.outline)
                    .padding(16.dp)
                    .testTag("history_overall"),
            ) {
                Text("全体", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text(accuracyText(overall), style = MaterialTheme.typography.headlineSmall)
                Text("解答 ${overall.attempts}回 ・ 復習待ち ${overall.reviewPending}問", style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(stats, key = { it.category?.id ?: "overall" }) { s ->
            val category = s.category ?: return@items
            Column(modifier = Modifier.fillMaxWidth().testTag("history_${category.id}")) {
                Text(sectionCode(category), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text(category.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${accuracyText(s)} ・ 解答 ${s.attempts}回 ・ 復習待ち ${s.reviewPending}問",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        item {
            Text(
                "MOCK EXAM",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (mockResults.isEmpty()) {
            item {
                Text(
                    "まだ模擬試験を受けていません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("history_mock_empty"),
                )
            }
        } else {
            items(mockResults.take(10)) { r ->
                Column(modifier = Modifier.fillMaxWidth().testTag("history_mock_item")) {
                    Text("${formatDate(r.finishedAt)}　${verdict(r)}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${r.correct} / ${r.total}問 ・ 未回答 ${r.unanswered}問",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        r.categories.joinToString(" ・ ") { "${it.category.label} ${it.correct}/${it.total}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    versionName: String,
    repositoryUrl: String,
    onImportQuestions: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenRepository: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SETTINGS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                Text("設定", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.padding(4.dp))
            }
        }
        item { SettingRow("settings_import_questions", "問題ファイルを読み込む", "JSON形式の問題を追加します", onImportQuestions) }
        item { SettingRow("settings_export_backup", "学習データを書き出す", "解答の履歴と復習の状態をJSONに保存します", onExportBackup) }
        item { SettingRow("settings_import_backup", "学習データを読み込む", "今の履歴は読み込む内容で置き換わります", onImportBackup) }
        item {
            Text(
                "ABOUT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            )
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).testTag("settings_version")) {
                Text("バージョン", style = MaterialTheme.typography.bodyLarge)
                Text("v$versionName", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { SettingRow("settings_repository", "GitHubリポジトリ", repositoryUrl, onOpenRepository) }
    }
}

@Composable
private fun SettingRow(tag: String, title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp)
            .testTag(tag),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
