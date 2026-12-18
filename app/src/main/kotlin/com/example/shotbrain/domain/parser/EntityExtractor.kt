package com.example.shotbrain.domain.parser

import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import java.util.Calendar
import java.util.Locale

object EntityExtractor {

    private val russianLocale = Locale.forLanguageTag("ru-RU")

    private val wifiContextRegex = Regex("(?iu)(wi[\\s-]?fi|вай[\\s-]?фай|роутер|ssid|сеть)")
    private val ssidLineRegex = Regex("(?iu)(?:сеть|ssid|wi[\\s-]?fi)\\s*[:\\-—=]\\s*([^\\n,;]{2,48})")
    private val wifiPassRegex = Regex("(?iu)(?:пароль(?:\\s+от\\s+(?:роутера|wi[\\s-]?fi|сети))?|password|pass|ключ)\\s*[:\\-—=]\\s*([^\\s\\n,;]{4,64})")
    private val genericPassRegex = Regex("(?iu)(?:пароль|password|pass(?:code)?|пин-?код|ключ\\s+доступа)\\s*[:\\-—=]\\s*([^\\s\\n,;]{4,64})")

    private val intercomRegex = Regex("(?iu)(?:домофон[а]?|код\\s+домофона)[^\\n\\d#*]{0,12}(#?[0-9]{3,6}[*#]?)")
    private val otpCodeRegex = Regex("(?iu)(?:код(?:\\s+(?:подтверждения|получения|доступа|выдачи|входа|из\\s+смс|проверки))?|ваш\\s+код|проверочный\\s+код|никому\\s+не\\s+сообщайте\\s+код|otp|pin)[^\\n\\d]{0,18}([0-9]{4,8}|[0-9]{3}\\s[0-9]{3})")
    private val promoCodeRegex = Regex("(?iu)(?:промокод|promo\\s*code|купон)\\s*[:\\-—=\\s]\\s*([A-ZА-ЯЁ0-9_-]{4,24})")
    private val trackOrderRegex = Regex("(?iu)(?:трек(?:-?номер)?|заказ(?:\\s*№)?)\\s*[:№#\\-—=\\s]\\s*([A-Z0-9-]{6,22})")

    private val phoneRegex = Regex("(?<!\\d)(\\+7|8)[\\s\\-]?\\(?\\d{3}\\)?[\\s\\-]?\\d{3}[\\s\\-]?\\d{2}[\\s\\-]?\\d{2}(?!\\d)")
    private val intlPhoneRegex = Regex("(?<!\\d)\\+[1-9]\\d{0,2}[\\s\\-]?\\(?\\d{2,4}\\)?[\\s\\-]?\\d{3,4}[\\s\\-]?\\d{2,4}(?!\\d)")
    private val urlRegex = Regex("(?iu)\\bhttps?://[^\\s<>\"'\\])]+")
    private val bareDomainRegex = Regex(
        "(?iu)(?<![@\\w/])(?:www\\.)?[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9-]{2,})*\\.(?:ru|com|org|net|io|me|dev|app|su|by|kz|ua|info|pro|site|shop|store|tv|gg|ai|co)(?:/[^\\s<>\"'\\])]*)?",
    )
    private val emailRegex = Regex("\\b[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}\\b")

    private val coordsRegex = Regex("\\b(-?\\d{1,2}\\.\\d{4,7})\\s*,\\s*(-?\\d{1,3}\\.\\d{4,7})\\b")
    private val addressLineRegex = Regex(
        "(?imu)^[^\\n]{0,50}(?:ул\\.|улица|пр-т|проспект|пер\\.|переулок|бул\\.|бульвар|наб\\.|набережная|пл\\.|площадь|ш\\.|шоссе|проезд)\\s+[^\\n]{4,90}$",
    )

    private val totalSumRegex = Regex(
        "(?iu)(?:итого|к\\s+оплате|всего|сумма|оплачено|списание|перевод)\\s*[:\\-—=]?\\s*(\\d[\\d\\s]{0,9}(?:[.,]\\d{1,2})?)\\s*(₽|руб\\.?|р\\b)?",
    )

    private val numericDateRegex = Regex("\\b(\\d{1,2})\\.(\\d{1,2})(?:\\.(\\d{2,4}))?(?:\\s*(?:в|,)\\s*(\\d{1,2}):(\\d{2}))?\\b")
    private val russianMonthDateRegex = Regex(
        "(?iu)\\b(\\d{1,2})\\s+(январ[яь]|феврал[яь]|март[а]?|апрел[яь]|ма[яй]|июн[яь]|июл[яь]|август[а]?|сентябр[яь]|октябр[яь]|ноябр[яь]|декабр[яь])(?:\\s+(\\d{4}))?(?:\\s*(?:в|,)\\s*(\\d{1,2}):(\\d{2}))?\\b",
    )

    private val russianMonths = mapOf(
        "январ" to Calendar.JANUARY,
        "феврал" to Calendar.FEBRUARY,
        "март" to Calendar.MARCH,
        "апрел" to Calendar.APRIL,
        "ма" to Calendar.MAY,
        "июн" to Calendar.JUNE,
        "июл" to Calendar.JULY,
        "август" to Calendar.AUGUST,
        "сентябр" to Calendar.SEPTEMBER,
        "октябр" to Calendar.OCTOBER,
        "ноябр" to Calendar.NOVEMBER,
        "декабр" to Calendar.DECEMBER,
    )

    fun extract(
        screenshotId: Long,
        ocrText: String,
        qrPayload: String = "",
        referenceYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    ): List<ExtractedItem> {
        val items = mutableListOf<ExtractedItem>()
        val seen = HashSet<Pair<ExtractedItemType, String>>()

        fun addUnique(type: ExtractedItemType, label: String, value: String, secondary: String? = null) {
            val clean = value.trim()
            if (clean.isEmpty()) return
            val key = type to clean.lowercase(russianLocale)
            if (seen.add(key)) {
                items += ExtractedItem(
                    screenshotId = screenshotId,
                    type = type,
                    label = label,
                    value = clean,
                    secondaryValue = secondary?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
        }

        // 1. Structured QR payloads first
        var qrHandled = false
        if (qrPayload.isNotBlank()) {
            val trimmedQr = qrPayload.trim()
            if (trimmedQr.startsWith("WIFI:", ignoreCase = true)) {
                val parsed = parseWifiQr(trimmedQr)
                if (parsed.password != null) {
                    addUnique(
                        type = ExtractedItemType.WIFI_PASSWORD,
                        label = parsed.ssid?.let { "Wi-Fi $it" } ?: "Пароль Wi-Fi",
                        value = parsed.password,
                        secondary = parsed.ssid,
                    )
                    qrHandled = true
                }
            } else if (trimmedQr.startsWith("http://", ignoreCase = true) || trimmedQr.startsWith("https://", ignoreCase = true)) {
                addUnique(ExtractedItemType.URL, "Ссылка из QR", trimmedQr)
                qrHandled = true
            }
        }

        // 2. Wi-Fi from OCR text
        if (wifiContextRegex.containsMatchIn(ocrText)) {
            val ssid = ssidLineRegex.find(ocrText)?.groupValues?.getOrNull(1)?.trim()
            val pass = wifiPassRegex.find(ocrText)?.groupValues?.getOrNull(1)?.trim()
            if (!pass.isNullOrBlank()) {
                addUnique(
                    type = ExtractedItemType.WIFI_PASSWORD,
                    label = ssid?.let { "Wi-Fi $it" } ?: "Пароль Wi-Fi",
                    value = pass,
                    secondary = ssid,
                )
            }
        }

        // 3. Phones
        val phoneDigitsSet = HashSet<String>()
        phoneRegex.findAll(ocrText).forEach { match ->
            val raw = match.value.trim()
            val normalized = normalizePhone(raw)
            phoneDigitsSet += normalized.filter { it.isDigit() }
            addUnique(ExtractedItemType.PHONE, "Телефон", normalized, secondary = raw)
        }
        if (phoneDigitsSet.isEmpty()) {
            intlPhoneRegex.findAll(ocrText).forEach { match ->
                val raw = match.value.trim()
                val digits = raw.filter { it.isDigit() }
                if (digits.length in 10..15) {
                    phoneDigitsSet += digits
                    addUnique(ExtractedItemType.PHONE, "Телефон", "+$digits", secondary = raw)
                }
            }
        }

        // 4. URLs & Emails
        val emailMatches = emailRegex.findAll(ocrText).map { it.value.lowercase(russianLocale) }.toSet()
        emailRegex.findAll(ocrText).forEach { match ->
            addUnique(ExtractedItemType.EMAIL, "Почта", match.value)
        }
        val explicitUrls = mutableListOf<String>()
        urlRegex.findAll(ocrText).forEach { match ->
            val cleanUrl = match.value.trimEnd('.', ',', ';', ')', ']', '!', '?', '"', '»')
            explicitUrls += cleanUrl.lowercase(russianLocale)
            addUnique(ExtractedItemType.URL, "Ссылка", cleanUrl)
        }
        bareDomainRegex.findAll(ocrText).forEach { match ->
            val raw = match.value.trimEnd('.', ',', ';', ')', ']', '!', '?', '"', '»')
            val lower = raw.lowercase(russianLocale)
            if (emailMatches.any { it.endsWith("@$lower") || it.contains(lower) }) return@forEach
            if (explicitUrls.any { it.contains(lower) }) return@forEach
            addUnique(ExtractedItemType.URL, "Ссылка", "https://$raw")
        }

        // 5. Intercom, OTP, Standalone password, Promo, Order/Track codes
        if (items.none { it.type == ExtractedItemType.WIFI_PASSWORD }) {
            genericPassRegex.findAll(ocrText).forEach { match ->
                val secret = match.groupValues[1].trim()
                if (secret.length >= 4) {
                    addUnique(ExtractedItemType.OTP_OR_CODE, "Пароль", secret)
                }
            }
        }
        intercomRegex.findAll(ocrText).forEach { match ->
            val code = match.groupValues[1].trim()
            addUnique(ExtractedItemType.OTP_OR_CODE, "Домофон", code)
        }
        otpCodeRegex.findAll(ocrText).forEach { match ->
            val code = match.groupValues[1].trim()
            val digits = code.filter { it.isDigit() }
            if (digits.length !in 4..8) return@forEach
            val asInt = digits.toIntOrNull()
            if (asInt != null && asInt in 1990..2040 && digits.length == 4) return@forEach
            if (phoneDigitsSet.any { it.contains(digits) }) return@forEach
            addUnique(ExtractedItemType.OTP_OR_CODE, "Код", code)
        }
        promoCodeRegex.findAll(ocrText).forEach { match ->
            val code = match.groupValues[1].trim()
            if (code.any { it.isLetter() } && code.length >= 4) {
                addUnique(ExtractedItemType.OTP_OR_CODE, "Промокод", code)
            }
        }
        trackOrderRegex.findAll(ocrText).forEach { match ->
            val code = match.groupValues[1].trim()
            if (code.any { it.isDigit() }) {
                addUnique(ExtractedItemType.OTP_OR_CODE, "Заказ", code)
            }
        }

        // 6. Addresses & Coordinates
        coordsRegex.findAll(ocrText).forEach { match ->
            val lat = match.groupValues[1].toDoubleOrNull() ?: return@forEach
            val lon = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            if (lat in -90.0..90.0 && lon in -180.0..180.0) {
                addUnique(ExtractedItemType.ADDRESS, "Координаты", "${match.groupValues[1]}, ${match.groupValues[2]}")
            }
        }
        addressLineRegex.findAll(ocrText).forEach { match ->
            addUnique(ExtractedItemType.ADDRESS, "Адрес", match.value.trim())
        }

        // 7. Receipt totals
        totalSumRegex.findAll(ocrText).forEach { match ->
            val amount = match.groupValues[1].replace("\\s+".toRegex(), " ").trim()
            val currency = match.groupValues[2].ifBlank { "₽" }
            addUnique(ExtractedItemType.PRICE_TOTAL, "Итого", "$amount $currency")
        }

        // 8. Event dates
        numericDateRegex.findAll(ocrText).forEach { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@forEach
            val month = match.groupValues[2].toIntOrNull() ?: return@forEach
            val yearRaw = match.groupValues[3].toIntOrNull()
            val hour = match.groupValues[4].toIntOrNull()
            val minute = match.groupValues[5].toIntOrNull()
            if (day !in 1..31 || month !in 1..12) return@forEach
            val year = when {
                yearRaw == null -> referenceYear
                yearRaw < 100 -> 2000 + yearRaw
                yearRaw in 2000..2100 -> yearRaw
                else -> return@forEach
            }
            val epochMs = buildEpochMs(year, month - 1, day, hour ?: 10, minute ?: 0)
            addUnique(
                type = ExtractedItemType.EVENT_DATE,
                label = "Событие",
                value = match.value.trim(),
                secondary = epochMs.toString(),
            )
        }
        russianMonthDateRegex.findAll(ocrText).forEach { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@forEach
            val monthWord = match.groupValues[2].lowercase(russianLocale)
            val year = match.groupValues[3].toIntOrNull() ?: referenceYear
            val hour = match.groupValues[4].toIntOrNull()
            val minute = match.groupValues[5].toIntOrNull()
            if (day !in 1..31) return@forEach
            val monthIdx = russianMonths.entries.firstOrNull { monthWord.startsWith(it.key) }?.value
                ?: return@forEach
            val epochMs = buildEpochMs(year, monthIdx, day, hour ?: 10, minute ?: 0)
            addUnique(
                type = ExtractedItemType.EVENT_DATE,
                label = "Событие",
                value = match.value.trim(),
                secondary = epochMs.toString(),
            )
        }

        // 9. Raw QR fallback
        if (qrPayload.isNotBlank() && !qrHandled) {
            addUnique(ExtractedItemType.QR_RAW, "QR-код", qrPayload.trim())
        }

        return items
    }

    private data class WifiQr(val ssid: String?, val password: String?)

    private fun parseWifiQr(raw: String): WifiQr {
        val body = raw.removePrefix("WIFI:").removePrefix("wifi:")
        var ssid: String? = null
        var password: String? = null
        val fields = splitUnescaped(body, ';')
        for (field in fields) {
            when {
                field.startsWith("S:", ignoreCase = true) -> ssid = unescapeWifi(field.drop(2))
                field.startsWith("P:", ignoreCase = true) -> password = unescapeWifi(field.drop(2))
            }
        }
        return WifiQr(ssid = ssid, password = password)
    }

    private fun splitUnescaped(input: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                cur.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                out += cur.toString()
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    private fun unescapeWifi(value: String): String =
        value.replace("\\;", ";")
            .replace("\\:", ":")
            .replace("\\,", ",")
            .replace("\\\\", "\\")

    private fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 11 && digits.startsWith("8")) {
            "+7${digits.drop(1)}"
        } else if (digits.length == 11 && digits.startsWith("7")) {
            "+$digits"
        } else {
            raw
        }
    }

    private fun buildEpochMs(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
