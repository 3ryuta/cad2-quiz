package io.github.u3ryuta.cad2quiz.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun fullPool(): List<Question> = Category.entries.flatMap { c ->
    val p = c.id
    (1..6).map { question("$p-tf$it", c, type = QuestionType.TRUE_FALSE) } +
        (1..6).map { question("$p-c3$it", c, type = QuestionType.CHOICE3) } +
        (1..6).map { question("$p-ct$it", c, type = QuestionType.COUNT4) } +
        listOf("A", "B").flatMap { g ->
            listOf("①", "②", "③").map { b -> fillQuestion("$p-f$g$b", c, "文章$p$g（ ① ）（ ② ）（ ③ ）", b) }
        } +
        (1..5).map { question("$p-p$it", c) }
}

class MockPlanTest {
    @Test
    fun 模擬試験は60問で各分野15問ずつになる() {
        val picked = MockExam.plan(fullPool(), Random(1))
        assertEquals(60, picked.size)
        Category.entries.forEach { c -> assertEquals(15, picked.count { it.category == c }, c.id) }
        assertEquals(60, picked.map { it.id }.toSet().size)
    }

    @Test
    fun 形式の内訳は真偽16_3択16_いくつ16_穴埋め12になる() {
        val picked = MockExam.plan(fullPool(), Random(2))
        assertEquals(16, picked.count { it.type == QuestionType.TRUE_FALSE })
        assertEquals(16, picked.count { it.type == QuestionType.CHOICE3 })
        assertEquals(16, picked.count { it.type == QuestionType.COUNT4 })
        assertEquals(12, picked.count { it.type == QuestionType.FILL })
    }

    @Test
    fun 四択の問題は模擬試験に出ない() {
        assertTrue(MockExam.plan(fullPool(), Random(3)).none { it.type == QuestionType.CHOICE4 })
    }

    @Test
    fun 穴埋めは同じ文章の空欄がまとまって並ぶ() {
        val picked = MockExam.plan(fullPool(), Random(4))
        val fills = picked.filter { it.type == QuestionType.FILL }
        fills.chunked(3).forEach { group ->
            assertEquals(1, group.map { it.passage }.toSet().size)
            assertEquals(listOf("①", "②", "③"), group.map { it.blank })
        }
        val firstFill = picked.indexOfFirst { it.type == QuestionType.FILL }
        assertTrue(picked.drop(firstFill).all { it.type == QuestionType.FILL }, "穴埋めは最後にまとまる")
    }

    @Test
    fun 出題の順は真偽_3択_いくつ_穴埋めになる() {
        val order = MockExam.plan(fullPool(), Random(5)).map { it.type }
        val distinct = order.fold(mutableListOf<QuestionType>()) { acc, t -> if (acc.lastOrNull() != t) acc.add(t); acc }
        assertEquals(
            listOf(QuestionType.TRUE_FALSE, QuestionType.CHOICE3, QuestionType.COUNT4, QuestionType.FILL),
            distinct,
        )
    }

    @Test
    fun 乱数が違えば、問題の選び方も変わる() {
        val a = MockExam.plan(fullPool(), Random(10)).map { it.id }
        val b = MockExam.plan(fullPool(), Random(11)).map { it.id }
        assertFalse(a == b)
    }

    @Test
    fun ある形式が足りないときは、同じ分野の別の形式で補う() {
        val lack = fullPool().filterNot { it.category == Category.DATA && it.type == QuestionType.TRUE_FALSE && it.id.endsWith("tf4") }
            .filterNot { it.category == Category.DATA && it.type == QuestionType.TRUE_FALSE && it.id.endsWith("tf5") }
            .filterNot { it.category == Category.DATA && it.type == QuestionType.TRUE_FALSE && it.id.endsWith("tf6") }
        val picked = MockExam.plan(lack, Random(6))
        assertEquals(60, picked.size)
        assertEquals(15, picked.count { it.category == Category.DATA })
    }

    @Test
    fun 問題が足りなければ60問に届かない() {
        val few = fullPool().filter { it.category != Category.UTILIZATION }
        assertEquals(45, MockExam.plan(few, Random(7)).size)
    }

    @Test
    fun 問題が0件でも落ちない() {
        assertEquals(emptyList(), MockExam.plan(emptyList(), Random(8)))
    }
}

class MockGraderTest {
    private fun exam(): List<Question> = Category.entries.flatMap { c ->
        (1..15).map { question("${c.id}-$it", c, answerIndex = 0, type = QuestionType.CHOICE3) }
    }

    private fun answersWithCorrectPerCategory(counts: List<Int>): List<Int?> {
        val qs = exam()
        val used = IntArray(4)
        return qs.map { q ->
            val ci = Category.entries.indexOf(q.category)
            if (used[ci] < counts[ci]) { used[ci]++; 0 } else 1
        }
    }

    @Test
    fun 全問正解は合格() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(15, 15, 15, 15)))
        assertEquals(60, result.correct)
        assertTrue(result.passed)
    }

    @Test
    fun 総合42問かつ各分野8問以上なら合格() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(11, 11, 10, 10)))
        assertEquals(42, result.correct)
        assertTrue(result.passed)
    }

    @Test
    fun 総合41問は不合格() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(11, 10, 10, 10)))
        assertEquals(41, result.correct)
        assertFalse(result.passed)
    }

    @Test
    fun 総合が足りていても1つの分野が7問なら不合格() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(15, 15, 13, 7)))
        assertEquals(50, result.correct)
        assertFalse(result.passed)
    }

    @Test
    fun 各分野がちょうど8問でも総合が足りなければ不合格() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(8, 8, 8, 8)))
        assertFalse(result.passed)
    }

    @Test
    fun 分野別の得点と正答率が出る() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(15, 12, 9, 0)))
        assertEquals(listOf(15, 12, 9, 0), result.categories.map { it.correct })
        assertEquals(listOf(100, 80, 60, 0), result.categories.map { it.percent })
        assertTrue(result.categories.all { it.total == 15 })
    }

    @Test
    fun 未回答は不正解として数える() {
        val answers: List<Int?> = exam().map { null }
        val result = MockGrader.grade(exam(), answers)
        assertEquals(0, result.correct)
        assertEquals(60, result.unanswered)
        assertFalse(result.passed)
    }

    @Test
    fun 問題と解答の数が違うとエラーになる() {
        val ex = runCatching { MockGrader.grade(exam(), listOf(0)) }.exceptionOrNull()
        assertTrue(ex is IllegalArgumentException)
    }

    @Test
    fun 問題が0件なら合格にならない() {
        assertFalse(MockGrader.grade(emptyList(), emptyList()).passed)
    }

    @Test
    fun 結果から履歴の記録を作れる() {
        val result = MockGrader.grade(exam(), answersWithCorrectPerCategory(listOf(15, 15, 15, 15)))
        val record = result.toRecord(1234L)
        assertEquals(1234L, record.finishedAt)
        assertEquals(60, record.correct)
        assertTrue(record.passed)
        assertEquals(4, record.categories.size)
    }
}

class MockSessionTest {
    private val qs = (1..3).map { question("q$it", type = QuestionType.CHOICE3, answerIndex = 0) }

    @Test
    fun 残り時間は経過に応じて減り0で止まる() {
        val s = MockSession.start(qs, 1_000L)
        assertEquals(MockExam.DURATION_MS, s.remainingMs(1_000L))
        assertEquals(MockExam.DURATION_MS - 30_000L, s.remainingMs(31_000L))
        assertEquals(0L, s.remainingMs(1_000L + MockExam.DURATION_MS))
        assertEquals(0L, s.remainingMs(1_000L + MockExam.DURATION_MS + 5_000L))
    }

    @Test
    fun 時間切れは残り時間が0になった時点で判定される() {
        val s = MockSession.start(qs, 0L)
        assertFalse(s.isTimeUp(MockExam.DURATION_MS - 1))
        assertTrue(s.isTimeUp(MockExam.DURATION_MS))
    }

    @Test
    fun 解答を選び直せる() {
        var s = MockSession.start(qs, 0L).select(2)
        assertEquals(2, s.answers[0])
        s = s.select(0)
        assertEquals(0, s.answers[0])
        assertEquals(1, s.answeredCount)
    }

    @Test
    fun 範囲外の選択肢は無視する() {
        val s = MockSession.start(qs, 0L).select(3)
        assertEquals(null, s.answers[0])
    }

    @Test
    fun 解答を消せる() {
        val s = MockSession.start(qs, 0L).select(1).clearAnswer()
        assertEquals(null, s.answers[0])
        assertEquals(3, s.unansweredCount)
    }

    @Test
    fun 前後の問題へ移動でき端で止まる() {
        var s = MockSession.start(qs, 0L)
        assertEquals(0, s.previous().index)
        s = s.next().next()
        assertEquals(2, s.index)
        assertEquals(2, s.next().index)
        assertEquals(1, s.goTo(1).index)
        assertEquals(2, s.goTo(99).index)
    }

    @Test
    fun 問題ごとに解答が保たれる() {
        val s = MockSession.start(qs, 0L).select(1).next().select(2).previous()
        assertEquals(listOf(1, 2, null), s.answers)
        assertEquals(1, s.answers[s.index])
    }

    @Test
    fun 見直しの印を付けたり外したりできる() {
        var s = MockSession.start(qs, 0L).toggleFlag()
        assertEquals(setOf(0), s.flags)
        s = s.next().toggleFlag()
        assertEquals(setOf(0, 1), s.flags)
        s = s.toggleFlag()
        assertEquals(setOf(0), s.flags)
    }
}

class MockRecordCodecTest {
    private val record = MockRecord(
        finishedAt = 5000L, correct = 44, total = 60, unanswered = 3, passed = true,
        categories = listOf(
            CategoryScore(Category.CONCEPT, 11, 15), CategoryScore(Category.MODELING, 11, 15),
            CategoryScore(Category.DATA, 11, 15), CategoryScore(Category.UTILIZATION, 11, 15),
        ),
    )

    @Test
    fun 分野別の得点を書き出して読み戻せる() {
        assertEquals(record.categories, MockRecordCodec.categoriesFromJson(MockRecordCodec.categoriesToJson(record.categories)))
    }

    @Test
    fun 壊れた分野別の得点はnullになる() {
        assertEquals(null, MockRecordCodec.categoriesFromJson("xxx"))
        assertEquals(null, MockRecordCodec.categoriesFromJson("[{\"category\":\"none\",\"correct\":1,\"total\":2}]"))
        assertEquals(null, MockRecordCodec.categoriesFromJson("[{\"category\":\"data\",\"correct\":5,\"total\":2}]"))
    }

    @Test
    fun 模擬試験の記録を書き出して読み戻せる() {
        assertEquals(record, MockRecordCodec.fromJson(MockRecordCodec.toJson(record)))
    }
}
