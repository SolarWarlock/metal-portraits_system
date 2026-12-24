package com.aura.crm.orders.service

import com.aura.crm.common.ResourceNotFoundException
import com.aura.crm.orders.dto.ClientReadResponse
import com.aura.crm.orders.dto.OrderCreateRequest
import com.aura.crm.orders.dto.OrderDetailResponse
import com.aura.crm.orders.dto.OrderItemReadResponse
import com.aura.crm.orders.dto.OrderListItemResponse
import com.aura.crm.orders.dto.OrderStatusUpdateRequest
import com.aura.crm.orders.dto.StatusHistoryReadResponse
import com.aura.crm.orders.entity.ClientEntity
import com.aura.crm.orders.entity.OrderEntity
import com.aura.crm.orders.entity.OrderItemEntity
import com.aura.crm.orders.entity.OrderStatusHistoryEntity
import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import com.aura.crm.orders.repository.ClientRepository
import com.aura.crm.orders.repository.OrderItemRepository
import com.aura.crm.orders.repository.OrderListQueryRepository
import com.aura.crm.orders.repository.OrderRepository
import com.aura.crm.orders.repository.OrderStatusHistoryRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant

@Service
class OrderService(
    private val clientRepository: ClientRepository,
    private val orderRepository: OrderRepository,
    private val orderItemRepository: OrderItemRepository,
    private val orderStatusHistoryRepository: OrderStatusHistoryRepository,
    private val orderListQueryRepository: OrderListQueryRepository,
) {

    @Transactional(readOnly = true)
    fun listOrders(
        status: OrderStatus?,
        channel: OrderChannel?,
        search: String?,
    ): List<OrderListItemResponse> =
        orderListQueryRepository.listOrders(status = status, channel = channel, search = search)

    @Transactional(readOnly = true)
    fun getOrder(orderId: Int): OrderDetailResponse {
        val order = orderRepository.findWithClientById(orderId)
            ?: throw ResourceNotFoundException("Order $orderId not found")
        val items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId)
        val history = orderStatusHistoryRepository.findByOrderIdOrderByChangedAtAscIdAsc(orderId)
        return toDetailResponse(order, items, history)
    }

    @Transactional
    fun createOrder(request: OrderCreateRequest): OrderDetailResponse {
        val channel = requireNotNull(request.channel) { "Channel is required" }
        val now = Instant.now()
        val client = resolveClient(request, now)

        val savedOrder = orderRepository.save(
            OrderEntity(
                client = client,
                channel = channel,
                status = OrderStatus.NEW,
                createdAt = now,
                updatedAt = now,
            ).apply {
                deadlineText = request.deadlineText
                budget = request.budget
                summary = request.summary
                rawMessage = request.rawMessage
                photoUrl = request.photoUrl
            },
        )

        val savedItems = if (request.items.isEmpty()) {
            emptyList()
        } else {
            val entities = request.items.map { item ->
                OrderItemEntity(
                    order = savedOrder,
                    size = item.size,
                    peopleCount = item.peopleCount,
                    hasPets = item.hasPets,
                    hasFrame = item.hasFrame,
                    isGift = item.isGift,
                ).apply {
                    description = item.description
                    price = item.price
                }
            }
            orderItemRepository.saveAll(entities)
        }

        val initialHistory = orderStatusHistoryRepository.save(
            OrderStatusHistoryEntity(
                order = savedOrder,
                fromStatus = null,
                toStatus = OrderStatus.NEW,
                comment = INITIAL_HISTORY_COMMENT,
                changedAt = now,
            ),
        )

        return toDetailResponse(savedOrder, savedItems, listOf(initialHistory))
    }

    @Transactional
    fun updateOrderStatus(orderId: Int, request: OrderStatusUpdateRequest): OrderDetailResponse {
        val targetStatus = requireNotNull(request.status) { "Status is required" }
        val order = orderRepository.findByIdForUpdate(orderId)
            ?: throw ResourceNotFoundException("Order $orderId not found")

        val previousStatus = order.status
        val now = Instant.now()
        order.status = targetStatus
        order.updatedAt = now
        orderRepository.save(order)

        orderStatusHistoryRepository.saveAndFlush(
            OrderStatusHistoryEntity(
                order = order,
                fromStatus = previousStatus,
                toStatus = targetStatus,
                comment = request.comment,
                changedAt = now,
            ),
        )

        val items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId)
        val history = orderStatusHistoryRepository.findByOrderIdOrderByChangedAtAscIdAsc(orderId)
        return toDetailResponse(order, items, history)
    }

    private fun resolveClient(request: OrderCreateRequest, now: Instant): ClientEntity {
        val clientId = request.clientId
        return if (clientId != null) {
            clientRepository.findById(clientId)
                .orElseThrow { ResourceNotFoundException("Client $clientId not found") }
        } else {
            val input = request.client
            clientRepository.save(
                ClientEntity(
                    name = input?.name,
                    phone = input?.phone,
                    contactHandle = input?.contactHandle,
                    createdAt = now,
                ),
            )
        }
    }

    private fun toDetailResponse(
        order: OrderEntity,
        items: List<OrderItemEntity>,
        history: List<OrderStatusHistoryEntity>,
    ): OrderDetailResponse {
        val orderId = requireNotNull(order.id) { "Persisted order must have an ID" }
        val client = order.client
        val clientId = requireNotNull(client.id) { "Persisted client must have an ID" }

        val totalAmount = items
            .mapNotNull { it.price }
            .fold(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP)

        return OrderDetailResponse(
            id = orderId,
            channel = order.channel,
            status = order.status,
            deadlineText = order.deadlineText,
            budget = order.budget,
            summary = order.summary,
            rawMessage = order.rawMessage,
            photoUrl = order.photoUrl,
            totalAmount = totalAmount,
            createdAt = order.createdAt,
            updatedAt = order.updatedAt,
            client = ClientReadResponse(
                id = clientId,
                name = client.name,
                phone = client.phone,
                contactHandle = client.contactHandle,
            ),
            items = items.map { item ->
                OrderItemReadResponse(
                    id = requireNotNull(item.id) { "Persisted order item must have an ID" },
                    size = item.size,
                    peopleCount = item.peopleCount,
                    hasPets = item.hasPets,
                    hasFrame = item.hasFrame,
                    isGift = item.isGift,
                    description = item.description,
                    price = item.price,
                )
            },
            statusHistory = history.map { entry ->
                StatusHistoryReadResponse(
                    id = requireNotNull(entry.id) { "Persisted history entry must have an ID" },
                    fromStatus = entry.fromStatus,
                    toStatus = entry.toStatus,
                    comment = entry.comment,
                    changedAt = entry.changedAt,
                )
            },
        )
    }

    companion object {
        private const val INITIAL_HISTORY_COMMENT = "Заказ создан"
    }
}
