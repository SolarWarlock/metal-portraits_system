package com.aura.crm.orders.dto

import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

data class ClientCreateRequest(
    @field:Size(max = 255)
    val name: String? = null,

    @field:Size(max = 50)
    val phone: String? = null,

    @field:Size(max = 100)
    val contactHandle: String? = null,
)

data class ClientReadResponse(
    val id: Int,
    val name: String?,
    val phone: String?,
    val contactHandle: String?,
)

data class OrderItemCreateRequest(
    @field:Size(max = 50)
    val size: String? = null,

    @field:Min(0)
    val peopleCount: Int? = null,

    val hasPets: Boolean = false,

    val hasFrame: Boolean = false,

    @param:JsonProperty("is_gift")
    @get:JsonProperty("is_gift")
    val isGift: Boolean = false,

    val description: String? = null,

    @field:DecimalMin("0.0")
    val price: BigDecimal? = null,
)

data class OrderItemReadResponse(
    val id: Int,
    val size: String?,
    val peopleCount: Int?,
    val hasPets: Boolean,
    val hasFrame: Boolean,
    @param:JsonProperty("is_gift")
    @get:JsonProperty("is_gift")
    val isGift: Boolean,
    val description: String?,
    val price: BigDecimal?,
)

data class StatusHistoryReadResponse(
    val id: Int,
    val fromStatus: OrderStatus?,
    val toStatus: OrderStatus,
    val comment: String?,
    val changedAt: Instant,
)

data class OrderCreateRequest(
    @field:NotNull
    val channel: OrderChannel? = null,

    val clientId: Int? = null,

    @field:Valid
    val client: ClientCreateRequest? = null,

    @field:Size(max = 100)
    val deadlineText: String? = null,

    @field:DecimalMin("0.0")
    val budget: BigDecimal? = null,

    val summary: String? = null,

    val rawMessage: String? = null,

    val photoUrl: String? = null,

    @field:Valid
    val items: List<OrderItemCreateRequest> = emptyList(),
)

data class OrderStatusUpdateRequest(
    @field:NotNull
    val status: OrderStatus? = null,

    val comment: String? = null,
)

data class OrderListItemResponse(
    val id: Int,
    val clientName: String?,
    val clientPhone: String?,
    val channel: OrderChannel,
    val status: OrderStatus,
    val itemsCount: Int,
    val totalAmount: BigDecimal,
    val deadlineText: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class OrderDetailResponse(
    val id: Int,
    val channel: OrderChannel,
    val status: OrderStatus,
    val deadlineText: String?,
    val budget: BigDecimal?,
    val summary: String?,
    val rawMessage: String?,
    val photoUrl: String?,
    val totalAmount: BigDecimal,
    val createdAt: Instant,
    val updatedAt: Instant,
    val client: ClientReadResponse,
    val items: List<OrderItemReadResponse>,
    val statusHistory: List<StatusHistoryReadResponse>,
)
