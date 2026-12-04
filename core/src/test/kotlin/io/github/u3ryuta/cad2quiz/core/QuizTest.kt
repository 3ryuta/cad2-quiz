package io.github.u3ryuta.cad2quiz.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionPlannerTest {
    private val questions = (1..12).map { question("c$it", Category.CONCEPT) } +
        (1..3).map { question("m$it", Category.MODELING) }

    @Test
    fun 分野を選ぶとその分野から10問出る() {
        val picked = SessionPlanner.plan(questions, emptyMap(), Category.CONCEPT, SessionMode.ALL, 10, Random(1))
        assertEquals(10, picked.size)
        assertTrue(picked.all { it.category == Category.CONCEPT })
        assertEquals(10, picked.map { it.id }.toSet().size)
    }

    @Test
    fun 問題が足りなければある分だけ出る() {
        val picked = SessionPlanner.plan(questions, emptyMap(), Category.MODELING, SessionMode.ALL, 10, Random(1))
        assertEquals(3, picked.size)
    }

    @Test
    fun 分野を指定しないと全分野から出る() {
        val picked = SessionPlanner.plan(questions, emptyMap(), null, SessionMode.ALL, 15, Random(1))
        assertEquals(15, picked.size)
    }

    @Test
    fun 復習だけを選ぶと直近が不正解の問題だけ出る() {
        val progress = mapOf(
            "c1" to progress("c1", false),
            "c2" to progress("c2", true),
            "m1" to progress("m1", false),
        )
        val picked = SessionPlanner.plan(questions, progress, null, SessionMode.REVIEW_ONLY, 10, Random(1))
        assertEquals(setOf("c1", "m1"), picked.map { it.id }.toSet())
    }

    @Test
    fun 復習だけで該当がなければ空になる() {
        val picked = SessionPlanner.plan(questions, emptyMap(), null, SessionMode.REVIEW_ONLY, 10, Random(1))
        assertEquals(emptyList(), picked)
    }

    @Test
    fun 問題が0件でも落ちない() {
        assertEquals(emptyList(), SessionPlanner.plan(emptyList(), emptyMap(), null, SessionMode.ALL, 10, Random(1)))
    }
}

class QuizSessionTest {
    private val qs = listOf(question("a", answerIndex = 1), question("b", answerIndex = 2))

    @Test
    fun 解答すると正誤が記録され次へ進める() {
        var s = QuizSession(qs)
        assertFalse(s.answered)
        s = s.answer(1)
        assertTrue(s.answered)
        assertEquals(1, s.selectedChoice)
        s = s.next()
        assertEquals(1, s.index)
        assertFalse(s.answered)
    }

    @Test
    fun 解答済みの問題には答え直せない() {
        val s = QuizSession(qs).answer(1).answer(3)
        assertEquals(listOf(1), s.answers)
    }

    @Test
    fun 解答前は次へ進めない() {
        assertEquals(0, QuizSession(qs).next().index)
    }

    @Test
    fun 範囲外の選択肢は無視する() {
        assertEquals(emptyList(), QuizSession(qs).answer(4).answers)
        assertEquals(emptyList(), QuizSession(qs).answer(-1).answers)
    }

    @Test
    fun 最後まで解くと終了し正答数と間違いが分かる() {
        var s = QuizSession(qs)
        s = s.answer(1).next()
        s = s.answer(0).next()
        assertTrue(s.finished)
        assertNull(s.current)
        assertEquals(1, s.correctCount)
        assertEquals(listOf("b"), s.wrongQuestions.map { it.id })
    }

    @Test
    fun 終了後の操作は何も起こさない() {
        val done = QuizSession(qs, index = 2, answers = listOf(1, 2))
        assertEquals(done, done.answer(0))
        assertEquals(done, done.next())
    }
}

class ProgressUpdaterTest {
    @Test
    fun 初めての解答は1回として記録される() {
        val p = ProgressUpdater.record(null, "a", false, 100L)
        assertEquals(Progress("a", false, 1, 0, 100L), p)
    }

    @Test
    fun 不正解のあと正解すると復習待ちから外れる() {
        val first = ProgressUpdater.record(null, "a", false, 100L)
        val second = ProgressUpdater.record(first, "a", true, 200L)
        assertEquals(Progress("a", true, 2, 1, 200L), second)
    }

    @Test
    fun 正解のあと不正解だと復習待ちになる() {
        val first = ProgressUpdater.record(null, "a", true, 100L)
        val second = ProgressUpdater.record(first, "a", false, 200L)
        assertEquals(Progress("a", false, 2, 1, 200L), second)
    }
}

class StatsTest {
    private val questions = listOf(
        question("c1", Category.CONCEPT),
        question("c2", Category.CONCEPT),
        question("m1", Category.MODELING),
    )

    @Test
    fun 分野ごとの正答率と復習待ちを数える() {
        val progress = mapOf(
            "c1" to Progress("c1", false, 3, 1, 1L),
            "c2" to Progress("c2", true, 1, 1, 1L),
        )
        val stats = Stats.byCategory(questions, progress)
        val concept = stats.first { it.category == Category.CONCEPT }
        assertEquals(2, concept.total)
        assertEquals(4, concept.attempts)
        assertEquals(2, concept.correct)
        assertEquals(50, concept.accuracyPercent)
        assertEquals(1, concept.reviewPending)
        val modeling = stats.first { it.category == Category.MODELING }
        assertNull(modeling.accuracyPercent)
        assertEquals(0, modeling.reviewPending)
    }

    @Test
    fun 正答率は四捨五入する() {
        val s = CategoryStats(Category.DATA, 1, 3, 2, 0)
        assertEquals(67, s.accuracyPercent)
    }

    @Test
    fun 全体の合計を出せる() {
        val progress = mapOf("c1" to Progress("c1", false, 2, 1, 1L), "m1" to Progress("m1", true, 1, 1, 1L))
        val overall = Stats.overall(Stats.byCategory(questions, progress))
        assertEquals(3, overall.total)
        assertEquals(3, overall.attempts)
        assertEquals(2, overall.correct)
        assertEquals(1, overall.reviewPending)
        assertEquals(67, overall.accuracyPercent)
    }

    @Test
    fun 問題一覧にない履歴は数えない() {
        val progress = mapOf("deleted" to Progress("deleted", false, 5, 0, 1L))
        val overall = Stats.overall(Stats.byCategory(questions, progress))
        assertEquals(0, overall.attempts)
    }
}
