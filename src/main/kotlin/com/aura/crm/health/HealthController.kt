package com.aura.crm.health

import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

data class HealthResponse(
    val status: String,
    val db: String,
)

@RestController
@RequestMapping("/api/health")
class HealthController(
    private val jdbcTemplate: JdbcTemplate,
) {
    private val logger = LoggerFactory.getLogger(HealthController::class.java)

    @GetMapping
    fun health(): ResponseEntity<HealthResponse> =
        try {
            jdbcTemplate.queryForObject("SELECT 1", Int::class.java)
            ResponseEntity.ok(HealthResponse(status = "ok", db = "connected"))
        } catch (ex: DataAccessException) {
            logger.warn("Database healthcheck failed", ex)
            ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(HealthResponse(status = "error", db = "disconnected"))
        }
}
