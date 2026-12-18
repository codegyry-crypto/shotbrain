package com.example.shotbrain.domain.parser

import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.search.TextNormalizer

object CategoryClassifier {

    private val receiptKeywords = listOf(
        "кассовый чек",
        "чек по операции",
        "итого",
        "к оплате",
        "оплата картой",
        "оплачено",
        "списание",
        "перевод",
        "операция выполнена",
        "сбп",
        "фн ",
        "фд ",
        "фп ",
        "аптека",
        "кэшбэк",
        "комиссия",
        "получатель",
        "сбербанк",
        "т-банк",
        "тинькофф",
        "альфа-банк",
        "втб",
        "ozon",
        "wildberries",
        "яндекс маркет",
        "корзина",
        "заказ оформлен",
        "в пункте выдачи",
        "покупка",
        "скидка",
        "₽",
        "руб",
    )

    private val currencyAmountRegex = Regex("(?iu)\\b\\d[\\d\\s]{0,8}(?:[.,]\\d{1,2})?\\s*(₽|руб\\.?|rub|\\$|€)")

    private val ticketKeywords = listOf(
        "поезд",
        "вагон",
        "посадочный",
        "рейс",
        "вылет",
        "прилет",
        "аэропорт",
        "аэрофлот",
        "победа",
        "ржд",
        "билет",
        "бронирование",
        "бронь",
        "отель",
        "заселение",
        "отправление",
        "прибытие",
        "кинотеатр",
        "сеанс",
        "концерт",
        "запись на прием",
        "талон",
    )

    private val chatStrongKeywords = listOf(
        "был(а) недавно",
        "был недавно",
        "была недавно",
        "был(а) в сети",
        "был в сети",
        "была в сети",
        "в сети",
        "печатает",
        "записывает голосовое",
        "записывает видео",
        "написать сообщение",
        "введите сообщение",
        "пересланное сообщение",
        "переслано от",
        "вы ответили",
        "голосовое сообщение",
        "видеосообщение",
        "непрочитанные сообщения",
        "последний раз",
        "telegram",
        "телеграм",
        "whatsapp",
        "ватсап",
        "discord",
        "viber",
        "last seen",
        "write a message",
        "forwarded",
        "typing",
    )

    private val chatSoftKeywords = listOf(
        "сообщение",
        "сообщения",
        "ответить",
        "онлайн",
        "online",
        "чат",
        "беседа",
        "участник",
        "участников",
        "подписчик",
        "подписчиков",
        "доставлено",
        "прочитано",
        "просмотрено",
        "вчера",
        "сегодня",
        "изм.",
        "ред.",
        "edited",
        "reply",
        "message",
        "вконтакте",
    )

    private val addressKeywords = listOf(
        "яндекс карты",
        "2гис",
        "2gis",
        "google maps",
        "построить маршрут",
        "маршрут",
        "в пути",
        "подъезд",
        "этаж",
        "квартира",
        "метро",
        "остановка",
        "корпус",
    )

    private val linkContextKeywords = listOf(
        "читать далее",
        "комментарии",
        "подписаться",
        "просмотров",
        "поделиться",
        "статья",
        "www.",
        "http",
    )

    private val chatTimeRegex = Regex("\\b[0-2]?\\d:[0-5]\\d\\b")

    fun classify(
        ocrText: String,
        qrPayload: String,
        items: List<ExtractedItem>,
    ): ScreenshotCategory {
        val normalized = TextNormalizer.normalizeForIndex(ocrText)
        val types = items.map { it.type }.toSet()

        if (normalized.length < 4 && qrPayload.isBlank()) {
            return ScreenshotCategory.NO_TEXT
        }

        if (ExtractedItemType.WIFI_PASSWORD in types) {
            return ScreenshotCategory.CODES_AND_PASSWORDS
        }

        if (ticketKeywords.count { normalized.contains(it) } >= 2) {
            return ScreenshotCategory.TICKETS
        }

        val receiptHits = receiptKeywords.count { normalized.contains(it) }
        val hasCurrency = currencyAmountRegex.containsMatchIn(ocrText)
        if (ExtractedItemType.PRICE_TOTAL in types || receiptHits >= 2 || (hasCurrency && receiptHits >= 1)) {
            return ScreenshotCategory.RECEIPTS
        }

        if (qrPayload.isNotBlank() || ExtractedItemType.QR_RAW in types) {
            return ScreenshotCategory.QR_AND_BARCODES
        }

        if (ExtractedItemType.OTP_OR_CODE in types) {
            return ScreenshotCategory.CODES_AND_PASSWORDS
        }

        val nonBlankLines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lineCount = nonBlankLines.size
        val timestamps = chatTimeRegex.findAll(ocrText).count()
        val strongChatHits = chatStrongKeywords.count { normalized.contains(it) }
        val softChatHits = chatSoftKeywords.count { normalized.contains(it) }

        val isStrongChat = strongChatHits >= 1 && (lineCount >= 3 || timestamps >= 1) ||
            (timestamps >= 3 && lineCount >= 4) ||
            (timestamps >= 2 && softChatHits >= 1 && lineCount >= 3) ||
            (softChatHits >= 2 && lineCount >= 4)

        if (isStrongChat) {
            return ScreenshotCategory.CHATS
        }

        if (ExtractedItemType.ADDRESS in types || addressKeywords.count { normalized.contains(it) } >= 2) {
            return ScreenshotCategory.ADDRESSES
        }

        if (ExtractedItemType.URL in types || linkContextKeywords.count { normalized.contains(it) } >= 2) {
            return ScreenshotCategory.LINKS
        }

        // Fallback chat pattern: multi-bubble short dialogue with at least 2 timestamps.
        if (timestamps >= 2 && lineCount >= 4) {
            val avgLen = nonBlankLines.map { it.length }.average()
            if (avgLen <= 55.0) {
                return ScreenshotCategory.CHATS
            }
        }

        return ScreenshotCategory.OTHER
    }
}
