package io.github.u3ryuta.cad2quiz.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class QuestionFileParserTest {
    private fun failure(json: String): List<String> {
        val result = QuestionFileParser.parse(json)
        assertIs<ParseResult.Failure>(result)
        return result.errors
    }

    @Test
    fun 正しいファイルを読み込める() {
        val result = QuestionFileParser.parse(validQuestionJson())
        assertIs<ParseResult.Success>(result)
        val q = result.questions.single()
        assertEquals("concept-1", q.id)
        assertEquals(Category.CONCEPT, q.category)
        assertEquals(listOf("a", "b", "c", "d"), q.choices)
        assertEquals(1, q.answerIndex)
        assertTrue(q.reviewed)
    }

    @Test
    fun reviewedを省略するとfalseになる() {
        val json = """{"schemaVersion":1,"app":"cad2-quiz-questions","questions":[
            {"id":"x","category":"data","text":"t","choices":["a","b","c","d"],"answerIndex":0}]}"""
        val result = QuestionFileParser.parse(json)
        assertIs<ParseResult.Success>(result)
        assertEquals(false, result.questions.single().reviewed)
        assertEquals("", result.questions.single().explanation)
    }

    @Test
    fun JSONでない文字列は読み込まない() {
        assertTrue(failure("これはJSONではない").isNotEmpty())
    }

    @Test
    fun appが違うファイルは読み込まない() {
        val errors = failure(validQuestionJson().replace("cad2-quiz-questions", "other"))
        assertTrue(errors.any { it.contains("app") })
    }

    @Test
    fun 新しいschemaVersionは読み込まない() {
        val errors = failure(validQuestionJson().replace("\"schemaVersion\": 1", "\"schemaVersion\": 2"))
        assertTrue(errors.any { it.contains("schemaVersion") })
    }

    @Test
    fun 選択肢が4つでないと読み込まない() {
        val json = validQuestionJson().replace("[\"a\",\"b\",\"c\",\"d\"]", "[\"a\",\"b\",\"c\"]")
        assertTrue(failure(json).any { it.contains("choices") })
    }

    @Test
    fun 選択肢が空文字だと読み込まない() {
        val json = validQuestionJson().replace("[\"a\",\"b\",\"c\",\"d\"]", "[\"a\",\"\",\"c\",\"d\"]")
        assertTrue(failure(json).any { it.contains("choices") })
    }

    @Test
    fun answerIndexが範囲外だと読み込まない() {
        assertTrue(failure(validQuestionJson().replace("\"answerIndex\":1", "\"answerIndex\":4")).any { it.contains("answerIndex") })
        assertTrue(failure(validQuestionJson().replace("\"answerIndex\":1", "\"answerIndex\":-1")).any { it.contains("answerIndex") })
    }

    @Test
    fun categoryが不正だと読み込まない() {
        assertTrue(failure(validQuestionJson().replace("\"concept\",\"text\"", "\"unknown\",\"text\"")).any { it.contains("category") })
    }

    @Test
    fun idが重複すると読み込まない() {
        val extra = """,{"id":"concept-1","category":"concept","text":"別","choices":["a","b","c","d"],"answerIndex":0}"""
        assertTrue(failure(validQuestionJson(extra)).any { it.contains("重複") })
    }

    @Test
    fun 複数の誤りをまとめて報告する() {
        val extra = """,{"id":"","category":"zzz","text":"","choices":[],"answerIndex":9}"""
        assertTrue(failure(validQuestionJson(extra)).size >= 4)
    }

    @Test
    fun 既存のidと重なるものを見つける() {
        val incoming = listOf(question("a"), question("b"), question("c"))
        assertEquals(listOf("b"), QuestionMerge.conflictingIds(listOf("b", "z"), incoming))
        assertEquals(emptyList(), QuestionMerge.conflictingIds(emptyList(), incoming))
    }

    @Test
    fun 既存にないidの問題だけを返す() {
        val incoming = listOf(question("a"), question("b"), question("c"))
        assertEquals(listOf("a", "c"), QuestionMerge.newQuestions(listOf("b", "z"), incoming).map { it.id })
    }

    @Test
    fun 既存のidがなければ全部返す() {
        val incoming = listOf(question("a"), question("b"))
        assertEquals(listOf("a", "b"), QuestionMerge.newQuestions(emptyList(), incoming).map { it.id })
    }

    @Test
    fun すべて既存なら何も返さない() {
        val incoming = listOf(question("a"), question("b"))
        assertEquals(emptyList(), QuestionMerge.newQuestions(listOf("a", "b"), incoming))
    }
}
