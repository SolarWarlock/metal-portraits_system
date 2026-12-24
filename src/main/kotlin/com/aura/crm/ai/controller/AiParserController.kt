package com.aura.crm.ai.controller

import com.aura.crm.ai.dto.AiParseRequest
import com.aura.crm.ai.dto.AiParseResponse
import com.aura.crm.ai.service.AiParserService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/ai")
class AiParserController(
    private val aiParserService: AiParserService,
) {

    @PostMapping("/parse")
    fun parseMessage(
        @Valid @RequestBody request: AiParseRequest,
    ): AiParseResponse = aiParserService.parseMessage(request)
}
