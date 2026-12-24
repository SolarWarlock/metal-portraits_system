package com.aura.crm.orders.repository

import com.aura.crm.orders.entity.OrderEntity
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface OrderRepository : JpaRepository<OrderEntity, Int> {

    @EntityGraph(attributePaths = ["client"])
    fun findWithClientById(id: Int): OrderEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OrderEntity o WHERE o.id = :id")
    fun findByIdForUpdate(@Param("id") id: Int): OrderEntity?
}
