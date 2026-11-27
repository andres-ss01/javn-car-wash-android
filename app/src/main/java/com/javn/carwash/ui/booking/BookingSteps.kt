package com.javn.carwash.ui.booking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.PaymentMethod
import com.javn.carwash.domain.model.Service
import com.javn.carwash.domain.model.Vehicle
import com.javn.carwash.ui.components.JavnDropdown
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.SecondaryButton
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MX: Locale = Locale.forLanguageTag("es-MX")
private val LONG_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", MX)
private val MONTH_TITLE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", MX)

private fun String.capitalized() = replaceFirstChar { it.uppercase(MX) }

/** "Sábado 21 de noviembre de 2026" */
internal fun LocalDate.longText(): String = format(LONG_DATE).capitalized()

// ---------------------------------------------------------------------------------------------
// Barra de progreso
// ---------------------------------------------------------------------------------------------

@Composable
internal fun StepBar(step: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            BOOKING_STEPS.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                )
            }
        }
        Text(
            text = "Paso ${step + 1} de ${BOOKING_STEPS.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(BOOKING_STEPS[step], style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun SelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

@Composable
private fun CheckMark(selected: Boolean) {
    if (selected) {
        Icon(Icons.Filled.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.primary)
    }
}

// ---------------------------------------------------------------------------------------------
// Paso 1: vehículo
// ---------------------------------------------------------------------------------------------

@Composable
internal fun VehicleStep(
    vehicles: List<Vehicle>,
    selectedId: Int?,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (vehicles.isEmpty()) "Aún no tienes vehículos registrados. Agrega uno para continuar." else "Selecciona tu vehículo",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        vehicles.forEach { vehicle ->
            val selected = vehicle.id == selectedId
            SelectableCard(selected = selected, onClick = { onSelect(vehicle.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = vehicle.titulo.ifBlank { "Vehículo" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${vehicle.matricula.uppercase()} · ${vehicle.tipo}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CheckMark(selected)
                }
            }
        }
        SecondaryButton(text = "Agregar vehículo", onClick = onAdd)
    }
}

// ---------------------------------------------------------------------------------------------
// Paso 2: servicios
// ---------------------------------------------------------------------------------------------

@Composable
internal fun ServicesStep(
    state: BookingUiState,
    onToggle: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.selectedVehicle?.let {
            Text(
                text = "Precios para ${it.titulo} (${it.tipo})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.services.isEmpty()) {
            Text("Sin servicios disponibles.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.services.forEach { service ->
            val selected = service.id in state.selectedServiceIds
            SelectableCard(selected = selected, onClick = { onToggle(service.id) }) {
                ServiceOption(service, price = state.priceOf(service), selected = selected)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${state.total.toMoney()} · ${state.minutes} min",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ServiceOption(service: Service, price: Double, selected: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(service.nombre, style = MaterialTheme.typography.titleMedium)
            if (service.duracionMin > 0) {
                Text(
                    text = "⏱ ${service.duracionMin} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = price.toMoney(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        CheckMark(selected)
    }
}

// ---------------------------------------------------------------------------------------------
// Paso 3: fecha y hora
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DateTimeStep(
    state: BookingUiState,
    today: LocalDate,
    onMonthChange: (Long) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onSelectTime: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MonthCalendar(
            month = state.month,
            today = today,
            selected = state.date,
            openDays = state.openDays,
            onMonthChange = onMonthChange,
            onSelect = onSelectDate,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Horarios disponibles",
                style = MaterialTheme.typography.titleMedium,
            )
            val date = state.date
            when {
                date == null -> Muted("Elige un día.")

                state.slotsLoading -> LoadingBox()

                state.slotsError != null -> Text(
                    text = state.slotsError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )

                state.slots.isEmpty() -> Muted("Sin horarios disponibles ese día.")

                else -> {
                    Muted(date.longText())
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.slots.forEach { slot ->
                            FilterChip(
                                selected = slot == state.time,
                                onClick = { onSelectTime(slot) },
                                label = { Text(slot) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val WEEK_HEADER = listOf("L", "M", "M", "J", "V", "S", "D")

/**
 * Calendario mensual (semana de lunes a domingo, como la web). Se deshabilitan los días pasados y
 * los días de la semana en que el negocio no abre.
 */
@Composable
private fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate?,
    openDays: Set<Int>,
    onMonthChange: (Long) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val canGoBack = month.isAfter(YearMonth.from(today))
    val leading = month.atDay(1).dayOfWeek.value - 1 // lunes = 0
    val totalCells = leading + month.lengthOfMonth()
    val rows = (totalCells + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onMonthChange(-1) }, enabled = canGoBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
            }
            Text(
                text = month.format(MONTH_TITLE).capitalized(),
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(onClick = { onMonthChange(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            WEEK_HEADER.forEach { letter ->
                Text(
                    text = letter,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val day = row * 7 + column - leading + 1
                    if (day in 1..month.lengthOfMonth()) {
                        val date = month.atDay(day)
                        val closed = openDays.isNotEmpty() && date.dayOfWeek.value !in openDays
                        DayCell(
                            modifier = Modifier.weight(1f),
                            day = day,
                            enabled = !date.isBefore(today) && !closed,
                            selected = date == selected,
                            onClick = { onSelect(date) },
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                selected -> scheme.onPrimary
                enabled -> scheme.onSurface
                else -> scheme.onSurface.copy(alpha = 0.3f)
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Paso 4: confirmar
// ---------------------------------------------------------------------------------------------

@Composable
internal fun ConfirmStep(
    state: BookingUiState,
    onPaymentChange: (PaymentMethod) -> Unit,
    onNotesChange: (String) -> Unit,
) {
    val vehicle = state.selectedVehicle
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryRow("Vehículo", vehicle?.let { "${it.titulo} · ${it.matricula.uppercase()}" } ?: "—")
                SummaryRow("Servicios", state.chosenServices.joinToString(", ") { it.nombre }.ifBlank { "—" })
                SummaryRow("Fecha", state.date?.longText() ?: "—")
                SummaryRow("Hora", "${state.time ?: "—"} (${state.minutes} min)")
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total estimado", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = state.total.toMoney(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        JavnDropdown(
            label = "Método de pago preferido (se cobra en el local)",
            options = PaymentMethod.entries,
            selected = state.payment,
            optionLabel = { it.label },
            onSelected = onPaymentChange,
        )

        JavnTextField(
            value = state.notes,
            onValueChange = onNotesChange,
            label = "Notas (opcional)",
            singleLine = false,
            imeAction = androidx.compose.ui.text.input.ImeAction.Default,
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
