package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.core.toMoney
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.ShiftForecast
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.worker.WorkerGate

/**
 * Fase 9: panel del administrador (admin/dashboard.js): cuatro cifras del día.
 * Fase 10: tarjeta de bienvenida (hora, fecha y clima) y personal de hoy por turno.
 */
@Composable
fun AdminDashboardScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenModel: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAdmin = user?.rol == Role.ADMINISTRADOR

    LaunchedEffect(user?.id, isAdmin) {
        if (isAdmin) viewModel.load() else viewModel.reset()
    }

    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return

    val stats = state.stats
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
            Text("Panel", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = viewModel::load, enabled = !state.isLoading) { Text("Actualizar") }
        }
        WelcomeCard(name = user?.nombre.orEmpty(), today = state.today, loading = state.isLoading)

        val shifts = state.today?.takeIf { !it.cerrado }?.turnos.orEmpty()
        if (shifts.isNotEmpty()) StaffTodayCard(shifts, onOpenSchedule)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Usuarios activos", stats?.usuariosActivos?.toString(), state.isLoading, Modifier.weight(1f))
            StatCard("Citas de hoy", stats?.citasHoy?.toString(), state.isLoading, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Órdenes abiertas", stats?.ordenesAbiertas?.toString(), state.isLoading, Modifier.weight(1f))
            StatCard("Cobrado", stats?.cobrado?.toMoney(), state.isLoading, Modifier.weight(1f))
        }
        if (shifts.isEmpty()) SecondaryButton("Ver cronograma del equipo", onOpenSchedule, Modifier.fillMaxWidth())

        // Fase 13: el modelo de machine learning que estima los lavados de cada turno
        SecondaryButton("Modelo de demanda (machine learning)", onOpenModel, Modifier.fillMaxWidth())

        // Contenido que ven los clientes
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Negocio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Lo que ven los clientes en la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryButton("Servicios y precios", onOpenServices, Modifier.fillMaxWidth())
                SecondaryButton("Sobre nosotros", onOpenAbout, Modifier.fillMaxWidth())
            }
        }
        Text(
            text = "Usa las pestañas de abajo para gestionar usuarios, órdenes, citas, pagos y el equipo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Lavadores programados contra necesarios en cada turno de hoy (predicción del backend). */
@Composable
private fun StaffTodayCard(shifts: List<ShiftForecast>, onOpenSchedule: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Personal de hoy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            shifts.forEach { s ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.etiqueta, style = MaterialTheme.typography.bodyLarge)
                        val detail = listOfNotNull(
                            s.lavadosEstimados?.let { "~${formatWashes(it)} lavados" },
                            s.probLluvia?.let { "lluvia $it%" },
                        ).joinToString(" · ")
                        if (detail.isNotEmpty()) {
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        text = "${s.programados ?: "—"} / ${s.necesarios ?: "—"}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (s.faltan) Bad else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            // Fase 13: de dónde sale la estimación de lavados
            val source = when {
                shifts.any { it.usaModelo } -> "modelo de machine learning"
                shifts.any { it.metodo != null } -> "reglas (historial y lluvia)"
                else -> null
            }
            Text(
                "Programados / necesarios" + (source?.let { " · Predicción: $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onOpenSchedule, modifier = Modifier.align(Alignment.End)) { Text("Ver cronograma") }
        }
    }
}

private fun formatWashes(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)

@Composable
private fun StatCard(label: String, value: String?, loading: Boolean, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (loading) "…" else value ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
