package io.github.u3ryuta.cad2quiz

import android.app.Application
import androidx.room.Room
import io.github.u3ryuta.cad2quiz.data.AppDatabase
import io.github.u3ryuta.cad2quiz.data.MIGRATION_1_2
import io.github.u3ryuta.cad2quiz.data.QuizRepository

class QuizApp : Application() {
    val repository: QuizRepository by lazy {
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "cad2quiz.db")
            .addMigrations(MIGRATION_1_2)
            .build()
        QuizRepository(this, db)
    }
}
