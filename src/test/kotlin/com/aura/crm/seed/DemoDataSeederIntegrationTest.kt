package com.aura.crm.seed

import com.aura.crm.TestcontainersConfiguration
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class)
class DemoDataSeederIntegrationTest @Autowired constructor(
    private val demoDataSeeder: DemoDataSeeder,
    private val jdbcTemplate: JdbcTemplate,
    private val mockMvc: MockMvc,
    private val objectMapper: ObjectMapper,
) {

    @BeforeEach
    fun cleanDatabase() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE order_status_history, order_items, orders, clients RESTART IDENTITY CASCADE"
        )
    }

    @Test
    fun `seedIfEmpty is idempotent and satisfies dataset and BI view invariants`() {
        assertThat(demoDataSeeder.seedIfEmpty()).isTrue()
        assertThat(demoDataSeeder.seedIfEmpty()).isFalse()

        val clientsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clients", Long::class.java)
        val ordersCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Long::class.java)
        val distinctChannels = jdbcTemplate.queryForObject(
            "SELECT COUNT(DISTINCT channel) FROM orders",
            Int::class.java
        )
        val distinctStatuses = jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT status) FROM orders", Int::class.java)
        val emptyDrafts = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM orders o LEFT JOIN order_items oi ON oi.order_id = o.id WHERE oi.id IS NULL",
            Int::class.java,
        )
        val nonMonotonicCount = jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) FROM (
                SELECT order_id, changed_at, LAG(changed_at) OVER (PARTITION BY order_id ORDER BY id) AS prev_at
                FROM order_status_history
            ) t WHERE prev_at IS NOT NULL AND changed_at < prev_at
            """.trimIndent(),
            Int::class.java,
        )

        assertThat(clientsCount).isEqualTo(151L)
        assertThat(ordersCount).isEqualTo(200L)
        assertThat(distinctChannels).isEqualTo(4)
        assertThat(distinctStatuses).isEqualTo(8)
        assertThat(emptyDrafts).isEqualTo(10)
        assertThat(nonMonotonicCount).isEqualTo(0)

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_monthly_revenue", Int::class.java))
            .isGreaterThan(0)
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_status_funnel", Int::class.java))
            .isEqualTo(8)
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_channel_metrics", Int::class.java))
            .isEqualTo(4)
        assertThat(jdbcTemplate.queryForObject("SELECT sample_size FROM v_avg_payment_to_shipping", Int::class.java))
            .isGreaterThan(0)
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM v_stuck_orders", Int::class.java))
            .isGreaterThanOrEqualTo(10)
    }

    @Test
    fun `seedIfEmpty populates Control Order 1043 and syncs orders sequence`() {
        assertThat(demoDataSeeder.seedIfEmpty()).isTrue()

        mockMvc.perform(get("/api/orders/1043"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1043))
            .andExpect(jsonPath("$.channel").value("Telegram"))
            .andExpect(jsonPath("$.status").value("В производстве"))
            .andExpect(jsonPath("$.budget").value(10000.0))
            .andExpect(jsonPath("$.deadline_text").value(nullValue()))
            .andExpect(jsonPath("$.summary").value("Металлический портрет 30x40 в подарок"))
            .andExpect(jsonPath("$.total_amount").value(8500.0))
            .andExpect(jsonPath("$.client.name").value("Елена"))
            .andExpect(jsonPath("$.client.phone").value("+7 900 123-45-67"))
            .andExpect(jsonPath("$.client.contact_handle").value("@elena_portrait"))
            .andExpect(jsonPath("$.items", hasSize<Any>(1)))
            .andExpect(jsonPath("$.items[0].size").value("30x40"))
            .andExpect(jsonPath("$.items[0].people_count").value(2))
            .andExpect(jsonPath("$.items[0].has_pets").value(false))
            .andExpect(jsonPath("$.items[0].has_frame").value(true))
            .andExpect(jsonPath("$.items[0].is_gift").value(true))
            .andExpect(jsonPath("$.items[0].description").value("Парный портрет на металле"))
            .andExpect(jsonPath("$.items[0].price").value(8500.0))
            .andExpect(jsonPath("$.status_history", hasSize<Any>(5)))

        val controlStuckDays = jdbcTemplate.queryForObject(
            "SELECT days_in_status FROM v_stuck_orders WHERE order_id = 1043",
            Double::class.java,
        )
        assertThat(controlStuckDays).isGreaterThanOrEqualTo(20.0)

        mockMvc.perform(get("/api/orders").param("search", "#1043"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].id").value(1043))

        val postResult = mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channel": "Telegram", "summary": "После сидирования"}"""),
        )
            .andExpect(status().isCreated)
            .andReturn()

        val newOrderId = objectMapper.readTree(postResult.response.contentAsString).get("id").asInt()
        assertThat(newOrderId).isGreaterThan(1200)
    }
}
