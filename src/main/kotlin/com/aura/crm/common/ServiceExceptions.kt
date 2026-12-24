package com.aura.crm.common

class ServiceUnavailableException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class BadGatewayException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
