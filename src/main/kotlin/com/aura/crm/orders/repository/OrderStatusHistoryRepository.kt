package com.aura.crm.orders.repository

import com.aura.crm.orders.entity.OrderStatusHistoryEntity
import org.springframework.data.jpa.repository.JpaRepository

interface OrderStatusHistoryRepository : JpaRepository<OrderStatusHistoryEntity, Int> {
    fun findByOrderIdOrderByChangedAtAscIdAsc(orderId: Int): List<OrderStatusHistoryEntity>
}
