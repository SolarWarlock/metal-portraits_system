package com.aura.crm.config

import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import org.springframework.context.annotation.Configuration
import org.springframework.core.convert.converter.Converter
import org.springframework.format.FormatterRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebMvcConvertersConfig : WebMvcConfigurer {

    override fun addFormatters(registry: FormatterRegistry) {
        registry.addConverter(StringToOrderChannelConverter())
        registry.addConverter(StringToOrderStatusConverter())
    }

    private class StringToOrderChannelConverter : Converter<String, OrderChannel> {
        override fun convert(source: String): OrderChannel = OrderChannel.fromValue(source)
    }

    private class StringToOrderStatusConverter : Converter<String, OrderStatus> {
        override fun convert(source: String): OrderStatus = OrderStatus.fromValue(source)
    }
}
