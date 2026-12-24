package com.aura.crm.common

import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.exc.InvalidFormatException
import com.fasterxml.jackson.databind.exc.MismatchedInputException
import com.fasterxml.jackson.databind.exc.ValueInstantiationException
import jakarta.validation.ConstraintViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.util.Locale

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException::class)
    fun handleNotFound(ex: ResourceNotFoundException): ResponseEntity<ErrorDetailResponse> =
        ResponseEntity
            .status(HttpStatus.NOT_FOUND)
            .body(ErrorDetailResponse(detail = ex.message ?: "Resource not found"))

    @ExceptionHandler(ServiceUnavailableException::class)
    fun handleServiceUnavailable(ex: ServiceUnavailableException): ResponseEntity<ErrorDetailResponse> =
        ResponseEntity
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(ErrorDetailResponse(detail = ex.message ?: "Service unavailable"))

    @ExceptionHandler(BadGatewayException::class)
    fun handleBadGateway(ex: BadGatewayException): ResponseEntity<ErrorDetailResponse> =
        ResponseEntity
            .status(HttpStatus.BAD_GATEWAY)
            .body(ErrorDetailResponse(detail = ex.message ?: "Bad gateway"))

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
    ): ResponseEntity<ValidationErrorResponse> {
        val fieldErrors = ex.bindingResult.fieldErrors.map { error ->
            ValidationErrorItem(
                loc = listOf("body") + ValidationPathFormatter.splitFieldPath(error.field),
                msg = error.defaultMessage ?: "Invalid value",
                type = error.code?.let(ValidationPathFormatter::toSnakeCase) ?: "value_error",
            )
        }
        val globalErrors = ex.bindingResult.globalErrors.map { error ->
            ValidationErrorItem(
                loc = listOf("body"),
                msg = error.defaultMessage ?: "Invalid request body",
                type = error.code?.let(ValidationPathFormatter::toSnakeCase) ?: "value_error",
            )
        }
        return unprocessable(fieldErrors + globalErrors)
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleHandlerMethodValidation(
        ex: HandlerMethodValidationException,
    ): ResponseEntity<ValidationErrorResponse> {
        val errors = ex.parameterValidationResults.flatMap { result ->
            val paramName = result.methodParameter.parameterName ?: "param"
            val location = if (result.methodParameter.hasParameterAnnotation(PathVariable::class.java)) {
                "path"
            } else {
                "query"
            }
            result.resolvableErrors.map { resolvable ->
                ValidationErrorItem(
                    loc = listOf(location, ValidationPathFormatter.toSnakeCase(paramName)),
                    msg = resolvable.defaultMessage ?: "Invalid value",
                    type = "value_error",
                )
            }
        }
        val fallback =
            listOf(ValidationErrorItem(loc = listOf("body"), msg = "Validation failed", type = "value_error"))
        return unprocessable(errors.ifEmpty { fallback })
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(
        ex: ConstraintViolationException,
    ): ResponseEntity<ValidationErrorResponse> {
        val errors = ex.constraintViolations.map { violation ->
            val pathParts = violation.propertyPath.toString()
                .split(".")
                .filter { it.isNotBlank() }
                .map(ValidationPathFormatter::toSnakeCase)
            ValidationErrorItem(
                loc = listOf("query") + pathParts,
                msg = violation.message ?: "Invalid value",
                type = "value_error",
            )
        }
        val fallback =
            listOf(ValidationErrorItem(loc = listOf("body"), msg = "Validation failed", type = "value_error"))
        return unprocessable(errors.ifEmpty { fallback })
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleHttpMessageNotReadable(
        ex: HttpMessageNotReadableException,
    ): ResponseEntity<ValidationErrorResponse> {
        val item = when (val cause = ex.cause) {
            is ValueInstantiationException -> ValidationPathFormatter.fromMappingException(
                cause = cause,
                message = cause.cause?.message ?: cause.originalMessage ?: "Invalid value",
                type = "value_error",
            )
            is InvalidFormatException -> ValidationPathFormatter.fromMappingException(
                cause = cause,
                message = "Invalid value '${cause.value}'",
                type = "value_error",
            )
            is MismatchedInputException -> ValidationPathFormatter.fromMappingException(
                cause = cause,
                message = cause.originalMessage ?: "Invalid or missing field",
                type = "type_error",
            )
            else -> ValidationErrorItem(
                loc = listOf("body"),
                msg = "Malformed JSON request",
                type = "json_invalid",
            )
        }
        return unprocessable(listOf(item))
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(
        ex: MethodArgumentTypeMismatchException,
    ): ResponseEntity<ValidationErrorResponse> {
        val source = if (ex.parameter.hasParameterAnnotation(PathVariable::class.java)) {
            "path"
        } else {
            "query"
        }
        val rootMessage = ex.mostSpecificCause.message
        val message = if (!rootMessage.isNullOrBlank()) {
            rootMessage
        } else {
            "Invalid value '${ex.value}' for parameter '${ex.name}'"
        }
        return unprocessable(
            listOf(
                ValidationErrorItem(
                    loc = listOf(source, ValidationPathFormatter.toSnakeCase(ex.name)),
                    msg = message,
                    type = "value_error",
                ),
            ),
        )
    }

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingRequestParam(
        ex: MissingServletRequestParameterException,
    ): ResponseEntity<ValidationErrorResponse> =
        unprocessable(
            listOf(
                ValidationErrorItem(
                    loc = listOf("query", ValidationPathFormatter.toSnakeCase(ex.parameterName)),
                    msg = "Field required",
                    type = "missing",
                ),
            ),
        )

    private fun unprocessable(items: List<ValidationErrorItem>): ResponseEntity<ValidationErrorResponse> =
        ResponseEntity
            .status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(ValidationErrorResponse(detail = items))
}

private object ValidationPathFormatter {
    private val INDEXED_SEGMENT_REGEX = Regex("^(.+)\\[(\\d+)]$")
    private val CAMEL_CASE_REGEX = Regex("([a-z0-9])([A-Z])")

    fun fromMappingException(
        cause: JsonMappingException,
        message: String,
        type: String,
    ): ValidationErrorItem {
        val pathSegments = cause.path.mapNotNull { ref ->
            when {
                ref.fieldName != null -> toSnakeCase(ref.fieldName)
                ref.index >= 0 -> ref.index
                else -> null
            }
        }
        return ValidationErrorItem(
            loc = listOf("body") + pathSegments,
            msg = message,
            type = type,
        )
    }

    fun splitFieldPath(fieldPath: String): List<Any> {
        val result = mutableListOf<Any>()
        for (segment in fieldPath.split(".")) {
            val match = INDEXED_SEGMENT_REGEX.matchEntire(segment)
            if (match != null) {
                result.add(toSnakeCase(match.groupValues[1]))
                result.add(match.groupValues[2].toInt())
            } else {
                result.add(toSnakeCase(segment))
            }
        }
        return result
    }

    fun toSnakeCase(input: String): String =
        CAMEL_CASE_REGEX
            .replace(input, "$1_$2")
            .lowercase(Locale.ROOT)
}
