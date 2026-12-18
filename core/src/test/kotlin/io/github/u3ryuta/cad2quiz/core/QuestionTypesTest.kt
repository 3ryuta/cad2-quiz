package io.github.u3ryuta.cad2quiz.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class QuestionTypesTest {
    private fun failure(json: String): List<String> {
        val result = QuestionFileParser.parse(json)
        assertIs<ParseResult.Failure>(result)
        return result.errors
    }

    private fun success(json: String): List<Question> {
        val result = QuestionFileParser.parse(json)
        assertIs<ParseResult.Success>(result)
        return result.questions
    }

    private fun tf(extra: String = "") =
        """{"id":"data-1","category":"data","type":"truefalse","text":"文","choices":["正しい","誤っている"],"answerIndex":1$extra}"""

    private fun count4(correct: List<Boolean>, answerIndex: Int) =
        """{"id":"data-2","category":"data","type":"count4","text":"次の文a〜dのうち正しいものはいくつか。",
            "statements":[${correct.joinToString(",") { """{"text":"文","correct":$it}""" }}],
            "choices":["1","2","3","4"],"answerIndex":$answerIndex}"""

    private fun fill(passage: String = "文章（ ① ）と（ ② ）", blank: String = "①", choices: String = (1..9).joinToString(",") { "\"語$it\"" }) =
        """{"id":"data-3","category":"data","type":"fill","text":"空欄に入る語句は。","passage":"$passage","blank":"$blank",
            "choices":[$choices],"answerIndex":2}"""

    @Test
    fun typeを省略すると4択になる() {
        assertEquals(QuestionType.CHOICE4, success(validQuestionJson()).single().type)
    }

    @Test
    fun 真偽問題を読み込める() {
        val q = success(v2Json(tf())).single()
        assertEquals(QuestionType.TRUE_FALSE, q.type)
        assertEquals(2, q.choices.size)
        assertEquals(1, q.answerIndex)
    }

    @Test
    fun 真偽問題は選択肢が2つでないと読み込まない() {
        val json = v2Json(tf().replace("[\"正しい\",\"誤っている\"]", "[\"正しい\",\"誤っている\",\"不明\"]"))
        assertTrue(failure(json).any { it.contains("choices") })
    }

    @Test
    fun 真偽問題のanswerIndexが範囲外だと読み込まない() {
        assertTrue(failure(v2Json(tf().replace("\"answerIndex\":1", "\"answerIndex\":2"))).any { it.contains("answerIndex") })
    }

    @Test
    fun 三択問題を読み込める() {
        val json = """{"id":"data-4","category":"data","type":"choice3","text":"文","choices":["a","b","c"],"answerIndex":2}"""
        assertEquals(QuestionType.CHOICE3, success(v2Json(json)).single().type)
    }

    @Test
    fun 正しい文の数と一致するcount4を読み込める() {
        val q = success(v2Json(count4(listOf(true, false, true, false), 1))).single()
        assertEquals(QuestionType.COUNT4, q.type)
        assertEquals(4, q.statements.size)
        assertEquals(listOf(true, false, true, false), q.statements.map { it.correct })
    }

    @Test
    fun count4の正解が文の正誤と食い違うと読み込まない() {
        val errors = failure(v2Json(count4(listOf(true, false, true, false), 2)))
        assertTrue(errors.any { it.contains("answerIndex") && it.contains("正しい文") })
    }

    @Test
    fun count4で正しい文が1つもないと読み込まない() {
        assertTrue(failure(v2Json(count4(listOf(false, false, false, false), 0))).any { it.contains("正しい文が1つもありません") })
    }

    @Test
    fun count4の文が4つでないと読み込まない() {
        assertTrue(failure(v2Json(count4(listOf(true, false, true), 1))).any { it.contains("statements") })
    }

    @Test
    fun 穴埋め問題を読み込める() {
        val q = success(v2Json(fill())).single()
        assertEquals(QuestionType.FILL, q.type)
        assertEquals(9, q.choices.size)
        assertEquals("①", q.blank)
        assertTrue(q.passage.contains("（ ① ）"))
    }

    @Test
    fun 穴埋め問題の文章に空欄がないと読み込まない() {
        assertTrue(failure(v2Json(fill(passage = "空欄のない文章"))).any { it.contains("passage") })
    }

    @Test
    fun 穴埋め問題の語群が9個でないと読み込まない() {
        val json = v2Json(fill(choices = (1..8).joinToString(",") { "\"語$it\"" }))
        assertTrue(failure(json).any { it.contains("choices") })
    }

    @Test
    fun 穴埋め問題の語群に重複があると読み込まない() {
        val json = v2Json(fill(choices = (1..8).joinToString(",") { "\"語$it\"" } + ",\"語1\""))
        assertTrue(failure(json).any { it.contains("重複") })
    }

    @Test
    fun 知らないtypeは読み込まない() {
        assertTrue(failure(v2Json(tf().replace("truefalse", "essay"))).any { it.contains("type") })
    }

    @Test
    fun 問題文の説明用のstatementsは書き出して読み戻せる() {
        val list = listOf(Statement("あ", true), Statement("い", false), Statement("う", true), Statement("え", false))
        assertEquals(list, QuestionCodec.statementsFromJson(QuestionCodec.statementsToJson(list)))
    }

    @Test
    fun 壊れたstatementsはnullになる() {
        assertEquals(null, QuestionCodec.statementsFromJson("これはJSONではない"))
        assertEquals(null, QuestionCodec.statementsFromJson("[{\"text\":\"あ\"}]"))
    }

    @Test
    fun 空のstatementsは空のリストになる() {
        assertEquals(emptyList(), QuestionCodec.statementsFromJson("[]"))
    }
}
