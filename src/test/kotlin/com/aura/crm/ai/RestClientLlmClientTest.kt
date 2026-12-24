package com.aura.crm.ai

import com.aura.crm.ai.client.RestClientLlmClient
import com.aura.crm.ai.config.LlmProperties
import com.aura.crm.common.BadGatewayException
import com.aura.crm.common.ServiceUnavailableException
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient

class RestClientLlmClientTest {

    private val objectMapper = ObjectMapper()

    @Test
    fun `throws 503 ServiceUnavailableException for missing, blank, or placeholder API keys and blank base URL`() {
        val restClient = RestClient.builder().build()
        val invalidConfigs = listOf(
            LlmProperties(baseUrl = "https://api.groq.com/openai/v1", apiKey = null),
            LlmProperties(baseUrl = "https://api.groq.com/openai/v1", apiKey = "   "),
            LlmProperties(baseUrl = "https://api.groq.com/openai/v1", apiKey = "your_groq_key_here"),
            LlmProperties(baseUrl = "https://api.groq.com/openai/v1", apiKey = "YOUR_API_KEY"),
            LlmProperties(baseUrl = "https://api.groq.com/openai/v1", apiKey = "your_key_here"),
            LlmProperties(baseUrl = "  ", apiKey = "gsk_valid_secret"),
        )

        invalidConfigs.forEach { props ->
            val client = RestClientLlmClient(restClient, props, objectMapper)
            assertThatThrownBy { client.complete("sys", "usr") }
                .isInstanceOf(ServiceUnavailableException::class.java)
        }
    }

    @Test
    fun `sends OpenAI-compatible chat completions request and extracts choice content`() {
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        val props = LlmProperties(
            baseUrl = "https://mock.llm.local/v1/",
            apiKey = "gsk_live_secret_12345",
            model = "openai/gpt-oss-120b",
        )
        val client = RestClientLlmClient(builder.build(), props, objectMapper)

        server.expect(requestTo("https://mock.llm.local/v1/chat/completions"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer gsk_live_secret_12345"))
            .andExpect(jsonPath("$.model").value("openai/gpt-oss-120b"))
            .andExpect(jsonPath("$.temperature").value(0.1))
            .andExpect(jsonPath("$.response_format.type").value("json_object"))
            .andExpect(jsonPath("$.messages[0].role").value("system"))
            .andExpect(jsonPath("$.messages[1].role").value("user"))
            .andRespond(
                withSuccess(
                    """{"choices":[{"message":{"content":"{\"intent\":\"other\"}"}}]}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        val content = client.complete("system prompt", "user prompt")

        assertThat(content).isEqualTo("""{"intent":"other"}""")
        server.verify()
    }

    @Test
    fun `scrubs API key with REDACTED on upstream HTTP errors and rejects malformed provider responses`() {
        val secret = "gsk_super_secret_token_999"
        val builder = RestClient.builder()
        val server = MockRestServiceServer.bindTo(builder).build()
        val props = LlmProperties(baseUrl = "https://mock.llm.local/v1", apiKey = secret)
        val client = RestClientLlmClient(builder.build(), props, objectMapper)

        server.expect(requestTo("https://mock.llm.local/v1/chat/completions"))
            .andRespond(
                withStatus(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("""{"error":"Invalid key $secret provided"}"""),
            )

        assertThatThrownBy { client.complete("sys", "usr") }
            .isInstanceOf(BadGatewayException::class.java)
            .hasMessageContaining("[REDACTED]")
            .hasMessageNotContaining(secret)

        server.reset()
        server.expect(requestTo("https://mock.llm.local/v1/chat/completions"))
            .andRespond(withSuccess("not-json-body", MediaType.TEXT_PLAIN))

        assertThatThrownBy { client.complete("sys", "usr") }
            .isInstanceOf(BadGatewayException::class.java)
        server.verify()
    }
}
