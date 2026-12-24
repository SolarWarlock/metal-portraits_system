package com.aura.crm.orders.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

enum class OrderStatus(@get:JsonValue val value: String) {
    NEW("Новая заявка"),
    WAITING_PHOTO("Ждём фото"),
    LAYOUT_APPROVAL("Макет на согласовании"),
    PAID("Оплачен"),
    IN_PRODUCTION("В производстве"),
    SHIPPED("Отправлен"),
    RECEIVED("Получен"),
    CANCELLED("Отменён"),
    ;

    companion object {
        private val byValue: Map<String, OrderStatus> = entries.associateBy { it.value }

        @JvmStatic
        @JsonCreator
        fun fromValue(value: String): OrderStatus =
            byValue[value]
                ?: throw IllegalArgumentException(
                    "Invalid status '$value'. Allowed values: ${entries.joinToString(", ") { it.value }}",
                )
    }
}
