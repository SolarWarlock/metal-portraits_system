package com.aura.crm.orders.entity

import com.aura.crm.orders.model.OrderChannel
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
import java.math.BigDecimal
import java.time.Instant

@Entity
@Table(name = "orders")
class OrderEntity(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: ClientEntity,

    @Column(name = "channel", nullable = false, length = 20)
    var channel: OrderChannel,

    @Column(name = "status", nullable = false, length = 30)
    var status: OrderStatus = OrderStatus.NEW,

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Int? = null
        protected set

    @Column(name = "deadline_text", length = 100)
    var deadlineText: String? = null

    @Column(name = "budget", precision = 12, scale = 2)
    var budget: BigDecimal? = null

    @Column(name = "summary", columnDefinition = "text")
    var summary: String? = null

    @Column(name = "raw_message", columnDefinition = "text")
    var rawMessage: String? = null

    @Column(name = "photo_url", columnDefinition = "text")
    var photoUrl: String? = null

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrderEntity) return false
        return id != null && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    override fun toString(): String = "OrderEntity(id=$id, channel=$channel, status=$status)"
}
