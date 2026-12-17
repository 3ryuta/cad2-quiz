package io.github.u3ryuta.cad2quiz.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SampleQuestionsTest {
    private val file = File("../app/src/main/assets/sample_questions.json")

    private fun load(): List<Question> {
        val result = QuestionFileParser.parse(file.readText(Charsets.UTF_8))
        assertIs<ParseResult.Success>(result)
        return result.questions
    }

    @Test
    fun 同梱の問題は形式を満たし各分野40問ある() {
        val questions = load()
        assertEquals(160, questions.size)
        Category.entries.forEach { category ->
            assertEquals(40, questions.count { it.category == category }, category.id)
        }
    }

    @Test
    fun 同梱の4択の正解位置はAからDに25問ずつ分かれている() {
        val choice4 = load().filter { it.type == QuestionType.CHOICE4 }
        assertEquals(100, choice4.size)
        (0 until 4).forEach { index ->
            assertEquals(25, choice4.count { it.answerIndex == index }, "正解位置 ${'A' + index}")
        }
    }

    @Test
    fun 同梱の新しい形式は種類ごとの数が決まっている() {
        val questions = load()
        assertEquals(16, questions.count { it.type == QuestionType.TRUE_FALSE })
        assertEquals(16, questions.count { it.type == QuestionType.CHOICE3 })
        assertEquals(16, questions.count { it.type == QuestionType.COUNT4 })
        assertEquals(12, questions.count { it.type == QuestionType.FILL })
        Category.entries.forEach { c ->
            val inCategory = questions.filter { it.category == c }
            assertEquals(4, inCategory.count { it.type == QuestionType.TRUE_FALSE }, "${c.id} 真偽")
            assertEquals(4, inCategory.count { it.type == QuestionType.CHOICE3 }, "${c.id} 3択")
            assertEquals(4, inCategory.count { it.type == QuestionType.COUNT4 }, "${c.id} いくつ")
            assertEquals(3, inCategory.count { it.type == QuestionType.FILL }, "${c.id} 穴埋め")
        }
    }

    @Test
    fun 同梱の問題で模擬試験を組み立てられる() {
        val exam = MockExam.plan(load())
        assertEquals(60, exam.size)
        Category.entries.forEach { c -> assertEquals(15, exam.count { it.category == c }, c.id) }
    }

    @Test
    fun 同梱の問題のidは分野名と4桁の番号でできている() {
        load().forEach { q ->
            assertTrue(Regex("^${q.category.id}-\\d{4}$").matches(q.id), "idの形式が違います: ${q.id}")
        }
    }
}
