package io.github.u3ryuta.cad2quiz.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

sealed interface BackupResult {
    data class Success(
        val progress: List<Progress>,
        val mockResults: List<MockRecord> = emptyList(),
    ) : BackupResult

    data class Failure(val message: String) : BackupResult
}

object BackupCodec {
    const val SCHEMA_VERSION = 2

    private val pretty = Json { prettyPrint = true }

    fun encode(
        appId: String,
        progress: List<Progress>,
        exportedAt: Long,
        mockResults: List<MockRecord> = emptyList(),
    ): String {
        val root = buildJsonObject {
            put("schemaVersion", SCHEMA_VERSION)
            put("app", appId)
            put("exportedAt", exportedAt)
            put("progress", buildJsonArray {
                progress.sortedBy { it.questionId }.forEach { p ->
                    add(buildJsonObject {
                        put("questionId", p.questionId)
                        put("lastCorrect", p.lastCorrect)
                        put("attempts", p.attempts)
                        put("correctCount", p.correctCount)
                        put("lastAnsweredAt", p.lastAnsweredAt)
                    })
                }
            })
            put("mockResults", buildJsonArray {
                mockResults.sortedBy { it.finishedAt }.forEach { add(MockRecordCodec.toJson(it)) }
            })
        }
        return pretty.encodeToString(JsonObject.serializer(), root)
    }

    fun decode(appId: String, text: String): BackupResult {
        val root = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            return BackupResult.Failure("JSONとして読み込めません")
        }
        val obj = root as? JsonObject ?: return BackupResult.Failure("JSONの最上位がオブジェクトではありません")
        if (obj["app"].asString() != appId) {
            return BackupResult.Failure("このアプリの学習データではありません")
        }
        val version = obj["schemaVersion"].asInt() ?: return BackupResult.Failure("schemaVersion がありません")
        if (version < 1) return BackupResult.Failure("schemaVersion が不正です")
        if (version > SCHEMA_VERSION) {
            return BackupResult.Failure("新しい形式（schemaVersion $version）には対応していません")
        }
        val array = obj["progress"] as? JsonArray ?: return BackupResult.Failure("progress の配列がありません")
        val result = mutableListOf<Progress>()
        val seen = mutableSetOf<String>()
        for ((index, element) in array.withIndex()) {
            val label = "履歴${index + 1}"
            val row = element as? JsonObject ?: return BackupResult.Failure("$label: オブジェクトではありません")
            val id = row["questionId"].asString()?.takeIf { it.isNotBlank() }
                ?: return BackupResult.Failure("$label: questionId がありません")
            if (!seen.add(id)) return BackupResult.Failure("$label: questionId「$id」が重複しています")
            val lastCorrect = (row["lastCorrect"] as? JsonPrimitive)?.booleanOrNull
                ?: return BackupResult.Failure("$label: lastCorrect が不正です")
            val attempts = row["attempts"].asInt()?.takeIf { it >= 1 }
                ?: return BackupResult.Failure("$label: attempts は1以上の整数にしてください")
            val correctCount = row["correctCount"].asInt()?.takeIf { it in 0..attempts }
                ?: return BackupResult.Failure("$label: correctCount は0〜attemptsの整数にしてください")
            val answeredAt = (row["lastAnsweredAt"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
                ?: return BackupResult.Failure("$label: lastAnsweredAt が不正です")
            result += Progress(id, lastCorrect, attempts, correctCount, answeredAt)
        }

        val mocks = mutableListOf<MockRecord>()
        val rawMocks = obj["mockResults"]
        if (rawMocks != null) {
            val mockArray = rawMocks as? JsonArray ?: return BackupResult.Failure("mockResults が配列ではありません")
            for ((index, element) in mockArray.withIndex()) {
                mocks += MockRecordCodec.fromJson(element)
                    ?: return BackupResult.Failure("模擬試験${index + 1}: 内容が不正です")
            }
        }
        return BackupResult.Success(result, mocks)
    }
}
