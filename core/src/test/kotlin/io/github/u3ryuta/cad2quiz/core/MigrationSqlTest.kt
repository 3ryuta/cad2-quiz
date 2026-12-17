package io.github.u3ryuta.cad2quiz.core

import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MigrationSqlTest {
    private val v1Questions = "CREATE TABLE questions (id TEXT NOT NULL, category TEXT NOT NULL, text TEXT NOT NULL, " +
        "choicesJson TEXT NOT NULL, answerIndex INTEGER NOT NULL, explanation TEXT NOT NULL, source TEXT NOT NULL, " +
        "reviewed INTEGER NOT NULL, PRIMARY KEY(id))"
    private val v1Progress = "CREATE TABLE progress (questionId TEXT NOT NULL, lastCorrect INTEGER NOT NULL, " +
        "attempts INTEGER NOT NULL, correctCount INTEGER NOT NULL, lastAnsweredAt INTEGER NOT NULL, PRIMARY KEY(questionId))"

    @Test
    fun 版1の保存データに新しい列と表が足され既存の行が残る() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { c ->
            c.createStatement().use { st ->
                st.execute(v1Questions)
                st.execute(v1Progress)
                st.execute("INSERT INTO questions VALUES ('concept-0001','concept','問題','[\"a\",\"b\",\"c\",\"d\"]',1,'解説','自作',0)")
                st.execute("INSERT INTO progress VALUES ('concept-0001',0,2,1,1000)")
                DbMigrations.V1_TO_V2.forEach { st.execute(it) }
            }
            c.createStatement().use { st ->
                st.executeQuery("SELECT text, type, statementsJson, passage, blank, answerIndex FROM questions").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("問題", rs.getString("text"))
                    assertEquals("choice4", rs.getString("type"))
                    assertEquals("[]", rs.getString("statementsJson"))
                    assertEquals("", rs.getString("passage"))
                    assertEquals("", rs.getString("blank"))
                    assertEquals(1, rs.getInt("answerIndex"))
                }
                st.executeQuery("SELECT attempts, correctCount, lastCorrect FROM progress").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt("attempts"))
                    assertEquals(1, rs.getInt("correctCount"))
                    assertEquals(0, rs.getInt("lastCorrect"))
                }
            }
        }
    }

    @Test
    fun 移行のあとに模擬試験の履歴の表へ書き込める() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { c ->
            c.createStatement().use { st ->
                st.execute(v1Questions)
                st.execute(v1Progress)
                DbMigrations.V1_TO_V2.forEach { st.execute(it) }
                st.execute("INSERT INTO mock_results (finishedAt, correct, total, unanswered, passed, categoriesJson) VALUES (1000, 45, 60, 0, 1, '[]')")
                st.execute("INSERT INTO mock_results (finishedAt, correct, total, unanswered, passed, categoriesJson) VALUES (2000, 30, 60, 2, 0, '[]')")
                st.executeQuery("SELECT COUNT(*) AS n, MAX(id) AS last FROM mock_results").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt("n"))
                    assertEquals(2, rs.getInt("last"))
                }
            }
        }
    }

    @Test
    fun 移行の文は2回目に実行しても列の追加で失敗する前提を満たす() {
        assertEquals(5, DbMigrations.V1_TO_V2.size)
        assertEquals(4, DbMigrations.V1_TO_V2.count { it.startsWith("ALTER TABLE questions ADD COLUMN") })
    }
}
