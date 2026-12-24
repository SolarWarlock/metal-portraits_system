package com.aura.crm.analytics.repository

import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets

@Component
class AnalyticsSqlLoader {

    private val queries: Map<String, String> = loadQueries()

    fun getQuery(name: String): String =
        queries[name] ?: error("Named analytics query '$name' not found in $ANALYTICS_SQL_PATH")

    private fun loadQueries(): Map<String, String> {
        val resource = ClassPathResource(ANALYTICS_SQL_PATH)
        check(resource.exists()) { "Analytics SQL resource '$ANALYTICS_SQL_PATH' does not exist" }

        val content = resource.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        val parsed = parseNamedQueries(content)

        val missing = REQUIRED_QUERIES.filterNot { parsed.containsKey(it) }
        check(missing.isEmpty()) {
            "Missing required queries in $ANALYTICS_SQL_PATH: ${missing.joinToString(", ")}"
        }
        return parsed
    }

    companion object {
        private const val ANALYTICS_SQL_PATH = "db/analytics.sql"
        private val NAME_MARKER_REGEX = Regex("""^--\s*name:\s*([a-zA-Z0-9_]+)\s*$""")

        const val MONTHLY_REVENUE = "monthly_revenue"
        const val STATUS_FUNNEL = "status_funnel"
        const val CHANNEL_METRICS = "channel_metrics"
        const val AVG_PAYMENT_TO_SHIPPING = "avg_payment_to_shipping"
        const val STUCK_ORDERS = "stuck_orders"

        private val REQUIRED_QUERIES = listOf(
            MONTHLY_REVENUE,
            STATUS_FUNNEL,
            CHANNEL_METRICS,
            AVG_PAYMENT_TO_SHIPPING,
            STUCK_ORDERS,
        )

        internal fun parseNamedQueries(sqlContent: String): Map<String, String> {
            val result = linkedMapOf<String, String>()
            var currentName: String? = null
            val buffer = StringBuilder()

            for (rawLine in sqlContent.lines()) {
                val match = NAME_MARKER_REGEX.matchEntire(rawLine.trim())
                if (match != null) {
                    flushQuery(currentName, buffer, result)
                    currentName = match.groupValues[1]
                    buffer.clear()
                } else if (currentName != null) {
                    buffer.append(rawLine).append('\n')
                }
            }
            flushQuery(currentName, buffer, result)
            return result.toMap()
        }

        private fun flushQuery(
            name: String?,
            buffer: StringBuilder,
            target: MutableMap<String, String>,
        ) {
            if (name != null) {
                val sql = buffer.toString().trim()
                if (sql.isNotEmpty()) {
                    target[name] = sql
                }
            }
        }
    }
}
