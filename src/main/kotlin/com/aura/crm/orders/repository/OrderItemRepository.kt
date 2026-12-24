package com.aura.crm.orders.repository

import com.aura.crm.orders.entity.OrderItemEntity
import org.springframework.data.jpa.repository.JpaRepository

interface OrderItemRepository : JpaRepository<OrderItemEntity, Int> {
    fun findByOrderIdOrderByIdAsc(orderId: Int): List<OrderItemEntity>
}
