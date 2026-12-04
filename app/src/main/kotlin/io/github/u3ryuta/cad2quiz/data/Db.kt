package io.github.u3ryuta.cad2quiz.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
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
)

@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey val questionId: String,
    val lastCorrect: Boolean,
    val attempts: Int,
    val correctCount: Int,
    val lastAnsweredAt: Long,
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
}

@Database(entities = [QuestionEntity::class, ProgressEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): QuizDao
}
