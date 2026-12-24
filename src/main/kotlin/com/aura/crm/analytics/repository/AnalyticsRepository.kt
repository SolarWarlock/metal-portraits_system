package com.aura.crm.analytics.repository

import com.aura.crm.analytics.dto.AvgPaymentToShippingResponse
import com.aura.crm.analytics.dto.ChannelMetricItemResponse
import com.aura.crm.analytics.dto.MonthlyRevenueItemResponse
import com.aura.crm.analytics.dto.StatusFunnelItemResponse
import com.aura.crm.analytics.dto.StuckOrderItemResponse
import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal

@Repository
class AnalyticsRepository(
    private val jdbcTemplate: JdbcTemplate,
    private val sqlLoader: AnalyticsSqlLoader,
) {

    fun fetchMonthlyRevenue(): List<MonthlyRevenueItemResponse> =
        jdbcTemplate.query(sqlLoader.getQuery(AnalyticsSqlLoader.MONTHLY_REVENUE)) { rs, _ ->
            MonthlyRevenueItemResponse(
                month = rs.getString("month"),
                ordersCount = rs.getInt("orders_count"),
                revenue = rs.getBigDecimal("revenue") ?: BigDecimal.ZERO,
            )
        }

    fun fetchStatusFunnel(): List<StatusFunnelItemResponse> =
        jdbcTemplate.query(sqlLoader.getQuery(AnalyticsSqlLoader.STATUS_FUNNEL)) { rs, _ ->
            StatusFunnelItemResponse(
                status = OrderStatus.fromValue(rs.getString("status")),
                stepOrder = rs.getInt("step_order"),
                ordersCount = rs.getInt("orders_count"),
            )
        }

    fun fetchChannelMetrics(): List<ChannelMetricItemResponse> =
        jdbcTemplate.query(sqlLoader.getQuery(AnalyticsSqlLoader.CHANNEL_METRICS)) { rs, _ ->
            ChannelMetricItemResponse(
                channel = OrderChannel.fromValue(rs.getString("channel")),
                totalOrders = rs.getInt("total_orders"),
                paidOrders = rs.getInt("paid_orders"),
                conversionRatePct = rs.getBigDecimal("conversion_rate_pct") ?: BigDecimal.ZERO,
                avgCheck = rs.getBigDecimal("avg_check") ?: BigDecimal.ZERO,
            )
        }

    fun fetchAvgPaymentToShipping(): AvgPaymentToShippingResponse {
        val rows = jdbcTemplate.query(sqlLoader.getQuery(AnalyticsSqlLoader.AVG_PAYMENT_TO_SHIPPING)) { rs, _ ->
            AvgPaymentToShippingResponse(
                avgDays = rs.getBigDecimal("avg_days"),
                sampleSize = rs.getInt("sample_size"),
            )
        }
        return rows.firstOrNull() ?: AvgPaymentToShippingResponse(avgDays = null, sampleSize = 0)
    }

    fun fetchStuckOrders(): List<StuckOrderItemResponse> =
        jdbcTemplate.query(sqlLoader.getQuery(AnalyticsSqlLoader.STUCK_ORDERS)) { rs, _ ->
            StuckOrderItemResponse(
                orderId = rs.getInt("order_id"),
                clientName = rs.getString("client_name"),
                channel = OrderChannel.fromValue(rs.getString("channel")),
                status = OrderStatus.fromValue(rs.getString("status")),
                statusSince = rs.getTimestamp("status_since").toInstant(),
                daysInStatus = rs.getBigDecimal("days_in_status") ?: BigDecimal.ZERO,
                totalAmount = rs.getBigDecimal("total_amount") ?: BigDecimal.ZERO,
            )
        }
}
