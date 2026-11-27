package com.javn.carwash.ui.worker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.DayStatus
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.ScheduleDay
import com.javn.carwash.domain.model.Suggestion
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.shiftLabel
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusCell
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.Purple
import com.javn.carwash.ui.theme.TextMuted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPANISH = Locale.forLanguageTag("es-MX")
private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH)

/** "jueves 27 de noviembre" (o la fecha tal cual si no se puede leer). */
private fun longDate(fecha: String): String =
    runCatching { LocalDate.parse(fecha).format(LONG_DATE) }.getOrDefault(fecha)

private fun isPast(fecha: String): Boolean =
    runCatching { LocalDate.parse(fecha).isBefore(LocalDate.now()) }.getOrDefault(true)

/**
 * Fase 12: "Mi semana" del trabajador.
 *  - Sugerencias del sistema (descansar por lluvia / venir de refuerzo) con Aceptar y Rechazar.
 *  - "Ausente solo hoy" y, tocando un día de la lista, marcar o quitar una ausencia de ese día.
 *  - Su cronograma de la semana (solo lectura: la plantilla la cambia el administrador).
 */
@Composable
fun WorkerScheduleScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WorkerScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWorker = user?.rol == Role.TRABAJADOR

    LaunchedEffect(user?.id, isWorker) {
        if (isWorker) viewModel.load() else viewModel.reset()
    }

    if (!WorkerGate(user, onGoToLogin, modifier)) return

    val pending = state.suggestions.filter { it.isPending }
    val answered = state.suggestions.filterNot { it.isPending }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Mi semana", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = viewModel::load, enabled = !state.isLoading && state.busyKey == null) { Text("Actualizar") }
        }

        state.notice?.let { MessageBanner(it, isError = false, onDismiss = viewModel::clearMessages) }
        if (state.selectedDay == null) {
            state.actionError?.let { MessageBanner(it, isError = true, onDismiss = viewModel::clearMessages) }
        }

        pending.forEach { s ->
            SuggestionCard(
                suggestion = s,
                busy = state.busyKey == "s${s.id}",
                enabled = state.busyKey == null,
                onAccept = { viewModel.answer(s, accept = true) },
                onReject = { viewModel.answer(s, accept = false) },
            )
        }

        state.today?.let { today ->
            TodayCard(
                day = today,
                busy = state.busyKey == today.fecha,
                enabled = state.busyKey == null,
                onAbsent = { viewModel.markAbsent(today) },
                onCancelAbsence = { viewModel.cancelAbsence(today) },
            )
        }

        // Pago de la semana y semanas anteriores
        WorkerPaySection(refreshKey = state.today to state.suggestions)

        WeekHeader(
            monday = state.monday,
            enabled = !state.isLoading,
            onPrevious = viewModel::previousWeek,
            onNext = viewModel::nextWeek,
            onToday = viewModel::thisWeek,
        )
        val me = state.me
        when {
            me != null -> WeekList(
                days = me.dias,
                closedDates = state.closedDates,
                shift = me.turno,
                onDayClick = viewModel::selectDay,
            )
            state.isLoading -> LoadingBox()
            state.error != null -> ErrorMessage(state.error.orEmpty(), onRetry = viewModel::load)
            else -> Text("No encontramos tu cronograma.", color = TextMuted)
        }

        if (answered.isNotEmpty()) {
            Text("Sugerencias respondidas", style = MaterialTheme.typography.titleSmall)
            answered.forEach { s ->
                val what = if (s.isRest) "descansar" else "venir a trabajar"
                val result = when (s.estado) {
                    "aceptada" -> "Aceptaste"
                    "rechazada" -> "Rechazaste"
                    else -> "Expiró la sugerencia de"
                }
                Text(
                    "$result $what el ${longDate(s.fecha)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
    }

    state.selectedDay?.let { day ->
        DayDialog(
            day = day,
            closed = day.fecha in state.closedDates,
            busy = state.busyKey == day.fecha,
            error = state.actionError,
            onAbsent = { viewModel.markAbsent(day) },
            onCancelAbsence = { viewModel.cancelAbsence(day) },
            onDismiss = viewModel::dismissDay,
        )
    }
}

@Composable
private fun SuggestionCard(
    suggestion: Suggestion,
    busy: Boolean,
    enabled: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val accent = if (suggestion.isRest) Neon else Purple
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    if (suggestion.isRest) Icons.Filled.Umbrella else Icons.Filled.Work,
                    contentDescription = null,
                    tint = accent,
                )
                Text(
                    text = if (suggestion.isRest) {
                        "Te sugerimos descansar el ${longDate(suggestion.fecha)}"
                    } else {
                        "¿Puedes venir el ${longDate(suggestion.fecha)}?"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(suggestion.motivo, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            if (!suggestion.isRest) {
                Text("Es voluntario.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Rechazar", onReject, Modifier.weight(1f), enabled = enabled)
                PrimaryButton("Aceptar", onAccept, Modifier.weight(1f), enabled = enabled, loading = busy)
            }
        }
    }
}

@Composable
private fun TodayCard(
    day: ScheduleDay,
    busy: Boolean,
    enabled: Boolean,
    onAbsent: () -> Unit,
    onCancelAbsence: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusCell(day.estado, closed = false, modifier = Modifier.size(32.dp))
                Column {
                    Text("Hoy", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Text(day.estado.label, style = MaterialTheme.typography.titleMedium)
                }
            }
            when {
                day.estado.works -> SecondaryButton(
                    text = if (busy) "Avisando…" else "Ausente solo hoy",
                    onClick = onAbsent,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                )
                day.estado == DayStatus.AUSENTE && day.origenExcepcion == "trabajador" -> SecondaryButton(
                    text = if (busy) "Cancelando…" else "Sí voy a venir (cancelar ausencia)",
                    onClick = onCancelAbsence,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                )
                else -> Unit
            }
            Text(
                "\"Ausente solo hoy\" no cambia tu horario de las demás semanas y avisa al administrador.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun WeekHeader(
    monday: LocalDate,
    enabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val sunday = monday.plusDays(6)
    val fmt = DateTimeFormatter.ofPattern("d MMM", SPANISH)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = enabled) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semana anterior")
        }
        Text(
            "${monday.format(fmt)} – ${sunday.format(fmt)}",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = onNext, enabled = enabled) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semana siguiente")
        }
        TextButton(onClick = onToday, enabled = enabled) { Text("Hoy") }
    }
}

@Composable
private fun WeekList(
    days: List<ScheduleDay>,
    closedDates: Set<String>,
    shift: String?,
    onDayClick: (ScheduleDay) -> Unit,
) {
    val today = LocalDate.now().toString()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            days.forEachIndexed { i, day ->
                val closed = day.fecha in closedDates
                val past = isPast(day.fecha)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !past && !closed) { onDayClick(day) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusCell(day.estado, closed = closed || past, modifier = Modifier.size(30.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            longDate(day.fecha).replaceFirstChar { it.titlecase(SPANISH) },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (day.fecha == today) Mint else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (day.fecha == today) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(
                            when {
                                closed -> "Cerrado"
                                day.estado.works && shift != null -> "${day.estado.label} · ${shiftLabel(shift).lowercase()}"
                                else -> day.estado.label
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (day.estado == DayStatus.AUSENTE) Bad else TextMuted,
                        )
                    }
                }
                if (i < days.lastIndex) HorizontalDivider(color = Border)
            }
        }
    }
}

@Composable
private fun DayDialog(
    day: ScheduleDay,
    closed: Boolean,
    busy: Boolean,
    error: String?,
    onAbsent: () -> Unit,
    onCancelAbsence: () -> Unit,
    onDismiss: () -> Unit,
) {
    val date = longDate(day.fecha)
    val canMarkAbsent = !closed && day.estado.works
    val canCancel = day.estado == DayStatus.AUSENTE && day.origenExcepcion == "trabajador"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(date.replaceFirstChar { it.titlecase(SPANISH) }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(day.estado.label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    when {
                        canMarkAbsent -> "¿No podrás venir? Marca \"Ausente\" y avisaremos al administrador. Solo cambia este día."
                        canCancel -> "Marcaste que no vienes este día. Si al final sí vienes, quita la ausencia."
                        day.estado == DayStatus.AUSENTE -> "El administrador te marcó ausente. Si es un error, habla con él."
                        else -> "Ese día no trabajas. Si quieres venir, habla con el administrador."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
                day.nota?.takeIf { it.isNotBlank() }?.let {
                    Text("Nota: $it", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Bad) }
            }
        },
        confirmButton = {
            when {
                canMarkAbsent -> TextButton(onClick = onAbsent, enabled = !busy) {
                    Text(if (busy) "Avisando…" else "Marcar ausente", color = Bad)
                }
                canCancel -> TextButton(onClick = onCancelAbsence, enabled = !busy) {
                    Text(if (busy) "Quitando…" else "Quitar ausencia")
                }
                else -> TextButton(onClick = onDismiss) { Text("Entendido") }
            }
        },
        dismissButton = if (canMarkAbsent || canCancel) {
            { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } }
        } else {
            null
        },
    )
}
