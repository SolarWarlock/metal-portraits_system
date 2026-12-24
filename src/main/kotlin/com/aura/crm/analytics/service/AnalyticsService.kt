package com.aura.crm.analytics.service

import com.aura.crm.analytics.dto.AnalyticsSummaryResponse
import com.aura.crm.analytics.repository.AnalyticsRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AnalyticsService(
    private val analyticsRepository: AnalyticsRepository,
) {

    @Transactional(readOnly = true)
    fun getSummary(): AnalyticsSummaryResponse =
        AnalyticsSummaryResponse(
            monthlyRevenue = analyticsRepository.fetchMonthlyRevenue(),
            statusFunnel = analyticsRepository.fetchStatusFunnel(),
            channelMetrics = analyticsRepository.fetchChannelMetrics(),
            avgPaymentToShipping = analyticsRepository.fetchAvgPaymentToShipping(),
            stuckOrders = analyticsRepository.fetchStuckOrders(),
        )
}
