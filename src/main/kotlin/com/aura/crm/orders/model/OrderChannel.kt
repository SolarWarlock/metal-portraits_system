package com.aura.crm.orders.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

enum class OrderChannel(@get:JsonValue val value: String) {
    TELEGRAM("Telegram"),
    WHATSAPP("WhatsApp"),
    WEBSITE("сайт"),
    VK("VK"),
    ;

    companion object {
        private val byValue: Map<String, OrderChannel> = entries.associateBy { it.value }

        @JvmStatic
        @JsonCreator
        fun fromValue(value: String): OrderChannel =
            byValue[value]
                ?: throw IllegalArgumentException(
                    "Invalid channel '$value'. Allowed values: ${entries.joinToString(", ") { it.value }}",
                )
    }
}
