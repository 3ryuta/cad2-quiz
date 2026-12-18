package io.github.u3ryuta.cad2quiz.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

object QuestionCodec {
    fun statementsToJson(list: List<Statement>): String {
        val array = buildJsonArray {
            list.forEach { s ->
                add(buildJsonObject {
                    put("text", s.text)
                    put("correct", s.correct)
                })
            }
        }
        return Json.encodeToString(JsonArray.serializer(), array)
    }

    fun statementsFromJson(text: String): List<Statement>? {
        return try {
            val array = Json.parseToJsonElement(text) as? JsonArray ?: return null
            array.map { element ->
                val o = element as? JsonObject ?: return null
                val t = o["text"].asString() ?: return null
                val c = (o["correct"] as? JsonPrimitive)?.booleanOrNull ?: return null
                Statement(t, c)
            }
        } catch (e: Exception) {
            null
        }
    }
}

object MockRecordCodec {
    fun categoriesToJsonArray(list: List<CategoryScore>): JsonArray = buildJsonArray {
        list.forEach { s ->
            add(buildJsonObject {
                put("category", s.category.id)
                put("correct", s.correct)
                put("total", s.total)
            })
        }
    }

    fun categoriesToJson(list: List<CategoryScore>): String =
        Json.encodeToString(JsonArray.serializer(), categoriesToJsonArray(list))

    fun categoriesFromElement(element: JsonElement?): List<CategoryScore>? {
        val array = element as? JsonArray ?: return null
        return array.map { e ->
            val o = e as? JsonObject ?: return null
            val category = o["category"].asString()?.let { Category.fromId(it) } ?: return null
            val correct = o["correct"].asInt() ?: return null
            val total = o["total"].asInt() ?: return null
            if (total < 0 || correct !in 0..total) return null
            CategoryScore(category, correct, total)
        }
    }

    fun categoriesFromJson(text: String): List<CategoryScore>? =
        try {
            categoriesFromElement(Json.parseToJsonElement(text))
        } catch (e: Exception) {
            null
        }

    fun toJson(r: MockRecord): JsonObject = buildJsonObject {
        put("finishedAt", r.finishedAt)
        put("correct", r.correct)
        put("total", r.total)
        put("unanswered", r.unanswered)
        put("passed", r.passed)
        put("categories", categoriesToJsonArray(r.categories))
    }

    fun fromJson(element: JsonElement): MockRecord? {
        val o = element as? JsonObject ?: return null
        val finishedAt = (o["finishedAt"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: return null
        val correct = o["correct"].asInt() ?: return null
        val total = o["total"].asInt() ?: return null
        val unanswered = o["unanswered"].asInt() ?: return null
        val passed = (o["passed"] as? JsonPrimitive)?.booleanOrNull ?: return null
        val categories = categoriesFromElement(o["categories"]) ?: return null
        if (total < 1 || correct !in 0..total || unanswered !in 0..total) return null
        return MockRecord(finishedAt, correct, total, unanswered, passed, categories)
    }
}

object DbMigrations {
    val V1_TO_V2: List<String> = listOf(
        "ALTER TABLE questions ADD COLUMN type TEXT NOT NULL DEFAULT 'choice4'",
        "ALTER TABLE questions ADD COLUMN statementsJson TEXT NOT NULL DEFAULT '[]'",
        "ALTER TABLE questions ADD COLUMN passage TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE questions ADD COLUMN blank TEXT NOT NULL DEFAULT ''",
        "CREATE TABLE IF NOT EXISTS mock_results (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "finishedAt INTEGER NOT NULL, " +
            "correct INTEGER NOT NULL, " +
            "total INTEGER NOT NULL, " +
            "unanswered INTEGER NOT NULL, " +
            "passed INTEGER NOT NULL, " +
            "categoriesJson TEXT NOT NULL)",
    )
}
