package com.aura.crm.orders.entity

import com.aura.crm.orders.model.OrderStatus
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter(autoApply = true)
class OrderStatusConverter : AttributeConverter<OrderStatus, String> {

    override fun convertToDatabaseColumn(attribute: OrderStatus?): String? =
        attribute?.value

    override fun convertToEntityAttribute(dbData: String?): OrderStatus? =
        dbData?.let(OrderStatus::fromValue)
}
