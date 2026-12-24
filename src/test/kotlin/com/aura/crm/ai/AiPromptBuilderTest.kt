package com.aura.crm.ai

import com.aura.crm.ai.service.AiPromptBuilder
import com.aura.crm.orders.model.OrderChannel
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class AiPromptBuilderTest {

    private val builder = AiPromptBuilder()

    @Test
    fun `system prompt includes compact schema without status or discount fields`() {
        val systemPrompt = builder.buildSystemPrompt()

        assertThat(systemPrompt).contains(AiPromptBuilder.COMPACT_OUTPUT_SCHEMA)
        assertThat(AiPromptBuilder.COMPACT_OUTPUT_SCHEMA).doesNotContain("\"status\"")
        assertThat(AiPromptBuilder.COMPACT_OUTPUT_SCHEMA).doesNotContain("\"discount\"")
        assertThat(AiPromptBuilder.COMPACT_OUTPUT_SCHEMA).doesNotContain("\n")
        assertThat(systemPrompt).contains("строго на русском языке")
    }

    @Test
    fun `user prompt includes channel and wraps raw client message in client_message delimiters`() {
        val userPrompt = builder.buildUserPrompt(OrderChannel.WHATSAPP, "Нужен портрет 30x40")

        assertThat(userPrompt).contains("WhatsApp")
        assertThat(userPrompt).contains("<client_message>\nНужен портрет 30x40\n</client_message>")
    }
}
