package com.aura.crm.orders.repository

import com.aura.crm.orders.entity.ClientEntity
import org.springframework.data.jpa.repository.JpaRepository

interface ClientRepository : JpaRepository<ClientEntity, Int>
