package com.aura.crm.ai.service

import com.aura.crm.ai.dto.AiIntent
import com.aura.crm.ai.dto.AiParseResponse
import com.aura.crm.ai.dto.AiParsedClient
import com.aura.crm.ai.dto.AiParsedItem
import com.aura.crm.common.BadGatewayException
import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.util.Locale

@Component
class AiOutputParser(
    private val objectMapper: ObjectMapper,
) {

    fun parseAndNormalize(rawContent: String): AiParseResponse {
        val root = extractJsonObject(rawContent)
        coerceNullContainers(root)
        return buildValidatedResponse(root)
    }

    private fun extractJsonObject(rawContent: String): ObjectNode {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            throw BadGatewayException("LLM returned empty content")
        }

        val candidate = stripMarkdownFence(trimmed)
        val parsed = tryParseJson(candidate)
            ?: extractBraceSlice(candidate)?.let(::tryParseJson)

        return (parsed as? ObjectNode)
            ?: throw BadGatewayException("LLM response must be a valid JSON object")
    }

    private fun stripMarkdownFence(text: String): String {
        val match = MARKDOWN_FENCE_REGEX.find(text)
        return match?.groupValues?.get(1)?.trim() ?: text
    }

    private fun tryParseJson(text: String): JsonNode? =
        try {
            objectMapper.readTree(text)
        } catch (_: JsonProcessingException) {
            null
        }

    private fun extractBraceSlice(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) text.substring(start, end + 1) else null
    }

    private fun coerceNullContainers(root: ObjectNode) {
        if (root.get("client")?.isNull == true) {
            root.set<ObjectNode>("client", objectMapper.createObjectNode())
        }
        for (listField in LIST_FIELDS) {
            if (root.get(listField)?.isNull == true) {
                root.set<ArrayNode>(listField, objectMapper.createArrayNode())
            }
        }
        val itemsNode = root.get("items")
        if (itemsNode is ArrayNode) {
            for (element in itemsNode) {
                if (element is ObjectNode) {
                    coerceItemBooleans(element)
                }
            }
        }
    }

    private fun coerceItemBooleans(item: ObjectNode) {
        for (flag in ITEM_BOOLEAN_FIELDS) {
            if (item.get(flag)?.isNull == true) {
                item.put(flag, false)
            }
        }
    }

    private fun buildValidatedResponse(root: ObjectNode): AiParseResponse {
        val intentRaw = LlmJsonFieldReader.readRequiredString(root, "intent")
        val intent = try {
            AiIntent.fromValue(intentRaw)
        } catch (ex: IllegalArgumentException) {
            throw BadGatewayException("LLM returned invalid intent: ${ex.message}", ex)
        }

        val clientNode = LlmJsonFieldReader.readOptionalObject(root, "client")
        val client = AiParsedClient(
            name = clientNode?.let { LlmJsonFieldReader.readOptionalString(it, "name") },
            phone = clientNode?.let { LlmJsonFieldReader.readOptionalString(it, "phone") },
            contactHandle = cleanContactHandle(
                clientNode?.let { LlmJsonFieldReader.readOptionalString(it, "contact_handle") },
            ),
        )

        val items = parseItems(root)

        return AiParseResponse(
            intent = intent,
            existingOrderId = LlmJsonFieldReader.readOptionalInt(root, "existing_order_id", requireNonNegative = false),
            summary = LlmJsonFieldReader.readOptionalString(root, "summary"),
            client = client,
            items = items,
            deadlineText = LlmJsonFieldReader.readOptionalString(root, "deadline_text"),
            budget = LlmJsonFieldReader.readOptionalNonNegativeDecimal(root, "budget"),
            missingInfo = LlmJsonFieldReader.readStringList(root, "missing_info"),
            questionsForClient = LlmJsonFieldReader.readStringList(root, "questions_for_client"),
            warnings = LlmJsonFieldReader.readStringList(root, "warnings"),
            existingOrderSnapshot = null,
        )
    }

    private fun parseItems(root: ObjectNode): List<AiParsedItem> {
        val itemsNode = root.get("items") ?: return emptyList()
        if (!itemsNode.isArray) {
            throw BadGatewayException("LLM field 'items' must be an array")
        }
        return itemsNode.map { element ->
            if (element !is ObjectNode) {
                throw BadGatewayException("LLM field 'items[]' entries must be JSON objects")
            }
            AiParsedItem(
                size = normalizeSize(LlmJsonFieldReader.readOptionalString(element, "size")),
                peopleCount = LlmJsonFieldReader.readOptionalInt(element, "people_count", requireNonNegative = true),
                hasPets = LlmJsonFieldReader.readBoolean(element, "has_pets"),
                hasFrame = LlmJsonFieldReader.readBoolean(element, "has_frame"),
                isGift = LlmJsonFieldReader.readBoolean(element, "is_gift"),
                description = LlmJsonFieldReader.readOptionalString(element, "description"),
                price = LlmJsonFieldReader.readOptionalNonNegativeDecimal(element, "price"),
            )
        }
    }

    companion object {
        private val MARKDOWN_FENCE_REGEX = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        private val LIST_FIELDS = listOf("items", "missing_info", "questions_for_client", "warnings")
        private val ITEM_BOOLEAN_FIELDS = listOf("has_pets", "has_frame", "is_gift")

        private val SIZE_REGEX = Regex(
            """^\s*(\d+(?:[.,]\d+)?)\s*(?:[xхХ×*]|на)\s*(\d+(?:[.,]\d+)?)\s*(?:см)?\s*$""",
            RegexOption.IGNORE_CASE,
        )

        private val CHANNEL_NOISE_HANDLES = setOf(
            "telegram",
            "whatsapp",
            "vk",
            "сайт",
            "site",
            "tg",
            "телеграм",
            "вк",
            "ватсап",
            "вотсап",
        )

        fun normalizeSize(rawSize: String?): String? {
            val trimmed = rawSize?.trim()
            if (trimmed.isNullOrEmpty()) {
                return null
            }
            val match = SIZE_REGEX.matchEntire(trimmed)
            return if (match != null) {
                "${match.groupValues[1]}x${match.groupValues[2]}"
            } else {
                trimmed
            }
        }

        fun cleanContactHandle(rawHandle: String?): String? {
            val trimmed = rawHandle?.trim()
            if (trimmed.isNullOrEmpty()) {
                return null
            }
            val normalized = trimmed.trimStart('@').lowercase(Locale.ROOT)
            return if (normalized in CHANNEL_NOISE_HANDLES) null else trimmed
        }
    }
}

private object LlmJsonFieldReader {

    fun readRequiredString(node: ObjectNode, field: String): String {
        val value = node.get(field)
        if (value == null || value.isNull || !value.isTextual) {
            throw BadGatewayException("LLM field '$field' must be a non-null string")
        }
        return value.asText()
    }

    fun readOptionalString(node: ObjectNode, field: String): String? {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return null
        }
        if (!value.isTextual) {
            throw BadGatewayException("LLM field '$field' must be a string or null")
        }
        return value.asText()
    }

    fun readOptionalObject(node: ObjectNode, field: String): ObjectNode? {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return null
        }
        if (value !is ObjectNode) {
            throw BadGatewayException("LLM field '$field' must be an object")
        }
        return value
    }

    fun readOptionalInt(node: ObjectNode, field: String, requireNonNegative: Boolean): Int? {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return null
        }
        if (!value.isIntegralNumber) {
            throw BadGatewayException("LLM field '$field' must be an integer")
        }
        val parsed = value.asInt()
        if (requireNonNegative && parsed < 0) {
            throw BadGatewayException("LLM field '$field' must be >= 0")
        }
        return parsed
    }

    fun readOptionalNonNegativeDecimal(node: ObjectNode, field: String): BigDecimal? {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return null
        }
        if (!value.isNumber) {
            throw BadGatewayException("LLM field '$field' must be a number")
        }
        val decimal = value.decimalValue()
        if (decimal < BigDecimal.ZERO) {
            throw BadGatewayException("LLM field '$field' must be >= 0")
        }
        return decimal
    }

    fun readBoolean(node: ObjectNode, field: String): Boolean {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return false
        }
        if (!value.isBoolean) {
            throw BadGatewayException("LLM field '$field' must be a boolean")
        }
        return value.asBoolean()
    }

    fun readStringList(node: ObjectNode, field: String): List<String> {
        val value = node.get(field)
        if (value == null || value.isNull) {
            return emptyList()
        }
        if (!value.isArray) {
            throw BadGatewayException("LLM field '$field' must be an array")
        }
        return value.map { element ->
            if (!element.isTextual) {
                throw BadGatewayException("LLM field '$field[]' entries must be strings")
            }
            element.asText()
        }
    }
}
