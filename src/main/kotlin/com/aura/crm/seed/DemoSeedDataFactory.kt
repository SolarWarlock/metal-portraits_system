package com.aura.crm.seed

import com.aura.crm.orders.model.OrderChannel
import com.aura.crm.orders.model.OrderStatus
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.random.Random

internal data class SeedClientSpec(
    val name: String?,
    val phone: String?,
    val contactHandle: String?,
    val createdAt: Instant,
)

internal data class SeedOrderItemSpec(
    val size: String?,
    val peopleCount: Int?,
    val hasPets: Boolean,
    val hasFrame: Boolean,
    val isGift: Boolean,
    val description: String?,
    val price: BigDecimal?,
)

internal data class SeedHistorySpec(
    val fromStatus: OrderStatus?,
    val toStatus: OrderStatus,
    val comment: String?,
    val changedAt: Instant,
)

internal data class SeedOrderSpec(
    val id: Int,
    val clientId: Int,
    val channel: OrderChannel,
    val status: OrderStatus,
    val deadlineText: String?,
    val budget: BigDecimal?,
    val summary: String?,
    val rawMessage: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val items: List<SeedOrderItemSpec>,
    val history: List<SeedHistorySpec>,
)

internal data class SeededClientIds(
    val regularIds: List<Int>,
    val anonymousIds: List<Int>,
    val elenaId: Int,
) {
    val total: Int get() = regularIds.size + anonymousIds.size + 1
}

internal object DemoSeedDataFactory {
    const val FIRST_ORDER_ID = 1001
    const val TOTAL_ORDERS = 200
    const val CONTROL_ORDER_ID = 1043
    private const val REGULAR_CLIENT_COUNT = 146
    private const val ANONYMOUS_CLIENT_COUNT = 4
    private const val EMPTY_DRAFT_COUNT = 10
    private const val EXTRA_STUCK_COUNT = 14
    private const val MAX_HISTORY_DAYS = 180L

    private val ACTIVE_STATUSES = listOf(
        OrderStatus.NEW,
        OrderStatus.WAITING_PHOTO,
        OrderStatus.LAYOUT_APPROVAL,
        OrderStatus.PAID,
        OrderStatus.IN_PRODUCTION,
        OrderStatus.SHIPPED,
    )

    private val FIRST_NAMES = listOf(
        "Алексей", "Анна", "Дмитрий", "Мария", "Иван", "Ольга",
        "Сергей", "Наталья", "Андрей", "Екатерина", "Максим", "Татьяна",
    )

    private val LAST_NAMES = listOf(
        "Иванов", "Смирнова", "Кузнецов", "Попова", "Соколов",
        "Лебедева", "Козлов", "Новикова", "Морозов", "Петрова",
    )

    private val DEADLINES = listOf(
        "к выходным",
        "через неделю",
        "до 15 числа",
        "ко дню рождения",
        "срочно за 3 дня",
    )

    fun buildRegularClients(random: Random, now: Instant): List<SeedClientSpec> =
        (1..REGULAR_CLIENT_COUNT).map { index ->
            val firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.size)]
            val lastName = LAST_NAMES[random.nextInt(LAST_NAMES.size)]
            val op = 900 + random.nextInt(99)
            val p1 = 100 + random.nextInt(900)
            val p2 = 10 + random.nextInt(90)
            val p3 = 10 + random.nextInt(90)
            SeedClientSpec(
                name = "$firstName $lastName",
                phone = "+7 $op $p1-$p2-$p3",
                contactHandle = "@client_${index}_${firstName.lowercase(Locale.ROOT).take(3)}",
                createdAt = now.minus(random.nextLong(1, MAX_HISTORY_DAYS), ChronoUnit.DAYS),
            )
        }

    fun buildAnonymousClients(random: Random, now: Instant): List<SeedClientSpec> =
        (1..ANONYMOUS_CLIENT_COUNT).map {
            SeedClientSpec(
                name = null,
                phone = null,
                contactHandle = null,
                createdAt = now.minus(random.nextLong(1, 30), ChronoUnit.DAYS),
            )
        }

    fun buildElenaClient(now: Instant): SeedClientSpec =
        SeedClientSpec(
            name = "Елена",
            phone = "+7 900 123-45-67",
            contactHandle = "@elena_portrait",
            createdAt = now.minus(30, ChronoUnit.DAYS),
        )

    fun buildOrders(random: Random, now: Instant, clients: SeededClientIds): List<SeedOrderSpec> {
        val lastOrderId = FIRST_ORDER_ID + TOTAL_ORDERS - 1
        return (FIRST_ORDER_ID..lastOrderId).map { orderId ->
            when {
                orderId == CONTROL_ORDER_ID -> buildControlOrder(now, clients.elenaId)
                orderId < FIRST_ORDER_ID + EMPTY_DRAFT_COUNT -> buildEmptyDraftOrder(orderId, random, now, clients)
                orderId < FIRST_ORDER_ID + EMPTY_DRAFT_COUNT + EXTRA_STUCK_COUNT ->
                    buildStuckOrder(orderId, random, now, clients)
                else -> buildRegularOrder(orderId, random, now, clients)
            }
        }
    }

    private fun buildControlOrder(now: Instant, elenaId: Int): SeedOrderSpec {
        val history = listOf(
            SeedHistorySpec(null, OrderStatus.NEW, "Заказ создан", now.minus(25, ChronoUnit.DAYS)),
            SeedHistorySpec(
                OrderStatus.NEW,
                OrderStatus.WAITING_PHOTO,
                "Запрошены фото",
                now.minus(24, ChronoUnit.DAYS)
            ),
            SeedHistorySpec(
                OrderStatus.WAITING_PHOTO,
                OrderStatus.LAYOUT_APPROVAL,
                "Макет отправлен клиенту",
                now.minus(23, ChronoUnit.DAYS),
            ),
            SeedHistorySpec(
                OrderStatus.LAYOUT_APPROVAL,
                OrderStatus.PAID,
                "Оплата подтверждена",
                now.minus(22, ChronoUnit.DAYS)
            ),
            SeedHistorySpec(
                OrderStatus.PAID,
                OrderStatus.IN_PRODUCTION,
                "Передан в производство",
                now.minus(21, ChronoUnit.DAYS),
            ),
        )
        return SeedOrderSpec(
            id = CONTROL_ORDER_ID,
            clientId = elenaId,
            channel = OrderChannel.TELEGRAM,
            status = OrderStatus.IN_PRODUCTION,
            deadlineText = null,
            budget = BigDecimal("10000.00"),
            summary = "Металлический портрет 30x40 в подарок",
            rawMessage = "Здравствуйте! Нужен парный портрет на металле 30x40 в рамке в подарок, бюджет 10000.",
            createdAt = history.first().changedAt,
            updatedAt = history.last().changedAt,
            items = listOf(
                SeedOrderItemSpec(
                    size = "30x40",
                    peopleCount = 2,
                    hasPets = false,
                    hasFrame = true,
                    isGift = true,
                    description = "Парный портрет на металле",
                    price = BigDecimal("8500.00"),
                ),
            ),
            history = history,
        )
    }

    private fun buildEmptyDraftOrder(
        orderId: Int,
        random: Random,
        now: Instant,
        clients: SeededClientIds,
    ): SeedOrderSpec {
        val draftIndex = orderId - FIRST_ORDER_ID
        val clientId = if (draftIndex < clients.anonymousIds.size) {
            clients.anonymousIds[draftIndex]
        } else {
            clients.regularIds[random.nextInt(clients.regularIds.size)]
        }
        val channel = OrderChannel.entries[draftIndex % OrderChannel.entries.size]
        val targetStatus = if (draftIndex % 2 == 0) OrderStatus.NEW else OrderStatus.WAITING_PHOTO
        val createdAt = now.minus(random.nextLong(1, 4), ChronoUnit.DAYS)
        val path = SeedTimelineHelper.buildStatusPath(targetStatus, random)
        val history = SeedTimelineHelper.buildHistory(path, createdAt, now, random, pinEnd = false)

        return SeedOrderSpec(
            id = orderId,
            clientId = clientId,
            channel = channel,
            status = targetStatus,
            deadlineText = if (draftIndex % 3 == 0) "до конца месяца" else null,
            budget = null,
            summary = "Черновик заявки #$orderId",
            rawMessage = "Уточните, пожалуйста, стоимость портрета на металле",
            createdAt = history.first().changedAt,
            updatedAt = history.last().changedAt,
            items = emptyList(),
            history = history,
        )
    }

    private fun buildStuckOrder(
        orderId: Int,
        random: Random,
        now: Instant,
        clients: SeededClientIds,
    ): SeedOrderSpec {
        val stuckIndex = orderId - (FIRST_ORDER_ID + EMPTY_DRAFT_COUNT)
        val clientId = clients.regularIds[random.nextInt(clients.regularIds.size)]
        val channel = OrderChannel.entries[stuckIndex % OrderChannel.entries.size]
        val targetStatus = ACTIVE_STATUSES[stuckIndex % ACTIVE_STATUSES.size]
        val path = SeedTimelineHelper.buildStatusPath(targetStatus, random)

        val stuckDaysAgo = random.nextLong(7, 26)
        val lastChange = now.minus(stuckDaysAgo, ChronoUnit.DAYS)
        val createdAt = lastChange.minus(path.size.toLong() + random.nextLong(1, 4), ChronoUnit.DAYS)
        val history = SeedTimelineHelper.buildHistory(path, createdAt, lastChange, random, pinEnd = true)
        val item = SeedTimelineHelper.generateItemSpec(random)
        val itemPrice = item.price ?: BigDecimal.ZERO

        return SeedOrderSpec(
            id = orderId,
            clientId = clientId,
            channel = channel,
            status = targetStatus,
            deadlineText = DEADLINES[random.nextInt(DEADLINES.size)],
            budget = itemPrice.add(BigDecimal("1500.00")),
            summary = "Портрет на металле ${item.size}",
            rawMessage = null,
            createdAt = history.first().changedAt,
            updatedAt = history.last().changedAt,
            items = listOf(item),
            history = history,
        )
    }

    private fun buildRegularOrder(
        orderId: Int,
        random: Random,
        now: Instant,
        clients: SeededClientIds,
    ): SeedOrderSpec {
        val clientId = clients.regularIds[random.nextInt(clients.regularIds.size)]
        val channel = SeedTimelineHelper.pickChannel(random)
        val targetStatus = SeedTimelineHelper.pickStatus(random)
        val path = SeedTimelineHelper.buildStatusPath(targetStatus, random)

        val isTerminal = targetStatus == OrderStatus.RECEIVED || targetStatus == OrderStatus.CANCELLED
        val createdAt = if (isTerminal) {
            now.minus(random.nextLong(10, MAX_HISTORY_DAYS), ChronoUnit.DAYS)
        } else {
            now.minus(random.nextLong(1, 4), ChronoUnit.DAYS)
        }
        val history = SeedTimelineHelper.buildHistory(path, createdAt, now, random, pinEnd = false)
        val itemsCount = if (random.nextInt(100) < 25) 2 else 1
        val items = List(itemsCount) { SeedTimelineHelper.generateItemSpec(random) }
        val total = items.mapNotNull { it.price }.fold(BigDecimal.ZERO, BigDecimal::add)

        return SeedOrderSpec(
            id = orderId,
            clientId = clientId,
            channel = channel,
            status = targetStatus,
            deadlineText = if (random.nextBoolean()) DEADLINES[random.nextInt(DEADLINES.size)] else null,
            budget = total.add(BigDecimal("1000.00")),
            summary = "Металлический портрет ${items.first().size}",
            rawMessage = null,
            createdAt = history.first().changedAt,
            updatedAt = history.last().changedAt,
            items = items,
            history = history,
        )
    }
}

private object SeedTimelineHelper {
    private val MAIN_FUNNEL = listOf(
        OrderStatus.NEW,
        OrderStatus.WAITING_PHOTO,
        OrderStatus.LAYOUT_APPROVAL,
        OrderStatus.PAID,
        OrderStatus.IN_PRODUCTION,
        OrderStatus.SHIPPED,
        OrderStatus.RECEIVED,
    )

    private val SIZES_AND_PRICES = listOf(
        "20x30" to 4500,
        "30x40" to 7000,
        "40x60" to 9500,
        "50x70" to 12000,
        "60x80" to 14500,
    )

    fun buildStatusPath(targetStatus: OrderStatus, random: Random): List<OrderStatus> =
        if (targetStatus == OrderStatus.CANCELLED) {
            MAIN_FUNNEL.take(random.nextInt(1, 5)) + OrderStatus.CANCELLED
        } else {
            MAIN_FUNNEL.take(MAIN_FUNNEL.indexOf(targetStatus) + 1)
        }

    fun buildHistory(
        path: List<OrderStatus>,
        start: Instant,
        maxEnd: Instant,
        random: Random,
        pinEnd: Boolean,
    ): List<SeedHistorySpec> {
        val timestamps = buildMonotonicTimestamps(start, path.size, random, maxEnd, pinEnd)
        var previous: OrderStatus? = null
        return path.mapIndexed { idx, status ->
            val comment = if (idx == 0) "Заказ создан" else "Переход в статус «${status.value}»"
            val entry = SeedHistorySpec(previous, status, comment, timestamps[idx])
            previous = status
            entry
        }
    }

    fun pickChannel(random: Random): OrderChannel {
        val roll = random.nextInt(100)
        return when {
            roll < 40 -> OrderChannel.TELEGRAM
            roll < 68 -> OrderChannel.WHATSAPP
            roll < 86 -> OrderChannel.WEBSITE
            else -> OrderChannel.VK
        }
    }

    fun pickStatus(random: Random): OrderStatus {
        val roll = random.nextInt(100)
        return when {
            roll < 42 -> OrderStatus.RECEIVED
            roll < 56 -> OrderStatus.CANCELLED
            roll < 64 -> OrderStatus.SHIPPED
            roll < 72 -> OrderStatus.IN_PRODUCTION
            roll < 80 -> OrderStatus.PAID
            roll < 87 -> OrderStatus.LAYOUT_APPROVAL
            roll < 94 -> OrderStatus.WAITING_PHOTO
            else -> OrderStatus.NEW
        }
    }

    fun generateItemSpec(random: Random): SeedOrderItemSpec {
        val (size, basePrice) = SIZES_AND_PRICES[random.nextInt(SIZES_AND_PRICES.size)]
        val peopleCount = random.nextInt(1, 5)
        val hasPets = random.nextInt(100) < 25
        val hasFrame = random.nextInt(100) < 60
        val isGift = random.nextInt(100) < 40
        val extra = (if (hasFrame) 1500 else 0) + (if (hasPets) 800 else 0)
        return SeedOrderItemSpec(
            size = size,
            peopleCount = peopleCount,
            hasPets = hasPets,
            hasFrame = hasFrame,
            isGift = isGift,
            description = "Портрет $size ($peopleCount чел.)",
            price = BigDecimal.valueOf((basePrice + extra).toLong()).setScale(2),
        )
    }

    private fun buildMonotonicTimestamps(
        start: Instant,
        count: Int,
        random: Random,
        maxEnd: Instant,
        pinEnd: Boolean,
    ): List<Instant> {
        if (count <= 1) {
            return listOf(if (pinEnd) maxEnd else start)
        }
        val totalSeconds = ChronoUnit.SECONDS.between(start, maxEnd).coerceAtLeast(count.toLong())
        val stepSeconds = (totalSeconds / count).coerceAtLeast(1L)
        val result = mutableListOf<Instant>()
        var current = start
        for (idx in 0 until count) {
            current = nextTimestamp(idx, count, current, stepSeconds, maxEnd, pinEnd, random)
            result.add(current)
        }
        return result
    }

    @Suppress("LongParameterList")
    private fun nextTimestamp(
        index: Int,
        count: Int,
        current: Instant,
        stepSeconds: Long,
        maxEnd: Instant,
        pinEnd: Boolean,
        random: Random,
    ): Instant = when {
        index == 0 -> current
        index == count - 1 && pinEnd -> maxEnd
        else -> {
            val delta = random.nextLong(1, (stepSeconds + 1).coerceAtLeast(2L))
            val candidate = current.plusSeconds(delta)
            if (candidate.isAfter(maxEnd)) maxEnd else candidate
        }
    }
}
