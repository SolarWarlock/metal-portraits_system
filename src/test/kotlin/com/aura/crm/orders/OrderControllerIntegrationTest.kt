package com.aura.crm.orders

import com.aura.crm.TestcontainersConfiguration
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.greaterThanOrEqualTo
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class)
class OrderControllerIntegrationTest @Autowired constructor(
    private val mockMvc: MockMvc,
    private val jdbcTemplate: JdbcTemplate,
    private val objectMapper: ObjectMapper,
) {

    @BeforeEach
    fun cleanDatabase() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE order_status_history, order_items, orders, clients RESTART IDENTITY CASCADE"
        )
    }

    @Test
    fun `POST api orders creates order with inline client, items, ignores unknown status, and preserves wire format`() {
        val payload = """
            {
              "channel": "Telegram",
              "status": "Оплачен",
              "unknown_extra_field": "should be ignored",
              "client": {
                "name": "Анна Петрова",
                "phone": "+7 999 111-22-33",
                "contact_handle": "@anna_p"
              },
              "deadline_text": "к пятнице",
              "budget": 12000.50,
              "summary": "Портрет семьи на металле",
              "items": [
                {
                  "size": "30x40",
                  "people_count": 3,
                  "has_frame": true,
                  "is_gift": true,
                  "description": "Семья из 3 человек",
                  "price": 8500.00
                },
                {
                  "size": "20x30",
                  "price": 3000.50
                }
              ]
            }
        """.trimIndent()

        val result = mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id", greaterThanOrEqualTo(1001)))
            .andExpect(jsonPath("$.channel").value("Telegram"))
            .andExpect(jsonPath("$.status").value("Новая заявка"))
            .andExpect(jsonPath("$.deadline_text").value("к пятнице"))
            .andExpect(jsonPath("$.client.name").value("Анна Петрова"))
            .andExpect(jsonPath("$.client.contact_handle").value("@anna_p"))
            .andExpect(jsonPath("$.items", hasSize<Any>(2)))
            .andExpect(jsonPath("$.items[0].has_pets").value(false))
            .andExpect(jsonPath("$.items[0].has_frame").value(true))
            .andExpect(jsonPath("$.items[0].is_gift").value(true))
            .andExpect(jsonPath("$.items[1].is_gift").value(false))
            .andExpect(jsonPath("$.status_history", hasSize<Any>(1)))
            .andExpect(jsonPath("$.status_history[0].from_status").value(nullValue()))
            .andExpect(jsonPath("$.status_history[0].to_status").value("Новая заявка"))
            .andExpect(jsonPath("$.status_history[0].comment").value("Заказ создан"))
            .andReturn()

        assertOrderWireFormat(result.response.contentAsString)
    }

    private fun assertOrderWireFormat(responseBody: String) {
        val tree = objectMapper.readTree(responseBody)
        assertThat(tree.has("raw_message")).isTrue()
        assertThat(tree.get("raw_message").isNull).isTrue()
        assertThat(tree.has("photo_url")).isTrue()
        assertThat(tree.get("photo_url").isNull).isTrue()
        assertThat(tree.get("status_history").get(0).has("from_status")).isTrue()
        assertThat(tree.get("status_history").get(0).get("from_status").isNull).isTrue()
        assertThat(tree.get("budget").isNumber).isTrue()
        assertThat(tree.get("budget").decimalValue()).isEqualByComparingTo("12000.50")
        assertThat(tree.get("total_amount").isNumber).isTrue()
        assertThat(tree.get("total_amount").decimalValue()).isEqualByComparingTo("11500.50")
        assertThat(tree.get("items").get(0).get("price").isNumber).isTrue()
    }

    @Test
    fun `POST api orders creates anonymous draft when client and items are omitted`() {
        val result = mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channel": "сайт"}"""),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.channel").value("сайт"))
            .andExpect(jsonPath("$.status").value("Новая заявка"))
            .andExpect(jsonPath("$.items", hasSize<Any>(0)))
            .andReturn()

        val tree = objectMapper.readTree(result.response.contentAsString)
        assertThat(tree.get("total_amount").isNumber).isTrue()
        assertThat(tree.get("total_amount").decimalValue()).isEqualByComparingTo("0.00")
        assertThat(tree.get("client").has("name")).isTrue()
        assertThat(tree.get("client").get("name").isNull).isTrue()
        assertThat(tree.get("client").get("phone").isNull).isTrue()
        assertThat(tree.get("client").get("contact_handle").isNull).isTrue()
    }

    @Test
    fun `POST api orders links existing client_id and ignores inline client`() {
        val firstResponse = mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channel": "VK", "client": {"name": "Иван Существующий", "phone": "+7 901 000-00-01"}}"""),
        )
            .andExpect(status().isCreated)
            .andReturn()

        val existingClientId = objectMapper.readTree(firstResponse.response.contentAsString)
            .get("client").get("id").asInt()

        mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "channel": "WhatsApp",
                      "client_id": $existingClientId,
                      "client": {"name": "Ignored Name"}
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.client.id").value(existingClientId))
            .andExpect(jsonPath("$.client.name").value("Иван Существующий"))
    }

    @Test
    fun `POST api orders returns 404 when client_id does not exist`() {
        mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channel": "Telegram", "client_id": 999999}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail").value("Client 999999 not found"))

        val ordersCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Long::class.java)
        assertThat(ordersCount).isEqualTo(0L)
    }

    @Test
    fun `POST api orders returns 422 with detail array on validation and binding errors`() {
        // Missing required channel
        mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"budget": 5000}"""),
        )
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail").isArray)
            .andExpect(jsonPath("$.detail[0].loc").isArray)
            .andExpect(jsonPath("$.detail[0].msg").isString)
            .andExpect(jsonPath("$.detail[0].type").isString)

        // Invalid channel enum
        mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channel": "Instagram"}"""),
        )
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail").isArray)
            .andExpect(jsonPath("$.detail[0].msg").isString)

        // Negative budget and negative item price/people_count
        mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "channel": "Telegram",
                      "budget": -10,
                      "items": [{"people_count": -1, "price": -5}]
                    }
                    """.trimIndent(),
                ),
        )
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail", hasSize<Any>(3)))
    }

    @Test
    fun `GET api orders filters by status, channel, and search including hash-prefixed id`() {
        val id1 = createOrder(
            """
            {
              "channel": "Telegram",
              "client": {"name": "Елена Соколова", "phone": "+7 900 123-45-67", "contact_handle": "@elena_metal"},
              "summary": "Подарок на юбилей",
              "items": [{"size": "30x40", "price": 8500}]
            }
            """.trimIndent(),
        )
        val id2 = createOrder(
            """
            {
              "channel": "WhatsApp",
              "client": {"name": "Дмитрий Волков", "phone": "+7 911 555-66-77"},
              "summary": "Портрет собаки",
              "items": [{"size": "20x30", "price": 4500}, {"size": "40x60", "price": 9500}]
            }
            """.trimIndent(),
        )

        mockMvc.perform(
            patch("/api/orders/$id2/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "Оплачен", "comment": "Оплачено картой"}"""),
        ).andExpect(status().isOk)

        // Unfiltered list: ordered by created_at DESC, id DESC
        mockMvc.perform(get("/api/orders"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(2)))
            .andExpect(jsonPath("$[0].id").value(id2))
            .andExpect(jsonPath("$[0].items_count").value(2))
            .andExpect(jsonPath("$[0].total_amount").value(14000.0))
            .andExpect(jsonPath("$[1].id").value(id1))
            .andExpect(jsonPath("$[1].items_count").value(1))

        // Filter by status + channel
        mockMvc.perform(get("/api/orders").param("status", "Оплачен").param("channel", "WhatsApp"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].id").value(id2))

        // Case-insensitive search by handle
        mockMvc.perform(get("/api/orders").param("search", "ELENA_METAL"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].id").value(id1))

        // Hash-prefixed numeric ID search (#<id>)
        mockMvc.perform(get("/api/orders").param("search", "#$id1"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].id").value(id1))

        // Whitespace-only search ignored
        mockMvc.perform(get("/api/orders").param("search", "   "))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(2)))

        // Invalid status query param -> 422
        mockMvc.perform(get("/api/orders").param("status", "Неизвестный"))
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail[0].loc[0]").value("query"))
    }

    @Test
    fun `GET api orders by id returns full detail, 404 when missing, and 422 on non-integer id`() {
        val orderId = createOrder(
            """
            {
              "channel": "VK",
              "client": {"name": "Ольга"},
              "items": [{"size": "20x30", "price": 4000}, {"size": "30x40", "price": null}]
            }
            """.trimIndent(),
        )

        mockMvc.perform(get("/api/orders/$orderId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(orderId))
            .andExpect(jsonPath("$.total_amount").value(4000.0))
            .andExpect(jsonPath("$.items", hasSize<Any>(2)))
            .andExpect(jsonPath("$.items[0].size").value("20x30"))
            .andExpect(jsonPath("$.items[1].size").value("30x40"))
            .andExpect(jsonPath("$.status_history", hasSize<Any>(1)))

        mockMvc.perform(get("/api/orders/999999"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail").value("Order 999999 not found"))

        mockMvc.perform(get("/api/orders/not-a-number"))
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail[0].loc[0]").value("path"))
    }

    @Test
    fun `PATCH api orders status supports permissive transitions, same-status history, 404, and 422`() {
        val orderId = createOrder("""{"channel": "Telegram"}""")

        // Forward to terminal status
        mockMvc.perform(
            patch("/api/orders/$orderId/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "Получен", "comment": "Вручён клиенту"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("Получен"))
            .andExpect(jsonPath("$.status_history", hasSize<Any>(2)))
            .andExpect(jsonPath("$.status_history[1].from_status").value("Новая заявка"))
            .andExpect(jsonPath("$.status_history[1].to_status").value("Получен"))
            .andExpect(jsonPath("$.status_history[1].comment").value("Вручён клиенту"))

        // Backwards transition out of terminal status
        mockMvc.perform(
            patch("/api/orders/$orderId/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "В производстве"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("В производстве"))
            .andExpect(jsonPath("$.status_history", hasSize<Any>(3)))
            .andExpect(jsonPath("$.status_history[2].from_status").value("Получен"))
            .andExpect(jsonPath("$.status_history[2].to_status").value("В производстве"))
            .andExpect(jsonPath("$.status_history[2].comment").value(nullValue()))

        // Same-status transition still appends history
        mockMvc.perform(
            patch("/api/orders/$orderId/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "В производстве", "comment": "Уточнение"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status_history", hasSize<Any>(4)))
            .andExpect(jsonPath("$.status_history[3].from_status").value("В производстве"))
            .andExpect(jsonPath("$.status_history[3].to_status").value("В производстве"))

        // Missing order -> 404
        mockMvc.perform(
            patch("/api/orders/999999/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "Отменён"}"""),
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail").value("Order 999999 not found"))

        // Invalid status -> 422
        mockMvc.perform(
            patch("/api/orders/$orderId/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"status": "Несуществующий"}"""),
        )
            .andExpect(status().isUnprocessableEntity)
            .andExpect(jsonPath("$.detail").isArray)
    }

    private fun createOrder(jsonBody: String): Int {
        val result = mockMvc.perform(
            post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonBody),
        )
            .andExpect(status().isCreated)
            .andReturn()
        return objectMapper.readTree(result.response.contentAsString).get("id").asInt()
    }
}
