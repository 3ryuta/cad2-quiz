package io.github.u3ryuta.cad2quiz.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SampleQuestionsTest {
    private val file = File("../app/src/main/assets/sample_questions.json")

    @Test
    fun 同梱のサンプル問題は形式を満たし各分野5問ある() {
        val result = QuestionFileParser.parse(file.readText(Charsets.UTF_8))
        assertIs<ParseResult.Success>(result)
        assertEquals(20, result.questions.size)
        Category.entries.forEach { category ->
            assertEquals(5, result.questions.count { it.category == category }, category.id)
        }
    }
}
