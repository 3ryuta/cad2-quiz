package io.github.u3ryuta.cad2quiz.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackupCodecTest {
    private val appId = "io.github.u3ryuta.cad2quiz"

    private fun failure(text: String): String {
        val result = BackupCodec.decode(appId, text)
        assertIs<BackupResult.Failure>(result)
        return result.message
    }

    @Test
    fun 書き出して読み込むと元に戻る() {
        val original = listOf(
            Progress("b", false, 3, 1, 2000L),
            Progress("a", true, 2, 2, 1000L),
        )
        val text = BackupCodec.encode(appId, original, 5000L)
        val result = BackupCodec.decode(appId, text)
        assertIs<BackupResult.Success>(result)
        assertEquals(original.sortedBy { it.questionId }, result.progress)
    }

    @Test
    fun 空の履歴も書き出して読み込める() {
        val result = BackupCodec.decode(appId, BackupCodec.encode(appId, emptyList(), 0L))
        assertIs<BackupResult.Success>(result)
        assertEquals(emptyList(), result.progress)
    }

    @Test
    fun 別のアプリのファイルは読み込まない() {
        val text = BackupCodec.encode("other.app", emptyList(), 0L)
        assertTrue(failure(text).contains("このアプリ"))
    }

    @Test
    fun 新しいschemaVersionは読み込まない() {
        val text = """{"schemaVersion":3,"app":"$appId","progress":[]}"""
        assertTrue(failure(text).contains("schemaVersion"))
    }

    @Test
    fun JSONでない文字列は読み込まない() {
        assertTrue(failure("xxx").contains("JSON"))
    }

    @Test
    fun 正解数が試行回数を超えると読み込まない() {
        val text = """{"schemaVersion":1,"app":"$appId","progress":[
            {"questionId":"a","lastCorrect":true,"attempts":1,"correctCount":2,"lastAnsweredAt":1}]}"""
        assertTrue(failure(text).contains("correctCount"))
    }

    @Test
    fun questionIdが重複すると読み込まない() {
        val row = """{"questionId":"a","lastCorrect":true,"attempts":1,"correctCount":1,"lastAnsweredAt":1}"""
        val text = """{"schemaVersion":1,"app":"$appId","progress":[$row,$row]}"""
        assertTrue(failure(text).contains("重複"))
    }

    private val mock = MockRecord(
        2000L, 45, 60, 1, true,
        listOf(CategoryScore(Category.CONCEPT, 12, 15), CategoryScore(Category.MODELING, 11, 15), CategoryScore(Category.DATA, 11, 15), CategoryScore(Category.UTILIZATION, 11, 15)),
    )

    @Test
    fun 模擬試験の履歴も書き出して読み込むと元に戻る() {
        val progress = listOf(Progress("a", true, 1, 1, 1000L))
        val text = BackupCodec.encode(appId, progress, 5000L, listOf(mock))
        val result = BackupCodec.decode(appId, text)
        assertIs<BackupResult.Success>(result)
        assertEquals(progress, result.progress)
        assertEquals(listOf(mock), result.mockResults)
    }

    @Test
    fun 版1の学習データは模擬試験の履歴なしで読み込める() {
        val text = """{"schemaVersion":1,"app":"$appId","progress":[
            {"questionId":"a","lastCorrect":true,"attempts":1,"correctCount":1,"lastAnsweredAt":1}]}"""
        val result = BackupCodec.decode(appId, text)
        assertIs<BackupResult.Success>(result)
        assertEquals(1, result.progress.size)
        assertEquals(emptyList(), result.mockResults)
    }

    @Test
    fun 壊れた模擬試験の履歴は読み込まない() {
        val text = """{"schemaVersion":2,"app":"$appId","progress":[],"mockResults":[{"finishedAt":1}]}"""
        assertTrue(failure(text).contains("模擬試験"))
    }

    @Test
    fun 書き出しはschemaVersion2になる() {
        assertTrue(BackupCodec.encode(appId, emptyList(), 0L).contains("\"schemaVersion\": 2"))
    }
}
