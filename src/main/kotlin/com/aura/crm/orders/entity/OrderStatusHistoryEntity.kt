package com.aura.crm.orders.entity

import com.aura.crm.orders.model.OrderStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "order_status_history")
class OrderStatusHistoryEntity(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    var order: OrderEntity,

    @Column(name = "from_status", length = 30)
    var fromStatus: OrderStatus? = null,

    @Column(name = "to_status", nullable = false, length = 30)
    var toStatus: OrderStatus,

    @Column(name = "comment", columnDefinition = "text")
    var comment: String? = null,

    @Column(name = "changed_at", nullable = false)
    var changedAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Int? = null
        protected set

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrderStatusHistoryEntity) return false
        return id != null && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    override fun toString(): String =
        "OrderStatusHistoryEntity(id=$id, fromStatus=$fromStatus, toStatus=$toStatus)"
}
