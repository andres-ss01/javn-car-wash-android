package com.javn.carwash.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.WorkerPayWeek
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.TextMuted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPANISH = Locale.forLanguageTag("es-MX")

/** "23 – 29 nov 2026" para la semana que empieza el lunes `monday` ("YYYY-MM-DD"). */
fun weekRangeLabel(monday: String): String = runCatching {
    val start = LocalDate.parse(monday)
    val end = start.plusDays(6)
    val fmt = DateTimeFormatter.ofPattern("d MMM", SPANISH)
    "${start.format(fmt)} – ${end.format(fmt)} ${end.year}"
}.getOrDefault(monday)

private fun dayLabel(fecha: String): String = runCatching {
    LocalDate.parse(fecha).format(DateTimeFormatter.ofPattern("EEE d", SPANISH)).replaceFirstChar { it.titlecase(SPANISH) }
}.getOrDefault(fecha)

/**
 * Pago de un trabajador en una semana. Al tocarlo se despliega el detalle por día.
 *   showName: en la vista del admin (varios trabajadores) muestra el nombre; en la del trabajador, el rango de fechas.
 */
@Composable
fun PayWeekCard(week: WorkerPayWeek, showName: Boolean, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(week.idTrabajador, week.semana) { mutableStateOf(false) }
    val enCurso = !week.cerrada && week.detalle.any { it.futuro }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (showName) week.nombre else weekRangeLabel(week.semana),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        buildString {
                            append("${week.diasCompletos} día${if (week.diasCompletos == 1) "" else "s"} completo${if (week.diasCompletos == 1) "" else "s"}")
                            if (week.diasMedios > 0) append(" · ${week.diasMedios} medio${if (week.diasMedios == 1) "" else "s"}")
                            append(" · ${week.pagoDia.toMoney()}/día")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        (if (enCurso) week.totalHastaHoy else week.total).toMoney(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Mint,
                    )
                    Text(
                        when {
                            week.cerrada -> "Total de la semana"
                            enCurso -> "Ganado hasta hoy"
                            else -> "Total"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }
            if (enCurso) {
                Text("Si trabaja lo programado: ${week.total.toMoney()} al cerrar la semana", style = MaterialTheme.typography.bodySmall, color = Neon)
            }
            if (expanded) {
                HorizontalDivider(color = Border, modifier = Modifier.padding(vertical = 6.dp))
                week.detalle.forEach { d ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(dayLabel(d.fecha), modifier = Modifier.weight(0.25f), style = MaterialTheme.typography.bodySmall)
                        Text(
                            d.estadoLegible + if (d.futuro) " (programado)" else "",
                            modifier = Modifier.weight(0.5f),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                        Text(d.monto.toMoney(), modifier = Modifier.weight(0.25f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Text("Toca para ver el detalle por día", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
}
