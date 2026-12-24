package com.aura.crm.orders.repository

import com.aura.crm.orders.dto.OrderListItemResponse
import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal

@Repository
class OrderListQueryRepository(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
) {

    fun listOrders(
        status: OrderStatus?,
        channel: OrderChannel?,
        search: String?,
    ): List<OrderListItemResponse> {
        val params = MapSqlParameterSource()
        val sql = StringBuilder(BASE_QUERY)

        if (status != null) {
            sql.append(" AND o.status = :status")
            params.addValue("status", status.value)
        }
        if (channel != null) {
            sql.append(" AND o.channel = :channel")
            params.addValue("channel", channel.value)
        }

        val trimmedSearch = search?.trim()
        if (!trimmedSearch.isNullOrEmpty()) {
            val textPattern = "%$trimmedSearch%"
            val idPattern = if (HASH_DIGITS_REGEX.matches(trimmedSearch)) {
                "%${trimmedSearch.substring(1)}%"
            } else {
                textPattern
            }
            sql.append(SEARCH_CLAUSE)
            params.addValue("textPattern", textPattern)
            params.addValue("idPattern", idPattern)
        }

        sql.append(" ORDER BY o.created_at DESC, o.id DESC")

        return jdbcTemplate.query(sql.toString(), params) { rs, _ ->
            OrderListItemResponse(
                id = rs.getInt("id"),
                clientName = rs.getString("client_name"),
                clientPhone = rs.getString("client_phone"),
                channel = OrderChannel.fromValue(rs.getString("channel")),
                status = OrderStatus.fromValue(rs.getString("status")),
                itemsCount = rs.getInt("items_count"),
                totalAmount = rs.getBigDecimal("total_amount") ?: BigDecimal.ZERO,
                deadlineText = rs.getString("deadline_text"),
                createdAt = rs.getTimestamp("created_at").toInstant(),
                updatedAt = rs.getTimestamp("updated_at").toInstant(),
            )
        }
    }

    companion object {
        private val HASH_DIGITS_REGEX = Regex("^#[0-9]+$")

        private const val BASE_QUERY = """
            SELECT
                o.id,
                c.name AS client_name,
                c.phone AS client_phone,
                o.channel,
                o.status,
                COALESCE(oi_agg.items_count, 0)::INT AS items_count,
                COALESCE(oi_agg.total_amount, 0)::NUMERIC(12, 2) AS total_amount,
                o.deadline_text,
                o.created_at,
                o.updated_at
            FROM orders o
            JOIN clients c ON c.id = o.client_id
            LEFT JOIN (
                SELECT
                    order_id,
                    COUNT(*)::INT AS items_count,
                    COALESCE(SUM(price), 0)::NUMERIC(12, 2) AS total_amount
                FROM order_items
                GROUP BY order_id
            ) oi_agg ON oi_agg.order_id = o.id
            WHERE 1 = 1
        """

        private const val SEARCH_CLAUSE = """
             AND (
                c.name ILIKE :textPattern
                OR c.phone ILIKE :textPattern
                OR c.contact_handle ILIKE :textPattern
                OR o.summary ILIKE :textPattern
                OR CAST(o.id AS TEXT) ILIKE :idPattern
            )
        """
    }
}
