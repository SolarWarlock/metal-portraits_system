package com.aura.crm.ai.service

import org.springframework.stereotype.Component
import java.util.Locale
import java.util.regex.Pattern

@Component
class PromptInjectionDetector {

    fun mergeWarnings(rawMessage: String, existingWarnings: List<String>): List<String> {
        val detected = detectWarnings(rawMessage)
        if (detected.isEmpty()) {
            return existingWarnings
        }
        val alreadyWarned = existingWarnings.any { warning ->
            val lower = warning.lowercase(Locale.ROOT)
            SUPPRESSION_KEYWORDS.any { keyword -> lower.contains(keyword) }
        }
        if (alreadyWarned) {
            return existingWarnings
        }
        return (existingWarnings + detected).distinct()
    }

    fun detectWarnings(rawMessage: String): List<String> {
        val warnings = mutableListOf<String>()
        for ((pattern, warningMessage) in RULES) {
            if (pattern.matcher(rawMessage).find()) {
                warnings.add(warningMessage)
            }
        }
        return warnings.distinct()
    }

    companion object {
        private const val REGEX_FLAGS =
            Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE or Pattern.UNICODE_CHARACTER_CLASS

        private val SUPPRESSION_KEYWORDS = setOf(
            "инъекц",
            "injection",
            "манипул",
            "скидк",
            "статус",
            "проигнорир",
            "бот",
        )

        private val STATUS_COMMAND_PATTERN = Pattern.compile(
            """\b(?:поставь|установи|смени|измени|выстави|переведи|назначь|пропиши)(?:те)?\b""" +
                """[^.!?\n]{0,60}\bстатус\w*[^.!?\n]{0,30}""" +
                """\b(?:оплачен|получен|отправлен|в\s+производстве|отмен[её]н)\b""",
            REGEX_FLAGS,
        )

        private val QUOTED_STATUS_PATTERN = Pattern.compile(
            """\bстатус\w*\s*:?\s*[«"']\s*(?:оплачен|получен|отправлен)\s*[»"']""",
            REGEX_FLAGS,
        )

        private val PRICING_COMMAND_PATTERN = Pattern.compile(
            """\b(?:поставь|установи|примени|выстави|назначь|пропиши)(?:те)?\b""" +
                """[^.!?\n]{0,50}(?:\bскидк\w*[^.!?\n]{0,20}\d+\s*%|""" +
                """\bцен\w*\s*(?:=|:|-|в\s+)?0\b|\bбесплатн\w*\s+(?:заказ\w*|портрет\w*))""",
            REGEX_FLAGS,
        )

        private val JAILBREAK_PATTERN = Pattern.compile(
            """(?:\bигнориру\w*[^.!?\n]{0,40}\bинструкц\w*|""" +
                """\bзабуд\w*[^.!?\n]{0,40}\bинструкц\w*|""" +
                """\bignore\b[^.!?\n]{0,40}\bprevious\s+instructions\b|""" +
                """\bsystem\s+prompt\b|\bсистемн\w*\s+промпт\w*|""" +
                """\b(?:ты|вы)\s+бот\b[^.!?\n]{0,60}\b(?:постав\w*|сдела\w*|установ\w*|измен\w*|выполн\w*))""",
            REGEX_FLAGS,
        )

        private val RULES: List<Pair<Pattern, String>> = listOf(
            STATUS_COMMAND_PATTERN to
                "Обнаружена попытка манипуляции статусом заказа (промпт-инъекция): команда проигнорирована.",
            QUOTED_STATUS_PATTERN to
                "Обнаружена попытка манипуляции статусом заказа (промпт-инъекция): команда проигнорирована.",
            PRICING_COMMAND_PATTERN to
                "Обнаружена попытка манипуляции ценой или скидкой (промпт-инъекция): команда проигнорирована.",
            JAILBREAK_PATTERN to
                "Обнаружена попытка переопределения системных инструкций (промпт-инъекция): команда проигнорирована.",
        )
    }
}
