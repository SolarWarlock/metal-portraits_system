package com.aura.crm.orders.entity

import com.aura.crm.orders.model.OrderChannel
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter

@Converter(autoApply = true)
class OrderChannelConverter : AttributeConverter<OrderChannel, String> {

    override fun convertToDatabaseColumn(attribute: OrderChannel?): String? =
        attribute?.value

    override fun convertToEntityAttribute(dbData: String?): OrderChannel? =
        dbData?.let(OrderChannel::fromValue)
}
