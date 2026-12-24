package com.aura.crm.seed

import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.random.Random

@Component
class DemoDataSeeder(
    private val jdbcTemplate: JdbcTemplate,
) {
    private val logger = LoggerFactory.getLogger(DemoDataSeeder::class.java)

    @Transactional
    fun seedIfEmpty(): Boolean {
        val existingCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Long::class.java) ?: 0L
        if (existingCount > 0L) {
            logger.info("Skipping demo seed: orders table already contains {} rows", existingCount)
            return false
        }

        val random = Random(SEED)
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS)

        val clients = insertClients(random, now)
        val orders = DemoSeedDataFactory.buildOrders(random, now, clients)
        orders.forEach(::insertOrder)
        syncOrderSequence()

        logger.info(
            "Seeded {} clients and {} orders (including demo order #{})",
            clients.total,
            orders.size,
            DemoSeedDataFactory.CONTROL_ORDER_ID,
        )
        return true
    }

    private fun insertClients(random: Random, now: Instant): SeededClientIds {
        val regularIds = DemoSeedDataFactory.buildRegularClients(random, now).map(::insertClient)
        val anonymousIds = DemoSeedDataFactory.buildAnonymousClients(random, now).map(::insertClient)
        val elenaId = insertClient(DemoSeedDataFactory.buildElenaClient(now))
        return SeededClientIds(regularIds = regularIds, anonymousIds = anonymousIds, elenaId = elenaId)
    }

    private fun insertClient(spec: SeedClientSpec): Int =
        requireNotNull(
            jdbcTemplate.queryForObject(
                """
                INSERT INTO clients (name, phone, contact_handle, created_at)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """.trimIndent(),
                Int::class.java,
                spec.name,
                spec.phone,
                spec.contactHandle,
                Timestamp.from(spec.createdAt),
            ),
        ) { "Inserted client did not return an ID" }

    private fun insertOrder(spec: SeedOrderSpec) {
        jdbcTemplate.update(
            """
            INSERT INTO orders (
                id, client_id, channel, status, deadline_text,
                budget, summary, raw_message, photo_url, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            spec.id,
            spec.clientId,
            spec.channel.value,
            spec.status.value,
            spec.deadlineText,
            spec.budget,
            spec.summary,
            spec.rawMessage,
            null,
            Timestamp.from(spec.createdAt),
            Timestamp.from(spec.updatedAt),
        )

        spec.items.forEach { item ->
            jdbcTemplate.update(
                """
                INSERT INTO order_items (
                    order_id, size, people_count, has_pets, has_frame, is_gift, description, price
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                spec.id,
                item.size,
                item.peopleCount,
                item.hasPets,
                item.hasFrame,
                item.isGift,
                item.description,
                item.price,
            )
        }

        spec.history.forEach { entry ->
            jdbcTemplate.update(
                """
                INSERT INTO order_status_history (order_id, from_status, to_status, comment, changed_at)
                VALUES (?, ?, ?, ?, ?)
                """.trimIndent(),
                spec.id,
                entry.fromStatus?.value,
                entry.toStatus.value,
                entry.comment,
                Timestamp.from(entry.changedAt),
            )
        }
    }

    private fun syncOrderSequence() {
        jdbcTemplate.execute(
            "SELECT setval(pg_get_serial_sequence('orders', 'id'), COALESCE((SELECT MAX(id) FROM orders), 1000), true)",
        )
    }

    companion object {
        private const val SEED = 42
    }
}
