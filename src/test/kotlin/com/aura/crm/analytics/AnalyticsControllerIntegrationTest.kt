package com.aura.crm.analytics

import com.aura.crm.TestcontainersConfiguration
import com.aura.crm.seed.DemoDataSeeder
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant
import java.time.temporal.ChronoUnit

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class)
class AnalyticsControllerIntegrationTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val jdbcTemplate: JdbcTemplate,
    private val demoDataSeeder: DemoDataSeeder,
    private val objectMapper: ObjectMapper,
) {

    @BeforeEach
    fun cleanDatabase() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE order_status_history, order_items, orders, clients RESTART IDENTITY CASCADE"
        )
    }

    @Test
    fun `GET api analytics summary returns empty-safe defaults on empty database`() {
        val result = mockMvc.perform(get("/api/analytics/summary"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.monthly_revenue", hasSize<Any>(0)))
            .andExpect(jsonPath("$.status_funnel", hasSize<Any>(8)))
            .andExpect(jsonPath("$.status_funnel[0].status").value("Новая заявка"))
            .andExpect(jsonPath("$.status_funnel[0].step_order").value(1))
            .andExpect(jsonPath("$.status_funnel[7].status").value("Отменён"))
            .andExpect(jsonPath("$.channel_metrics", hasSize<Any>(4)))
            .andExpect(jsonPath("$.channel_metrics[0].channel").value("Telegram"))
            .andExpect(jsonPath("$.channel_metrics[3].channel").value("VK"))
            .andExpect(jsonPath("$.avg_payment_to_shipping.sample_size").value(0))
            .andExpect(jsonPath("$.stuck_orders", hasSize<Any>(0)))
            .andReturn()

        val tree = objectMapper.readTree(result.response.contentAsString)
        val avgNode = tree.get("avg_payment_to_shipping")
        assertThat(avgNode.has("avg_days")).isTrue()
        assertThat(avgNode.get("avg_days").isNull).isTrue()
        assertThat(tree.get("channel_metrics").get(0).get("conversion_rate_pct").isNumber).isTrue()
        assertThat(tree.get("channel_metrics").get(0).get("avg_check").isNumber).isTrue()
    }

    @Test
    fun `GET api analytics summary handles cancelled orders, anomalies, and stuck threshold per SQL spec`() {
        val clientId = insertClient("Клиент Тест")
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)

        // 1. Paid & received (Telegram, 8000, paid->shipped = 3.0 days)
        val o1 = insertOrder(clientId, "Telegram", "Получен", now.minus(12, ChronoUnit.DAYS))
        insertItem(o1, BigDecimal("5000.00"))
        insertItem(o1, BigDecimal("3000.00"))
        insertHistory(o1, null, "Новая заявка", Instant.parse("2026-01-09T10:00:00Z"))
        insertHistory(o1, "Новая заявка", "Оплачен", Instant.parse("2026-01-10T10:00:00Z"))
        insertHistory(o1, "Оплачен", "Отправлен", Instant.parse("2026-01-13T10:00:00Z"))
        insertHistory(o1, "Отправлен", "Получен", Instant.parse("2026-01-14T10:00:00Z"))

        // 2. Paid, shipped (5.0 days), then cancelled (WhatsApp, 5000)
        // Excluded from monthly_revenue & channel_metrics.paid_orders, INCLUDED in avg_payment_to_shipping!
        val o2 = insertOrder(clientId, "WhatsApp", "Отменён", now.minus(12, ChronoUnit.DAYS))
        insertItem(o2, BigDecimal("5000.00"))
        insertHistory(o2, null, "Новая заявка", Instant.parse("2026-01-14T00:00:00Z"))
        insertHistory(o2, "Новая заявка", "Оплачен", Instant.parse("2026-01-15T00:00:00Z"))
        insertHistory(o2, "Оплачен", "Отправлен", Instant.parse("2026-01-20T00:00:00Z"))
        insertHistory(o2, "Отправлен", "Отменён", now.minus(10, ChronoUnit.DAYS))

        // 3. Anomalous order (shipped_at < paid_at) + active stuck 8 days
        val o3 = insertOrder(clientId, "VK", "В производстве", now.minus(15, ChronoUnit.DAYS))
        insertItem(o3, BigDecimal("4000.00"))
        insertHistory(o3, null, "Новая заявка", Instant.parse("2026-02-01T00:00:00Z"))
        insertHistory(o3, "Новая заявка", "Отправлен", Instant.parse("2026-02-02T00:00:00Z"))
        insertHistory(o3, "Отправлен", "Оплачен", Instant.parse("2026-02-05T00:00:00Z"))
        insertHistory(o3, "Оплачен", "В производстве", now.minus(8, ChronoUnit.DAYS))

        // 4. Active order updated 2 days ago (not stuck)
        val o4 = insertOrder(clientId, "сайт", "Новая заявка", now.minus(2, ChronoUnit.DAYS))
        insertHistory(o4, null, "Новая заявка", now.minus(2, ChronoUnit.DAYS))

        val result = mockMvc.perform(get("/api/analytics/summary"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.monthly_revenue", hasSize<Any>(2)))
            .andExpect(jsonPath("$.monthly_revenue[0].month").value("2026-01"))
            .andExpect(jsonPath("$.monthly_revenue[0].orders_count").value(1))
            .andExpect(jsonPath("$.monthly_revenue[0].revenue").value(8000.0))
            .andExpect(jsonPath("$.monthly_revenue[1].month").value("2026-02"))
            .andExpect(jsonPath("$.monthly_revenue[1].revenue").value(4000.0))
            .andExpect(jsonPath("$.avg_payment_to_shipping.sample_size").value(2))
            .andExpect(jsonPath("$.avg_payment_to_shipping.avg_days").value(4.0))
            .andExpect(jsonPath("$.stuck_orders", hasSize<Any>(1)))
            .andExpect(jsonPath("$.stuck_orders[0].order_id").value(o3))
            .andExpect(jsonPath("$.stuck_orders[0].total_amount").value(4000.0))
            .andReturn()

        val tree = objectMapper.readTree(result.response.contentAsString)
        val whatsapp = tree.get("channel_metrics").get(1)
        assertThat(whatsapp.get("channel").asText()).isEqualTo("WhatsApp")
        assertThat(whatsapp.get("total_orders").asInt()).isEqualTo(1)
        assertThat(whatsapp.get("paid_orders").asInt()).isEqualTo(0)
        assertThat(whatsapp.get("conversion_rate_pct").decimalValue()).isEqualByComparingTo("0.00")
    }

    @Test
    fun `GET api analytics summary matches all 5 PostgreSQL BI views 1 to 1 on seeded data`() {
        assertThat(demoDataSeeder.seedIfEmpty()).isTrue()

        val response = mockMvc.perform(get("/api/analytics/summary"))
            .andExpect(status().isOk)
            .andReturn()
        val tree = objectMapper.readTree(response.response.contentAsString)

        val viewMonthly = jdbcTemplate.queryForList("SELECT month, orders_count, revenue FROM v_monthly_revenue")
        val viewFunnel = jdbcTemplate.queryForList("SELECT status, step_order, orders_count FROM v_status_funnel")
        val viewChannels = jdbcTemplate.queryForList(
            "SELECT channel, total_orders, paid_orders, conversion_rate_pct, avg_check FROM v_channel_metrics",
        )
        val viewAvg = jdbcTemplate.queryForMap("SELECT avg_days, sample_size FROM v_avg_payment_to_shipping")
        val viewStuck = jdbcTemplate.queryForList("SELECT order_id, status, total_amount FROM v_stuck_orders")

        assertThat(tree.get("monthly_revenue").size()).isEqualTo(viewMonthly.size)
        viewMonthly.forEachIndexed { idx, row ->
            val node = tree.get("monthly_revenue").get(idx)
            assertThat(node.get("month").asText()).isEqualTo(row["month"])
            assertThat(node.get("orders_count").asInt()).isEqualTo(row["orders_count"])
            assertThat(node.get("revenue").decimalValue()).isEqualByComparingTo(row["revenue"] as BigDecimal)
        }

        assertThat(tree.get("status_funnel").size()).isEqualTo(viewFunnel.size)
        viewFunnel.forEachIndexed { idx, row ->
            assertThat(tree.get("status_funnel").get(idx).get("orders_count").asInt()).isEqualTo(row["orders_count"])
        }

        assertThat(tree.get("channel_metrics").size()).isEqualTo(viewChannels.size)
        viewChannels.forEachIndexed { idx, row ->
            val node = tree.get("channel_metrics").get(idx)
            assertThat(node.get("channel").asText()).isEqualTo(row["channel"])
            assertThat(node.get("paid_orders").asInt()).isEqualTo(row["paid_orders"])
            assertThat(node.get("avg_check").decimalValue()).isEqualByComparingTo(row["avg_check"] as BigDecimal)
        }

        assertThat(tree.get("avg_payment_to_shipping").get("sample_size").asInt()).isEqualTo(viewAvg["sample_size"])
        assertThat(tree.get("avg_payment_to_shipping").get("avg_days").decimalValue())
            .isEqualByComparingTo(viewAvg["avg_days"] as BigDecimal)

        assertThat(tree.get("stuck_orders").size()).isEqualTo(viewStuck.size)
        val controlStuck = tree.get("stuck_orders").firstOrNull { it.get("order_id").asInt() == 1043 }
        assertThat(controlStuck).isNotNull()
        assertThat(controlStuck?.get("days_in_status")?.asDouble()).isGreaterThanOrEqualTo(20.0)
        assertThat(controlStuck?.get("total_amount")?.decimalValue()).isEqualByComparingTo("8500.00")
    }

    private fun insertClient(name: String): Int =
        requireNotNull(
            jdbcTemplate.queryForObject("INSERT INTO clients (name) VALUES (?) RETURNING id", Int::class.java, name),
        )

    private fun insertOrder(clientId: Int, channel: String, status: String, createdAt: Instant): Int =
        requireNotNull(
            jdbcTemplate.queryForObject(
                """
                INSERT INTO orders (client_id, channel, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?) RETURNING id
                """.trimIndent(),
                Int::class.java,
                clientId,
                channel,
                status,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt),
            ),
        )

    private fun insertItem(orderId: Int, price: BigDecimal) {
        jdbcTemplate.update(
            "INSERT INTO order_items (order_id, size, price) VALUES (?, '30x40', ?)",
            orderId,
            price,
        )
    }

    private fun insertHistory(orderId: Int, fromStatus: String?, toStatus: String, changedAt: Instant) {
        jdbcTemplate.update(
            "INSERT INTO order_status_history (order_id, from_status, to_status, changed_at) VALUES (?, ?, ?, ?)",
            orderId,
            fromStatus,
            toStatus,
            Timestamp.from(changedAt),
        )
    }
}
