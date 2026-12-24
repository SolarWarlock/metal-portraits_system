package com.aura.crm.orders.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "clients")
class ClientEntity(
    @Column(name = "name", length = 255)
    var name: String? = null,

    @Column(name = "phone", length = 50)
    var phone: String? = null,

    @Column(name = "contact_handle", length = 100)
    var contactHandle: String? = null,

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Int? = null
        protected set

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ClientEntity) return false
        return id != null && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    override fun toString(): String = "ClientEntity(id=$id, name=$name)"
}
