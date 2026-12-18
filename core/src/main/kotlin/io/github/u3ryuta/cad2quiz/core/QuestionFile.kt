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
    const val SCHEMA_VERSION = 2
    const val STATEMENT_COUNT = 4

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
            val before = errors.size
            val id = q["id"].asString()?.takeIf { it.isNotBlank() }
            if (id == null) {
                errors += "$label: id がありません"
            } else if (!seen.add(id)) {
                errors += "$label: id「$id」が重複しています"
            }
            val name = if (id != null) "$label（$id）" else label
            val category = q["category"].asString()?.let { Category.fromId(it) }
            if (category == null) errors += "$name: category が不正です"

            val rawType = q["type"]
            val type = if (rawType == null) QuestionType.CHOICE4 else rawType.asString()?.let { QuestionType.fromId(it) }
            if (type == null) errors += "$name: type が不正です"

            val text = q["text"].asString()?.takeIf { it.isNotBlank() }
            if (text == null) errors += "$name: text がありません"

            val choices = (q["choices"] as? JsonArray)?.map { it.asString() }
            val expected = type?.choiceCount
            val choicesOk = choices != null &&
                choices.all { !it.isNullOrBlank() } &&
                (if (expected != null) choices.size == expected else choices.size >= 2)
            if (!choicesOk) {
                errors += if (expected != null) {
                    "$name: choices は空でない文字列を${expected}個にしてください"
                } else {
                    "$name: choices が不正です"
                }
            }

            val limit = expected ?: 9
            val answerIndex = q["answerIndex"].asInt()
            if (answerIndex == null || answerIndex !in 0 until limit) {
                errors += "$name: answerIndex は0〜${limit - 1}の整数にしてください"
            }

            var statements: List<Statement> = emptyList()
            if (type == QuestionType.COUNT4) {
                val parsed = (q["statements"] as? JsonArray)?.map { el ->
                    val o = el as? JsonObject
                    val t = o?.get("text").asString()?.takeIf { it.isNotBlank() }
                    val c = (o?.get("correct") as? JsonPrimitive)?.booleanOrNull
                    if (t != null && c != null) Statement(t, c) else null
                }
                if (parsed == null || parsed.size != STATEMENT_COUNT || parsed.any { it == null }) {
                    errors += "$name: statements は text と correct を持つ文を${STATEMENT_COUNT}つにしてください"
                } else {
                    statements = parsed.filterNotNull()
                    val correctCount = statements.count { it.correct }
                    if (correctCount < 1) {
                        errors += "$name: 正しい文が1つもありません"
                    } else if (answerIndex != null && answerIndex != correctCount - 1) {
                        errors += "$name: answerIndex は、正しい文の数−1（${correctCount - 1}）と一致する必要があります"
                    }
                }
            }

            var passage = ""
            var blank = ""
            if (type == QuestionType.FILL) {
                val p = q["passage"].asString()?.takeIf { it.isNotBlank() }
                val b = q["blank"].asString()?.takeIf { it.isNotBlank() }
                if (p == null || b == null) {
                    errors += "$name: passage と blank が必要です"
                } else if (!p.contains("（ $b ）")) {
                    errors += "$name: passage に「（ $b ）」が含まれていません"
                } else {
                    passage = p
                    blank = b
                }
                if (choicesOk && choices!!.toSet().size != choices.size) {
                    errors += "$name: 語群に同じ語句が重複しています"
                }
            }

            if (errors.size == before) {
                questions += Question(
                    id = id!!,
                    category = category!!,
                    text = text!!,
                    choices = choices!!.map { it!! },
                    answerIndex = answerIndex!!,
                    explanation = q["explanation"].asString() ?: "",
                    source = q["source"].asString() ?: "",
                    reviewed = (q["reviewed"] as? JsonPrimitive)?.booleanOrNull ?: false,
                    type = type!!,
                    statements = statements,
                    passage = passage,
                    blank = blank,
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
