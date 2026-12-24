package com.aura.crm.analytics.controller

import com.aura.crm.analytics.dto.AnalyticsSummaryResponse
import com.aura.crm.analytics.service.AnalyticsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/analytics")
class AnalyticsController(
    private val analyticsService: AnalyticsService,
) {

    @GetMapping("/summary")
    fun getSummary(): AnalyticsSummaryResponse = analyticsService.getSummary()
}
