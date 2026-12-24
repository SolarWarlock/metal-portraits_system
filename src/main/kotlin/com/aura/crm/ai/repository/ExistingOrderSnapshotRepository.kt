package com.aura.crm.ai.repository

import com.aura.crm.ai.dto.ExistingOrderSnapshot
import com.aura.crm.orders.model.OrderStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class ExistingOrderSnapshotRepository(
    private val jdbcTemplate: JdbcTemplate,
) {

    fun findByOrderId(orderId: Int): ExistingOrderSnapshot? {
        val rows = jdbcTemplate.query(QUERY, { rs, _ ->
            ExistingOrderSnapshot(
                id = rs.getInt("id"),
                status = OrderStatus.fromValue(rs.getString("status")),
                updatedAt = rs.getTimestamp("updated_at").toInstant(),
                deadlineText = rs.getString("deadline_text"),
                budget = rs.getBigDecimal("budget"),
                itemsCount = rs.getInt("items_count"),
            )
        }, orderId)
        return rows.firstOrNull()
    }

    companion object {
        private const val QUERY = """
            SELECT
                o.id,
                o.status,
                o.updated_at,
                o.deadline_text,
                o.budget,
                COUNT(oi.id)::INT AS items_count
            FROM orders o
            LEFT JOIN order_items oi ON oi.order_id = o.id
            WHERE o.id = ?
            GROUP BY o.id
        """
    }
}
