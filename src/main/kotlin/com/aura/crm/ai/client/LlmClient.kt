package com.aura.crm.ai.client

import com.aura.crm.ai.config.LlmProperties
import com.aura.crm.common.BadGatewayException
import com.aura.crm.common.ServiceUnavailableException
import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import java.util.Locale

interface LlmClient {
    fun complete(systemPrompt: String, userPrompt: String): String
}

@Component
class RestClientLlmClient(
    private val llmRestClient: RestClient,
    private val properties: LlmProperties,
    private val objectMapper: ObjectMapper,
) : LlmClient {

    private val logger = LoggerFactory.getLogger(RestClientLlmClient::class.java)

    override fun complete(systemPrompt: String, userPrompt: String): String {
        val (endpointUrl, apiKey) = validateConfiguration()
        val requestBody = buildRequestBody(systemPrompt, userPrompt)
        val rawBody = executeRequest(endpointUrl, apiKey, requestBody)
        return extractChoiceContent(rawBody, apiKey)
    }

    private fun validateConfiguration(): Pair<String, String> {
        val baseUrl = properties.baseUrl.trim()
        if (baseUrl.isEmpty()) {
            throw ServiceUnavailableException("LLM_BASE_URL is not configured")
        }
        val rawKey = properties.apiKey?.trim().orEmpty()
        if (rawKey.isEmpty() || rawKey.lowercase(Locale.ROOT) in PLACEHOLDER_API_KEYS) {
            throw ServiceUnavailableException("LLM_API_KEY is not configured")
        }
        return "${baseUrl.trimEnd('/')}/chat/completions" to rawKey
    }

    private fun buildRequestBody(systemPrompt: String, userPrompt: String): Map<String, Any> =
        mapOf(
            "model" to properties.model,
            "temperature" to TEMPERATURE,
            "response_format" to mapOf("type" to "json_object"),
            "messages" to listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf("role" to "user", "content" to userPrompt),
            ),
        )

    private fun executeRequest(
        endpointUrl: String,
        apiKey: String,
        requestBody: Map<String, Any>,
    ): String =
        try {
            llmRestClient.post()
                .uri(endpointUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $apiKey")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String::class.java)
                ?: throw BadGatewayException("LLM provider returned empty HTTP body")
        } catch (ex: RestClientResponseException) {
            val detail = sanitizeSecret(
                "LLM provider returned HTTP ${ex.statusCode.value()}: ${ex.responseBodyAsString}",
                apiKey,
            )
            logger.warn("{}", detail)
            throw BadGatewayException(detail)
        } catch (ex: ResourceAccessException) {
            val detail = sanitizeSecret(
                "LLM provider network or timeout error: ${ex.message ?: "connection failed"}",
                apiKey,
            )
            logger.warn("{}", detail)
            throw BadGatewayException(detail)
        } catch (ex: RestClientException) {
            val detail = sanitizeSecret(
                "LLM provider communication error: ${ex.message ?: "request failed"}",
                apiKey,
            )
            logger.warn("{}", detail)
            throw BadGatewayException(detail)
        }

    private fun extractChoiceContent(rawBody: String, apiKey: String): String {
        val root = try {
            objectMapper.readTree(rawBody)
        } catch (ex: JsonProcessingException) {
            throw BadGatewayException("LLM provider returned non-JSON HTTP response", ex)
        }
        val contentNode = root
            ?.takeIf { it.isObject }
            ?.get("choices")
            ?.takeIf { it.isArray && !it.isEmpty }
            ?.get(0)
            ?.get("message")
            ?.get("content")
            ?.takeIf { it.isTextual }
            ?: throw BadGatewayException(
                sanitizeSecret("LLM provider response missing choices[0].message.content", apiKey),
            )
        return contentNode.asText()
    }

    companion object {
        private const val TEMPERATURE = 0.1
        private const val REDACTED = "[REDACTED]"

        private val PLACEHOLDER_API_KEYS = setOf(
            "your_groq_key_here",
            "your_api_key",
            "your_key_here",
        )

        fun sanitizeSecret(text: String, secret: String?): String {
            val trimmed = secret?.trim()
            if (trimmed.isNullOrEmpty()) {
                return text
            }
            return text.replace(trimmed, REDACTED)
        }
    }
}
