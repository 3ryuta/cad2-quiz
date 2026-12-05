package io.github.u3ryuta.cad2quiz.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

sealed interface ParseResult {
    data class Success(val questions: List<Question>) : ParseResult
    data class Failure(val errors: List<String>) : ParseResult
}

object QuestionFileParser {
    const val APP = "cad2-quiz-questions"
    const val SCHEMA_VERSION = 1
    const val CHOICE_COUNT = 4

    fun parse(text: String): ParseResult {
        val root = try {
            Json.parseToJsonElement(text)
        } catch (e: Exception) {
            return ParseResult.Failure(listOf("JSONとして読み込めません"))
        }
        val obj = root as? JsonObject
            ?: return ParseResult.Failure(listOf("JSONの最上位がオブジェクトではありません"))

        val errors = mutableListOf<String>()
        if (obj["app"].asString() != APP) {
            errors += "app は \"$APP\" である必要があります"
        }
        val version = obj["schemaVersion"].asInt()
        when {
            version == null -> errors += "schemaVersion がありません"
            version < 1 -> errors += "schemaVersion が不正です"
            version > SCHEMA_VERSION -> errors += "新しい形式（schemaVersion $version）には対応していません"
        }
        val array = obj["questions"] as? JsonArray
        if (array == null) errors += "questions の配列がありません"
        if (errors.isNotEmpty() || array == null) return ParseResult.Failure(errors)

        val questions = mutableListOf<Question>()
        val seen = mutableSetOf<String>()
        array.forEachIndexed { index, element ->
            val label = "問題${index + 1}"
            val q = element as? JsonObject
            if (q == null) {
                errors += "$label: オブジェクトではありません"
                return@forEachIndexed
            }
            val id = q["id"].asString()?.takeIf { it.isNotBlank() }
            if (id == null) {
                errors += "$label: id がありません"
            } else if (!seen.add(id)) {
                errors += "$label: id「$id」が重複しています"
            }
            val name = if (id != null) "$label（$id）" else label
            val category = q["category"].asString()?.let { Category.fromId(it) }
            if (category == null) errors += "$name: category が不正です"
            val text = q["text"].asString()?.takeIf { it.isNotBlank() }
            if (text == null) errors += "$name: text がありません"

            val choices = (q["choices"] as? JsonArray)?.map { it.asString() }
            val choicesOk = choices != null &&
                choices.size == CHOICE_COUNT &&
                choices.all { !it.isNullOrBlank() }
            if (!choicesOk) errors += "$name: choices は空でない文字列を${CHOICE_COUNT}個にしてください"

            val answerIndex = q["answerIndex"].asInt()
            val answerOk = answerIndex != null && answerIndex in 0 until CHOICE_COUNT
            if (!answerOk) errors += "$name: answerIndex は0〜${CHOICE_COUNT - 1}の整数にしてください"

            if (id != null && category != null && text != null && choicesOk && answerOk) {
                questions += Question(
                    id = id,
                    category = category,
                    text = text,
                    choices = choices!!.map { it!! },
                    answerIndex = answerIndex!!,
                    explanation = q["explanation"].asString() ?: "",
                    source = q["source"].asString() ?: "",
                    reviewed = (q["reviewed"] as? JsonPrimitive)?.booleanOrNull ?: false,
                )
            }
        }
        return if (errors.isEmpty()) ParseResult.Success(questions) else ParseResult.Failure(errors)
    }
}

object QuestionMerge {
    fun conflictingIds(existingIds: Collection<String>, incoming: List<Question>): List<String> {
        val existing = existingIds.toSet()
        return incoming.map { it.id }.filter { it in existing }
    }

    fun newQuestions(existingIds: Collection<String>, incoming: List<Question>): List<Question> {
        val existing = existingIds.toSet()
        return incoming.filter { it.id !in existing }
    }
}

internal fun JsonElement?.asString(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.content

internal fun JsonElement?.asInt(): Int? =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
