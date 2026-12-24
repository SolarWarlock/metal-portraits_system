package com.aura.crm.ai.service

import com.aura.crm.ai.client.LlmClient
import com.aura.crm.ai.dto.AiParseRequest
import com.aura.crm.ai.dto.AiParseResponse
import com.aura.crm.ai.repository.ExistingOrderSnapshotRepository
import org.springframework.stereotype.Service

@Service
class AiParserService(
    private val promptBuilder: AiPromptBuilder,
    private val llmClient: LlmClient,
    private val outputParser: AiOutputParser,
    private val injectionDetector: PromptInjectionDetector,
    private val snapshotRepository: ExistingOrderSnapshotRepository,
) {

    fun parseMessage(request: AiParseRequest): AiParseResponse {
        val message = requireNotNull(request.message) { "Message is required" }
        val systemPrompt = promptBuilder.buildSystemPrompt()
        val userPrompt = promptBuilder.buildUserPrompt(request.channel, message)

        val rawContent = llmClient.complete(systemPrompt, userPrompt)
        val parsed = outputParser.parseAndNormalize(rawContent)
        val mergedWarnings = injectionDetector.mergeWarnings(message, parsed.warnings)

        val existingOrderId = parsed.existingOrderId
        val snapshot = if (existingOrderId != null && existingOrderId > 0) {
            snapshotRepository.findByOrderId(existingOrderId)
        } else {
            null
        }

        return parsed.copy(
            warnings = mergedWarnings,
            existingOrderSnapshot = snapshot,
        )
    }
}
