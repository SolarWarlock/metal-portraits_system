package com.aura.crm.ai.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.llm")
data class LlmProperties(
    val baseUrl: String = "https://api.groq.com/openai/v1",
    val apiKey: String? = null,
    val model: String = "openai/gpt-oss-120b",
    val timeoutSeconds: Long = 30L,
)
