package com.javn.carwash.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PayWeekCard
import com.javn.carwash.ui.components.weekRangeLabel
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.TextMuted

/** Equipo ▸ Nómina: cuánto se le paga a cada trabajador en la semana y las semanas anteriores. */
@Composable
fun AdminPayrollScreen(
    modifier: Modifier = Modifier,
    viewModel: AdminPayrollViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::previousWeek, enabled = !state.isLoading) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semana anterior")
            }
            Text(
                weekRangeLabel(state.monday.toString()),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = viewModel::nextWeek, enabled = !state.isLoading) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semana siguiente")
            }
            TextButton(onClick = viewModel::thisWeek, enabled = !state.isLoading) { Text("Hoy") }
        }

        val week = state.week
        when {
            week == null -> when {
                state.isLoading -> LoadingBox()
                state.error != null -> ErrorMessage(state.error.orEmpty(), onRetry = viewModel::load)
                else -> Unit
            }
            week.trabajadores.isEmpty() -> Text("No hay trabajadores en esta semana.", color = TextMuted)
            else -> {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (week.terminada) "Total pagado en la semana" else "Total de la semana (proyectado)",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    Text(week.total.toMoney(), style = MaterialTheme.typography.titleLarge, color = Mint)
                }
                week.trabajadores.forEach { PayWeekCard(it, showName = true) }
            }
        }
        Text(
            "Día trabajado = pago completo · descanso aceptado por sugerencia = medio pago · " +
                "ausencias y descansos = sin pago. El pago por día se cambia en Trabajadores ▸ Editar.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )

        if (state.history.isNotEmpty()) {
            Text("Semanas anteriores", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            state.history.forEach { (monday, rows) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(weekRangeLabel(monday), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(rows.sumOf { it.total }.toMoney(), style = MaterialTheme.typography.bodyLarge, color = Mint)
                }
                rows.forEach { r ->
                    Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp)) {
                        Text(r.nombre, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Text(r.total.toMoney(), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
        }
    }
}
