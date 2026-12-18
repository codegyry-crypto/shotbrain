package com.example.shotbrain.domain.parser

import com.example.shotbrain.domain.model.ScreenshotCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryClassifierTest {

    @Test
    fun classifiesKeyRussianScreenshotTypes() {
        val wifiText = "Настройки Wi-Fi\nСеть: Home5G\nПароль: secret123"
        assertEquals(
            ScreenshotCategory.CODES_AND_PASSWORDS,
            CategoryClassifier.classify(wifiText, "", EntityExtractor.extract(1L, wifiText)),
        )

        val receiptText = "Аптека 36.6\nКассовый чек\nИТОГО: 855 ₽"
        assertEquals(
            ScreenshotCategory.RECEIPTS,
            CategoryClassifier.classify(receiptText, "", EntityExtractor.extract(2L, receiptText)),
        )

        val ticketText = "Поезд 022А\nВагон 07, место 14\nОтправление 24.12 в 23:55"
        assertEquals(
            ScreenshotCategory.TICKETS,
            CategoryClassifier.classify(ticketText, "", EntityExtractor.extract(3L, ticketText)),
        )

        assertEquals(
            ScreenshotCategory.NO_TEXT,
            CategoryClassifier.classify("  ", "", emptyList()),
        )

        val qrOnly = CategoryClassifier.classify("", "RAW-TICKET-9921", EntityExtractor.extract(4L, "", "RAW-TICKET-9921"))
        assertEquals(ScreenshotCategory.QR_AND_BARCODES, qrOnly)
    }

    @Test
    fun classifiesTelegramAndMessengerChatsEvenWithFewTimestamps() {
        val telegramChat = """
            23:14
            Серёга
            был(а) недавно
            Привет, ты сегодня во сколько освободишься?
            19:40
            Ок, напишу как выйду
            Сообщение
        """.trimIndent()
        assertEquals(
            ScreenshotCategory.CHATS,
            CategoryClassifier.classify(telegramChat, "", EntityExtractor.extract(10L, telegramChat)),
        )

        val shortDialogue = """
            Давай в 7 у входа
            18:10
            Хорошо, уже иду
            18:12
        """.trimIndent()
        assertEquals(
            ScreenshotCategory.CHATS,
            CategoryClassifier.classify(shortDialogue, "", EntityExtractor.extract(11L, shortDialogue)),
        )

        // Error dialog mentioning "сообщение" alone must not be misclassified as a chat.
        val errorDialog = "Сообщение об ошибке\nНе удалось подключиться к серверу"
        assertEquals(
            ScreenshotCategory.OTHER,
            CategoryClassifier.classify(errorDialog, "", EntityExtractor.extract(12L, errorDialog)),
        )
    }

    @Test
    fun classifiesBankTransfersBareLinksAndStandalonePasswords() {
        val bankTransfer = """
            СберБанк
            Операция выполнена
            Перевод 1 500 ₽
            Получатель: Алексей К.
        """.trimIndent()
        assertEquals(
            ScreenshotCategory.RECEIPTS,
            CategoryClassifier.classify(bankTransfer, "", EntityExtractor.extract(20L, bankTransfer)),
        )

        val browserPage = """
            github.com/codegyry-crypto/shotbrain
            Локальный архив скриншотов на Android
        """.trimIndent()
        assertEquals(
            ScreenshotCategory.LINKS,
            CategoryClassifier.classify(browserPage, "", EntityExtractor.extract(21L, browserPage)),
        )

        val loginPass = """
            Личный кабинет
            Логин: misha_dev
            Пароль: MySecret99!
        """.trimIndent()
        assertEquals(
            ScreenshotCategory.CODES_AND_PASSWORDS,
            CategoryClassifier.classify(loginPass, "", EntityExtractor.extract(22L, loginPass)),
        )
    }
}
