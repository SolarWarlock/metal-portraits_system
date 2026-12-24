package com.aura.crm.analytics.dto

import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import java.math.BigDecimal
import java.time.Instant

data class MonthlyRevenueItemResponse(
    val month: String,
    val ordersCount: Int,
    val revenue: BigDecimal,
)

data class StatusFunnelItemResponse(
    val status: OrderStatus,
    val stepOrder: Int,
    val ordersCount: Int,
)

data class ChannelMetricItemResponse(
    val channel: OrderChannel,
    val totalOrders: Int,
    val paidOrders: Int,
    val conversionRatePct: BigDecimal,
    val avgCheck: BigDecimal,
)

data class AvgPaymentToShippingResponse(
    val avgDays: BigDecimal?,
    val sampleSize: Int = 0,
)

data class StuckOrderItemResponse(
    val orderId: Int,
    val clientName: String?,
    val channel: OrderChannel,
    val status: OrderStatus,
    val statusSince: Instant,
    val daysInStatus: BigDecimal,
    val totalAmount: BigDecimal,
)

data class AnalyticsSummaryResponse(
    val monthlyRevenue: List<MonthlyRevenueItemResponse>,
    val statusFunnel: List<StatusFunnelItemResponse>,
    val channelMetrics: List<ChannelMetricItemResponse>,
    val avgPaymentToShipping: AvgPaymentToShippingResponse,
    val stuckOrders: List<StuckOrderItemResponse>,
)
