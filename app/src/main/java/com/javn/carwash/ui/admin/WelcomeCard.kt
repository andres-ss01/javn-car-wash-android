package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.javn.carwash.domain.model.TodayPanel
import com.javn.carwash.domain.model.WeatherToday
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.CardBg
import com.javn.carwash.ui.theme.CardBgHigh
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.Purple
import com.javn.carwash.ui.theme.TextMain
import com.javn.carwash.ui.theme.TextMuted
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** % desde el cual se considera que "va a llover" (igual que UMBRAL_LLUVIA del backend). */
private const val RAIN_THRESHOLD = 60

private val SPANISH = Locale.forLanguageTag("es-MX")
private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH)

private enum class DayPart(val greeting: String, val icon: ImageVector, val accent: Color) {
    MORNING("Buenos días", Icons.Filled.WbSunny, Mint),
    AFTERNOON("Buenas tardes", Icons.Filled.WbSunny, Mint),
    DUSK("Buenas tardes", Icons.Filled.WbTwilight, Purple),
    NIGHT("Buenas noches", Icons.Filled.NightsStay, Purple);

    companion object {
        fun at(hour: Int): DayPart = when (hour) {
            in 5..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..19 -> DUSK
            else -> NIGHT
        }
    }
}

/** La hora local, actualizada cada minuto mientras la tarjeta está en pantalla. */
@Composable
private fun rememberNow(): LocalDateTime {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
            value = LocalDateTime.now()
        }
    }
    return now
}

/**
 * Fase 10: saludo según la hora, fecha y clima del día. Si `today` es null (la API no respondió)
 * sigue saludando con la hora y la fecha.
 */
@Composable
fun WelcomeCard(name: String, today: TodayPanel?, loading: Boolean, modifier: Modifier = Modifier) {
    val now = rememberNow()
    val part = DayPart.at(now.hour)
    val weather = today?.clima
    // La lluvia que importa es la del turno que viene: por la mañana, el matutino; después, el vespertino.
    val relevantProb = weather?.let { if (now.hour < 14) it.probMatutino ?: it.probLluvia else it.probVespertino ?: it.probLluvia }
    val rainy = (relevantProb ?: 0) >= RAIN_THRESHOLD
    val icon = if (rainy) Icons.Filled.Umbrella else part.icon
    val accent = if (rainy) Neon else part.accent
    val date = now.format(DATE_FORMAT).replaceFirstChar { it.titlecase(SPANISH) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, Border),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.22f), CardBg, CardBg)))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(CardBgHigh, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (name.isBlank()) part.greeting else "${part.greeting}, $name",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextMain,
                    )
                    Text(date, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                }
            }

            when {
                today?.cerrado == true -> Line("Hoy el negocio no abre. ¡Buen descanso!")
                weather != null -> WeatherLine(weather)
                loading -> Line("Consultando el clima…")
                else -> Line("Clima no disponible por ahora.")
            }

            message(today, rainy)?.let { Line(it, color = accent) }
        }
    }
}

@Composable
private fun WeatherLine(weather: WeatherToday) {
    val parts = buildList {
        weather.tempMax?.let { add("Máx ${it.toInt()}°") }
        val mat = weather.probMatutino
        val vesp = weather.probVespertino
        if (mat != null || vesp != null) {
            add("Lluvia: mañana ${mat?.let { "$it%" } ?: "—"} · tarde ${vesp?.let { "$it%" } ?: "—"}")
        } else {
            weather.probLluvia?.let { add("Lluvia $it%") }
        }
    }
    Line(if (parts.isEmpty()) "Sin datos del clima." else parts.joinToString("  ·  "))
}

@Composable
private fun Line(text: String, color: Color = TextMuted) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

/** Un aviso corto según el día: lluvia, falta de personal o sugerencias sin responder. */
private fun message(today: TodayPanel?, rainy: Boolean): String? {
    if (today == null || today.cerrado) return null
    val short = today.turnos.filter { it.faltan }
    return when {
        short.isNotEmpty() -> "Faltan lavadores en el turno de ${short.joinToString(" y ") { it.etiqueta.lowercase() }}."
        today.sugerenciasPendientes > 0 ->
            "${today.sugerenciasPendientes} sugerencia${if (today.sugerenciasPendientes == 1) "" else "s"} sin responder."
        rainy -> "Se espera lluvia: probablemente haya menos lavados."
        else -> null
    }
}
