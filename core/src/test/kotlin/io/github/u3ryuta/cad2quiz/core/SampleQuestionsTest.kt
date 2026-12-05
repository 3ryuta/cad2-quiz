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
    fun 同梱の問題は形式を満たし各分野25問ある() {
        val questions = load()
        assertEquals(100, questions.size)
        Category.entries.forEach { category ->
            assertEquals(25, questions.count { it.category == category }, category.id)
        }
    }

    @Test
    fun 同梱の問題の正解位置はAからDに25問ずつ分かれている() {
        val questions = load()
        (0 until 4).forEach { index ->
            assertEquals(25, questions.count { it.answerIndex == index }, "正解位置 ${'A' + index}")
        }
    }

    @Test
    fun 同梱の問題のidは分野名と4桁の番号でできている() {
        load().forEach { q ->
            assertTrue(Regex("^${q.category.id}-\\d{4}$").matches(q.id), "idの形式が違います: ${q.id}")
        }
    }
}
