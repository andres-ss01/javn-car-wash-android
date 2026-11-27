package com.javn.carwash.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val ES_MX: Locale = Locale.forLanguageTag("es-MX")
private val DATE_TIME_DISPLAY: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(ES_MX)

/** $199 / $1,250 / $199.50 (igual que `money()` de la web). */
fun Double.toMoney(): String {
    val pattern = if (this % 1.0 == 0.0) "%,.0f" else "%,.2f"
    return "\$" + String.format(Locale.US, pattern, this)
}

/**
 * Convierte las fechas de la API a hora local. Acepta "YYYY-MM-DD HH:mm[:ss]", ISO con o sin zona
 * ("2026-11-20T15:00:00.000Z") y fechas sin hora. Devuelve null si no se puede interpretar.
 */
fun parseDateTime(raw: String?): LocalDateTime? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val iso = text.replace(' ', 'T')
    return runCatching {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
    }.getOrNull()
        ?: runCatching { LocalDateTime.parse(iso) }.getOrNull()
        ?: runCatching { LocalDate.parse(iso).atStartOfDay() }.getOrNull()
}

/** "20 nov 2026, 9:00" (equivale a `fechaHora()` de la web). Sin fecha: "—". */
fun String?.toDateTimeDisplay(): String =
    parseDateTime(this)?.format(DATE_TIME_DISPLAY) ?: this?.takeIf { it.isNotBlank() } ?: "—"
