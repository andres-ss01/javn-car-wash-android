package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.DayStatus
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.ScheduleDay
import com.javn.carwash.domain.model.ScheduleWorker
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.WeekSchedule
import com.javn.carwash.domain.model.shiftLabel
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.StatusCell
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.CardBgHigh
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.Purple
import com.javn.carwash.ui.theme.TextMuted
import com.javn.carwash.ui.worker.WorkerGate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPANISH = Locale.forLanguageTag("es-MX")
private val DAY_LETTERS = listOf("L", "M", "M", "J", "V", "S", "D")
private val DAY_NAMES_PLURAL = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábados", "domingos")
private val NAME_COLUMN = 84.dp

/** Fase 10: cronograma semanal. Tocar una casilla abre el diálogo para cambiar la plantilla o solo ese día. */
@Composable
fun AdminScheduleScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAdmin = user?.rol == Role.ADMINISTRADOR

    LaunchedEffect(user?.id, isAdmin) {
        if (isAdmin) viewModel.load()
    }

    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Cronograma del equipo", style = MaterialTheme.typography.headlineMedium)
        WeekHeader(
            monday = state.monday,
            enabled = !state.isLoading,
            onPrevious = viewModel::previousWeek,
            onNext = viewModel::nextWeek,
            onToday = viewModel::thisWeek,
        )

        val week = state.week
        when {
            week == null -> when {
                state.isLoading -> LoadingBox()
                state.error != null -> ErrorMessage(state.error.orEmpty(), onRetry = viewModel::load)
                else -> Unit
            }
            week.trabajadores.isEmpty() -> EmptyState(
                title = "Sin lavadores activos",
                message = "Da de alta trabajadores en la pestaña Usuarios para armar su cronograma.",
            )
            else -> {
                ScheduleGrid(week = week, onCellClick = viewModel::open)
                Legend()
            }
        }
    }

    state.editing?.let { cell ->
        EditCellDialog(
            worker = cell.worker,
            day = cell.day,
            closed = state.week?.dias?.firstOrNull { it.fecha == cell.day.fecha }?.cerrado == true,
            saving = state.saving,
            error = state.actionError,
            onTemplate = viewModel::setTemplate,
            onException = viewModel::setException,
            onDismiss = viewModel::dismiss,
        )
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
    val label = if (monday.month == sunday.month) {
        "${monday.dayOfMonth} – ${sunday.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", SPANISH))}"
    } else {
        "${monday.format(DateTimeFormatter.ofPattern("d MMM", SPANISH))} – " +
            sunday.format(DateTimeFormatter.ofPattern("d MMM yyyy", SPANISH))
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = enabled) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semana anterior")
        }
        Text(label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onNext, enabled = enabled) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semana siguiente")
        }
        TextButton(onClick = onToday, enabled = enabled) { Text("Hoy") }
    }
}

@Composable
private fun ScheduleGrid(week: WeekSchedule, onCellClick: (ScheduleWorker, ScheduleDay) -> Unit) {
    val today = LocalDate.now().toString()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Encabezado: letra del día y número; hoy resaltado
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(NAME_COLUMN))
                week.dias.forEachIndexed { i, d ->
                    val isToday = d.fecha == today
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            DAY_LETTERS.getOrElse(i) { "" },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isToday) Mint else TextMuted,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(
                            d.fecha.takeLast(2).trimStart('0'),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) Mint else TextMuted,
                        )
                    }
                }
            }

            week.trabajadores.forEach { worker ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.width(NAME_COLUMN).padding(end = 4.dp)) {
                        Text(worker.nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(shiftLabel(worker.turno), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    worker.dias.forEachIndexed { i, day ->
                        val closed = week.dias.getOrNull(i)?.cerrado == true
                        StatusCell(
                            status = day.estado,
                            closed = closed,
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .clickable { onCellClick(worker, day) },
                        )
                    }
                }
            }

            HorizontalDivider(color = Border, modifier = Modifier.padding(vertical = 4.dp))

            // "Vienen": cuántos trabajan ese día; en rojo si algún turno queda corto según la predicción
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Vienen", modifier = Modifier.width(NAME_COLUMN), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                week.dias.forEachIndexed { i, d ->
                    val count = week.resumen.getOrNull(i)?.vienen
                        ?: week.trabajadores.count { it.dias.getOrNull(i)?.estado?.works == true }
                    Text(
                        text = if (d.cerrado) "—" else count.toString(),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (!d.cerrado && week.isShort(i)) Bad else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (week.resumen.any { it.necesarios.isNotEmpty() }) {
                Text(
                    "En rojo: algún turno tendría menos lavadores de los que pide la predicción.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }
    }
}

@Composable
private fun Legend() {
    val items = listOf(
        DayStatus.TRABAJA to "Trabaja",
        DayStatus.DESCANSA to "Descansa",
        DayStatus.DESCANSA_CLIMA to "Descansa por clima",
        DayStatus.DESCANSA_PUNTUAL to "Descansa solo ese día",
        DayStatus.AUSENTE to "Ausente",
        DayStatus.TRABAJA_EXTRA to "Día extra",
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (status, label) ->
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        StatusCell(status, closed = false, modifier = Modifier.size(22.dp))
                        Text(label, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }
        }
        Text(
            "Toca una casilla para cambiar la plantilla semanal o solo ese día.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun EditCellDialog(
    worker: ScheduleWorker,
    day: ScheduleDay,
    closed: Boolean,
    saving: Boolean,
    error: String?,
    onTemplate: (Boolean) -> Unit,
    onException: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val date = runCatching { LocalDate.parse(day.fecha) }.getOrNull()
    val isPast = date?.isBefore(LocalDate.now()) ?: true
    val dateLabel = date?.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH))
        ?.replaceFirstChar { it.titlecase(SPANISH) } ?: day.fecha
    val dayPlural = DAY_NAMES_PLURAL.getOrElse(day.dia - 1) { "" }
    val templateWorks = worker.plantilla[day.dia] ?: true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(worker.nombre) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$dateLabel · ${day.estado.label}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                if (closed) {
                    Text("El negocio no abre ese día.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                if (saving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

                Text("Cada semana", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trabaja los $dayPlural", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = templateWorks, onCheckedChange = onTemplate, enabled = !saving)
                }

                HorizontalDivider(color = Border)

                Text("Solo este día", style = MaterialTheme.typography.titleSmall)
                if (isPast) {
                    Text("Es un día que ya pasó: no se puede cambiar.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    val selected = day.excepcionApi
                    val options = listOf(null to "Normal", "descansa" to "Descansa", "trabaja" to "Trabaja", "ausente" to "Ausente")
                    options.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (value, label) ->
                                FilterChip(
                                    selected = selected == value,
                                    onClick = { onException(value) },
                                    label = { Text(label) },
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Text(
                        "\"Normal\" sigue la plantilla. Los demás cambian solo el $dateLabel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                if (day.origenExcepcion == "sugerencia") {
                    Text("Este cambio vino de una sugerencia aceptada por el trabajador.", style = MaterialTheme.typography.bodySmall, color = Neon)
                } else if (day.origenExcepcion == "trabajador") {
                    Text("El trabajador avisó que estará ausente.", style = MaterialTheme.typography.bodySmall, color = Bad)
                }
                day.nota?.takeIf { it.isNotBlank() }?.let {
                    Text("Nota: $it", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Bad) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Listo") }
        },
    )
}
