package com.aura.crm.ai

import com.aura.crm.ai.dto.AiIntent
import com.aura.crm.ai.service.AiOutputParser
import com.aura.crm.common.BadGatewayException
import com.fasterxml.jackson.databind.ObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class AiOutputParserTest {

    private val parser = AiOutputParser(ObjectMapper())

    @Test
    fun `strips markdown code fences, coerces nulls, drops status and discount, and normalizes fields`() {
        val raw = """
            ```json
            {
              "intent": "new_order",
              "status": "Оплачен",
              "discount": 90,
              "summary": "Портрет в подарок",
              "client": {
                "name": "Анна",
                "phone": null,
                "contact_handle": "@Telegram"
              },
              "items": [
                {
                  "size": "30 на 40 см",
                  "people_count": 2,
                  "has_pets": null,
                  "has_frame": true,
                  "is_gift": null,
                  "price": null,
                  "status": "Отправлен",
                  "discount": 50
                },
                {
                  "size": "20 × 30",
                  "people_count": 1,
                  "has_pets": true,
                  "has_frame": false,
                  "is_gift": true
                }
              ],
              "budget": 15000,
              "missing_info": null,
              "questions_for_client": null,
              "warnings": null
            }
            ```
        """.trimIndent()

        val parsed = parser.parseAndNormalize(raw)

        assertThat(parsed.intent).isEqualTo(AiIntent.NEW_ORDER)
        assertThat(parsed.client.name).isEqualTo("Анна")
        assertThat(parsed.client.contactHandle).isNull()
        assertThat(parsed.items).hasSize(2)
        assertThat(parsed.items[0].size).isEqualTo("30x40")
        assertThat(parsed.items[0].hasPets).isFalse()
        assertThat(parsed.items[0].hasFrame).isTrue()
        assertThat(parsed.items[0].isGift).isFalse()
        assertThat(parsed.items[1].size).isEqualTo("20x30")
        assertThat(parsed.missingInfo).isEmpty()
        assertThat(parsed.questionsForClient).isEmpty()
        assertThat(parsed.warnings).isEmpty()
        assertThat(parsed.budget).isEqualByComparingTo("15000")
    }

    @Test
    fun `falls back to brace slicing when LLM surrounds JSON with prose and coerces null client and items`() {
        val raw = """
            Вот результат разбора:
            {"intent": "price_question", "client": null, "items": null, "questions_for_client": ["Какой размер?"]}
            Спасибо!
        """.trimIndent()

        val parsed = parser.parseAndNormalize(raw)

        assertThat(parsed.intent).isEqualTo(AiIntent.PRICE_QUESTION)
        assertThat(parsed.client.name).isNull()
        assertThat(parsed.items).isEmpty()
        assertThat(parsed.questionsForClient).containsExactly("Какой размер?")
    }

    @Test
    fun `normalizes sizes and cleans noisy contact handles accurately`() {
        assertThat(AiOutputParser.normalizeSize("30 на 40 см")).isEqualTo("30x40")
        assertThat(AiOutputParser.normalizeSize("20 × 30")).isEqualTo("20x30")
        assertThat(AiOutputParser.normalizeSize("40Х60")).isEqualTo("40x60")
        assertThat(AiOutputParser.normalizeSize("50*70 см")).isEqualTo("50x70")
        assertThat(AiOutputParser.normalizeSize("   ")).isNull()

        val noisy = listOf(
            "Telegram",
            "@telegram",
            "WhatsApp",
            "VK",
            "сайт",
            "site",
            "tg",
            "телеграм",
            "вк",
            "ватсап",
            "вотсап",
        )
        noisy.forEach { handle ->
            assertThat(AiOutputParser.cleanContactHandle(handle)).isNull()
        }
        assertThat(AiOutputParser.cleanContactHandle("  @elena_portrait  ")).isEqualTo("@elena_portrait")
    }

    @Test
    fun `rejects invalid JSON, non-object root, bad intent, and negative numeric fields with 502`() {
        assertThatThrownBy { parser.parseAndNormalize("   ") }.isInstanceOf(BadGatewayException::class.java)
        assertThatThrownBy { parser.parseAndNormalize("[1, 2, 3]") }.isInstanceOf(BadGatewayException::class.java)
        assertThatThrownBy { parser.parseAndNormalize("""{"intent": "unknown"}""") }
            .isInstanceOf(BadGatewayException::class.java)
        assertThatThrownBy { parser.parseAndNormalize("""{"intent": "new_order", "budget": -100}""") }
            .isInstanceOf(BadGatewayException::class.java)
        assertThatThrownBy { parser.parseAndNormalize("""{"intent": "new_order", "items": [{"price": -1}]}""") }
            .isInstanceOf(BadGatewayException::class.java)
        assertThatThrownBy { parser.parseAndNormalize("""{"intent": "new_order", "items": [{"people_count": -2}]}""") }
            .isInstanceOf(BadGatewayException::class.java)
    }
}
