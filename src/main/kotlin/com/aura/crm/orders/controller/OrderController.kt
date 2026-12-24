package com.aura.crm.orders.controller

import com.aura.crm.orders.dto.OrderCreateRequest
import com.aura.crm.orders.dto.OrderDetailResponse
import com.aura.crm.orders.dto.OrderListItemResponse
import com.aura.crm.orders.dto.OrderStatusUpdateRequest
import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import com.aura.crm.orders.service.OrderService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/orders")
class OrderController(
    private val orderService: OrderService,
) {

    @GetMapping
    fun listOrders(
        @RequestParam(required = false) status: OrderStatus?,
        @RequestParam(required = false) channel: OrderChannel?,
        @RequestParam(required = false) search: String?,
    ): List<OrderListItemResponse> =
        orderService.listOrders(status = status, channel = channel, search = search)

    @GetMapping("/{order_id}")
    fun getOrder(
        @PathVariable("order_id") orderId: Int,
    ): OrderDetailResponse =
        orderService.getOrder(orderId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createOrder(
        @Valid @RequestBody request: OrderCreateRequest,
    ): OrderDetailResponse =
        orderService.createOrder(request)

    @PatchMapping("/{order_id}/status")
    fun updateOrderStatus(
        @PathVariable("order_id") orderId: Int,
        @Valid @RequestBody request: OrderStatusUpdateRequest,
    ): OrderDetailResponse =
        orderService.updateOrderStatus(orderId, request)
}
