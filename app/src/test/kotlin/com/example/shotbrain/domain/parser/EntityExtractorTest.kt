package com.example.shotbrain.domain.parser

import com.example.shotbrain.domain.model.ExtractedItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntityExtractorTest {

    @Test
    fun extractsWifiFromQrAndText() {
        val qrItems = EntityExtractor.extract(
            screenshotId = 1L,
            ocrText = "",
            qrPayload = "WIFI:T:WPA;S:DomRu\\;5G;P:94kT-71pM;;",
        )
        val wifiQr = qrItems.firstOrNull { it.type == ExtractedItemType.WIFI_PASSWORD }
        assertNotNull(wifiQr)
        assertEquals("94kT-71pM", wifiQr?.value)
        assertEquals("DomRu;5G", wifiQr?.secondaryValue)

        val textItems = EntityExtractor.extract(
            screenshotId = 2L,
            ocrText = "Настройки Wi-Fi\nСеть: Kitchen-5G\nПароль от роутера: Qwerty99!",
        )
        val wifiText = textItems.firstOrNull { it.type == ExtractedItemType.WIFI_PASSWORD }
        assertNotNull(wifiText)
        assertEquals("Qwerty99!", wifiText?.value)
        assertEquals("Kitchen-5G", wifiText?.secondaryValue)
    }

    @Test
    fun extractsIntercomOtpPhoneAddressAndIgnoresYears() {
        val text = """
            ул. Покровка, 19, подъезд 3
            Код домофона: #4829*
            Код подтверждения: 618 492
            Звони: 8 (916) 402-18-90
            Обновлено в 2026 году
        """.trimIndent()

        val items = EntityExtractor.extract(screenshotId = 3L, ocrText = text, referenceYear = 2026)

        assertTrue(items.any { it.type == ExtractedItemType.ADDRESS && it.value.contains("Покровка") })
        assertTrue(items.any { it.type == ExtractedItemType.OTP_OR_CODE && it.value == "#4829*" })
        assertTrue(items.any { it.type == ExtractedItemType.OTP_OR_CODE && it.value == "618 492" })
        assertTrue(items.any { it.type == ExtractedItemType.PHONE && it.value == "+79164021890" })
        assertFalse(items.any { it.type == ExtractedItemType.OTP_OR_CODE && it.value == "2026" })
    }

    @Test
    fun extractsReceiptTotalUrlEmailPromoAndDates() {
        val text = """
            Аптека 36.6
            ИТОГО: 990 ₽
            Промокод: VESNA2026
            Билет: отправление 24.12 в 23:55
            Встреча 15 мая в 14:30
            Подробности на https://example.ru/order/42).
            Вопросы: help@example.ru
        """.trimIndent()

        val items = EntityExtractor.extract(screenshotId = 4L, ocrText = text, referenceYear = 2026)

        assertTrue(items.any { it.type == ExtractedItemType.PRICE_TOTAL && it.value == "990 ₽" })
        assertTrue(items.any { it.type == ExtractedItemType.OTP_OR_CODE && it.value == "VESNA2026" })
        assertTrue(items.any { it.type == ExtractedItemType.URL && it.value == "https://example.ru/order/42" })
        assertTrue(items.any { it.type == ExtractedItemType.EMAIL && it.value == "help@example.ru" })

        val dates = items.filter { it.type == ExtractedItemType.EVENT_DATE }
        assertEquals(2, dates.size)
        assertTrue(dates.all { it.secondaryValue?.toLongOrNull() != null })
    }

    @Test
    fun extractsCoordinatesAndRawQrFallback() {
        val items = EntityExtractor.extract(
            screenshotId = 5L,
            ocrText = "Точка встречи: 55.7558, 37.6173",
            qrPayload = "t=20261218T1420&s=990.00&fn=123456",
        )
        assertTrue(items.any { it.type == ExtractedItemType.ADDRESS && it.value == "55.7558, 37.6173" })
        assertTrue(items.any { it.type == ExtractedItemType.QR_RAW && it.value.startsWith("t=20261218") })
    }

    @Test
    fun extractsBareDomainsAndStandalonePasswordsWithoutEmailCollision() {
        val text = """
            Почта: test@example.ru
            Сайт: github.com/codegyry-crypto/shotbrain
            Пароль: PassWord42!
        """.trimIndent()
        val items = EntityExtractor.extract(screenshotId = 6L, ocrText = text)

        assertTrue(items.any { it.type == ExtractedItemType.EMAIL && it.value == "test@example.ru" })
        assertTrue(items.any { it.type == ExtractedItemType.URL && it.value == "https://github.com/codegyry-crypto/shotbrain" })
        assertFalse(items.any { it.type == ExtractedItemType.URL && it.value.contains("example.ru") })
        assertTrue(items.any { it.type == ExtractedItemType.OTP_OR_CODE && it.value == "PassWord42!" })
    }
}
