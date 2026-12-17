package io.github.u3ryuta.cad2quiz.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.u3ryuta.cad2quiz.core.DbMigrations
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey val id: String,
    val category: String,
    val text: String,
    val choicesJson: String,
    val answerIndex: Int,
    val explanation: String,
    val source: String,
    val reviewed: Boolean,
    val type: String,
    val statementsJson: String,
    val passage: String,
    val blank: String,
)

@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val questionId: String,
    val lastCorrect: Boolean,
    val attempts: Int,
    val correctCount: Int,
    val lastAnsweredAt: Long,
)

@Entity(tableName = "mock_results")
data class MockResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val finishedAt: Long,
    val correct: Int,
    val total: Int,
    val unanswered: Int,
    val passed: Boolean,
    val categoriesJson: String,
)

@Dao
interface QuizDao {
    @Query("SELECT * FROM questions ORDER BY id")
    fun observeQuestions(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions ORDER BY id")
    suspend fun loadQuestions(): List<QuestionEntity>

    @Query("SELECT * FROM progress")
    fun observeProgress(): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM progress")
    suspend fun loadProgress(): List<ProgressEntity>

    @Query("SELECT * FROM progress WHERE questionId = :id")
    suspend fun progressFor(id: String): ProgressEntity?

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun questionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestions(list: List<QuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: ProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressAll(list: List<ProgressEntity>)

    @Query("DELETE FROM progress")
    suspend fun clearProgress()

    @Query("SELECT * FROM mock_results ORDER BY finishedAt DESC")
    fun observeMockResults(): Flow<List<MockResultEntity>>

    @Query("SELECT * FROM mock_results ORDER BY finishedAt ASC")
    suspend fun loadMockResults(): List<MockResultEntity>

    @Insert
    suspend fun insertMockResult(result: MockResultEntity)

    @Insert
    suspend fun insertMockResults(list: List<MockResultEntity>)

    @Query("DELETE FROM mock_results")
    suspend fun clearMockResults()
}

@Database(
    entities = [QuestionEntity::class, ProgressEntity::class, MockResultEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): QuizDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        DbMigrations.V1_TO_V2.forEach { db.execSQL(it) }
    }
}
