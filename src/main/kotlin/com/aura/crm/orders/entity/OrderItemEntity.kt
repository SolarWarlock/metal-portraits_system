package com.aura.crm.orders.entity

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

@Entity
@Table(name = "order_items")
class OrderItemEntity(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    var order: OrderEntity,

    @Column(name = "size", length = 50)
    var size: String? = null,

    @Column(name = "people_count")
    var peopleCount: Int? = null,

    @Column(name = "has_pets", nullable = false)
    var hasPets: Boolean = false,

    @Column(name = "has_frame", nullable = false)
    var hasFrame: Boolean = false,

    @Column(name = "is_gift", nullable = false)
    var isGift: Boolean = false,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Int? = null
        protected set

    @Column(name = "description", columnDefinition = "text")
    var description: String? = null

    @Column(name = "price", precision = 12, scale = 2)
    var price: BigDecimal? = null

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OrderItemEntity) return false
        return id != null && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    override fun toString(): String = "OrderItemEntity(id=$id, size=$size, price=$price)"
}
