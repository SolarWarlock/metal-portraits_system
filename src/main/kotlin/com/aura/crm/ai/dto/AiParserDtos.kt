package com.aura.crm.ai.dto

import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

enum class AiIntent(@get:JsonValue val value: String) {
    NEW_ORDER("new_order"),
    EXISTING_ORDER_INQUIRY("existing_order_inquiry"),
    PRICE_QUESTION("price_question"),
    OTHER("other"),
    ;

    companion object {
        private val byValue: Map<String, AiIntent> = entries.associateBy { it.value }

        @JvmStatic
        @JsonCreator
        fun fromValue(value: String): AiIntent =
            byValue[value]
                ?: throw IllegalArgumentException(
                    "Invalid intent '$value'. Allowed values: ${entries.joinToString(", ") { it.value }}",
                )
    }
}

data class AiParseRequest(
    @field:NotNull
    @field:Size(min = 1, max = 4000)
    val message: String? = null,

    val channel: OrderChannel = OrderChannel.TELEGRAM,
)

data class AiParsedClient(
    val name: String? = null,
    val phone: String? = null,
    val contactHandle: String? = null,
)

data class AiParsedItem(
    val size: String? = null,
    val peopleCount: Int? = null,
    val hasPets: Boolean = false,
    val hasFrame: Boolean = false,
    @param:JsonProperty("is_gift")
    @get:JsonProperty("is_gift")
    val isGift: Boolean = false,
    val description: String? = null,
    val price: BigDecimal? = null,
)

data class ExistingOrderSnapshot(
    val id: Int,
    val status: OrderStatus,
    val updatedAt: Instant,
    val deadlineText: String?,
    val budget: BigDecimal?,
    val itemsCount: Int = 0,
)

data class AiParseResponse(
    val intent: AiIntent,
    val existingOrderId: Int? = null,
    val summary: String? = null,
    val client: AiParsedClient = AiParsedClient(),
    val items: List<AiParsedItem> = emptyList(),
    val deadlineText: String? = null,
    val budget: BigDecimal? = null,
    val missingInfo: List<String> = emptyList(),
    val questionsForClient: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val existingOrderSnapshot: ExistingOrderSnapshot? = null,
)
