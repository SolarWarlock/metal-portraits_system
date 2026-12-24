package com.aura.crm.common

data class ErrorDetailResponse(
    val detail: String,
)

data class ValidationErrorItem(
    val loc: List<Any>,
    val msg: String,
    val type: String,
)

data class ValidationErrorResponse(
    val detail: List<ValidationErrorItem>,
)
