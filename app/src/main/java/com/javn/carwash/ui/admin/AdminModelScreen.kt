package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.ModelEffect
import com.javn.carwash.domain.model.ModelRun
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.TrainResult
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.Purple
import com.javn.carwash.ui.theme.TextMuted
import com.javn.carwash.ui.worker.MessageBanner
import com.javn.carwash.ui.worker.WorkerGate
import java.util.Locale
import kotlin.math.abs

private fun Double.lavados(): String = String.format(Locale.US, "%.2f", this)

/** Administrador ▸ Modelo de demanda (machine learning). */
@Composable
fun AdminModelScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminModelViewModel = hiltViewModel(),
) {
    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver al panel") }
        Text("Modelo de demanda", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Predice cuántos lavados habrá en cada turno para sugerir a los lavadores descansar o venir de refuerzo.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )

        state.notice?.let { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) }
        state.actionError?.let { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) }
        state.lastTrain?.let { TrainResultCard(it, onDismiss = viewModel::dismissMessages) }

        val status = state.status
        when {
            status == null && state.isLoading -> LoadingBox()
            status == null -> ErrorMessage(state.error ?: "No se pudo cargar el modelo", onRetry = viewModel::load)
            else -> {
                StatusCard(usandoModelo = status.usandoModelo, apagado = status.apagadoPorConfig, activo = status.activo)
                status.activo?.let { run ->
                    ErrorComparison(run.maeModelo, run.maeReglas)
                    if (status.efectos.isNotEmpty()) EffectsCard(status.efectos)
                }
                PrimaryButton(
                    if (state.training) "Entrenando…" else "Reentrenar ahora",
                    viewModel::train,
                    Modifier.fillMaxWidth(),
                    loading = state.training,
                )
                if (status.activo != null) {
                    SecondaryButton("Volver a usar las reglas", viewModel::askDeactivate, Modifier.fillMaxWidth(), enabled = !state.training)
                }
                Text(
                    buildString {
                        append("El sistema reentrena solo cada ${status.diasReentrenar ?: 7} días. ")
                        append("Solo usa el modelo si se equivoca menos que las reglas y hay al menos ")
                        append("${status.minMuestras ?: 112} turnos de historial (unas 8 semanas).")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
                if (status.historial.isNotEmpty()) HistoryCard(status.historial)
            }
        }
    }

    if (state.confirmDeactivate) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeactivate,
            title = { Text("¿Volver a las reglas?") },
            text = {
                Text("Las predicciones se harán otra vez con las reglas (promedio del día × lluvia). El modelo queda en el historial y el próximo reentrenamiento puede activarlo de nuevo si gana.")
            },
            confirmButton = {
                TextButton(onClick = viewModel::deactivate, enabled = !state.deactivating) {
                    Text(if (state.deactivating) "Cambiando…" else "Sí, usar reglas", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDeactivate, enabled = !state.deactivating) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun StatusCard(usandoModelo: Boolean, apagado: Boolean, activo: ModelRun?) {
    SectionCard {
        Text("Ahora las predicciones usan", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        Text(
            if (usandoModelo) "Modelo de machine learning" else "Reglas (historial × lluvia)",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (usandoModelo) Mint else MaterialTheme.colorScheme.onSurface,
        )
        val detalle = when {
            apagado -> "El modelo está apagado en la configuración del servidor (MODELO_ML=off)."
            activo != null -> listOfNotNull(
                activo.entrenado?.take(16)?.let { "Entrenado el $it" },
                "con ${activo.muestras} turnos" + (if (activo.desde != null) " (${activo.desde} a ${activo.hasta})" else ""),
            ).joinToString(" ")
            else -> "Aún no hay un modelo que le gane a las reglas. Con más semanas de citas se activará solo."
        }
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        activo?.motivo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Neon) }
    }
}

/** Error promedio del modelo y de las reglas en fechas que el modelo no vio (barra más corta = mejor). */
@Composable
private fun ErrorComparison(maeModelo: Double?, maeReglas: Double?) {
    if (maeModelo == null || maeReglas == null) return
    val max = maxOf(maeModelo, maeReglas, 0.01)
    SectionCard {
        Text("¿Qué tanto se equivoca?", style = MaterialTheme.typography.titleMedium)
        Text(
            "Error promedio en lavados por turno, medido con fechas que no usó para aprender. Menos es mejor.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        ErrorBar("Modelo", maeModelo, maeModelo / max, Mint)
        ErrorBar("Reglas", maeReglas, maeReglas / max, Purple)
        if (maeReglas > 0) {
            val mejora = Math.round((maeReglas - maeModelo) / maeReglas * 100)
            Text(
                if (mejora > 0) "El modelo se equivoca $mejora % menos que las reglas." else "El modelo no supera a las reglas.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (mejora > 0) Mint else Bad,
            )
        }
    }
}

@Composable
private fun ErrorBar(label: String, value: Double, fraction: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, modifier = Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
                .background(Border, RoundedCornerShape(7.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.toFloat().coerceIn(0.03f, 1f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(7.dp)),
            )
        }
        Text(value.lavados(), modifier = Modifier.width(44.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Lo que aprendió: cuánto sube o baja la demanda cada variable. Barra a la derecha = más lavados,
 * a la izquierda = menos. Ordenado de mayor a menor efecto.
 */
@Composable
private fun EffectsCard(effects: List<ModelEffect>) {
    val sorted = effects.sortedByDescending { abs(it.percent) }
    val maxAbs = sorted.maxOfOrNull { abs(it.percent) }?.coerceAtLeast(1) ?: 1
    SectionCard {
        Text("Lo que aprendió", style = MaterialTheme.typography.titleMedium)
        Text(
            "Nadie le dijo estas reglas: las descubrió en el historial de citas y clima.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        sorted.forEach { e ->
            val color = if (e.percent >= 0) Mint else Bad
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("${if (e.percent > 0) "+" else ""}${e.percent} %", color = color, fontWeight = FontWeight.Bold)
                }
                // Barra que sale del centro: izquierda = baja la demanda, derecha = la sube
                Row(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
                        if (e.percent < 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth(abs(e.percent).toFloat() / maxAbs)
                                    .fillMaxHeight()
                                    .background(Bad, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)),
                            )
                        }
                    }
                    Box(Modifier.width(2.dp).fillMaxHeight().background(TextMuted))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                        if (e.percent > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth(e.percent.toFloat() / maxAbs)
                                    .fillMaxHeight()
                                    .background(Mint, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
                            )
                        }
                    }
                }
            }
        }
        Text(
            "Variables continuas (lluvia, temperatura, citas): efecto al subir una desviación estándar. " +
                "Sí/no (quincena, festivo, tarde): efecto de que se cumpla.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun TrainResultCard(r: TrainResult, onDismiss: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Resultado del entrenamiento", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
        Text(r.motivo, style = MaterialTheme.typography.bodyMedium, color = if (r.activo) Mint else MaterialTheme.colorScheme.onSurface)
        Text(
            buildString {
                append("Turnos con historial: ${r.muestras}")
                r.minMuestras?.let { append(" (mínimo $it)") }
                if (r.diasAbiertos != null) append(" · días con clima: ${r.diasConClima ?: 0} de ${r.diasAbiertos}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
        )
        if (r.maeModelo != null && r.maeReglas != null) {
            Text(
                "Error: modelo ${r.maeModelo.lavados()} · reglas ${r.maeReglas.lavados()} lavados por turno",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun HistoryCard(runs: List<ModelRun>) {
    SectionCard {
        Text("Entrenamientos", style = MaterialTheme.typography.titleMedium)
        runs.take(10).forEachIndexed { i, run ->
            if (i > 0) HorizontalDivider(color = Border)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(run.entrenado?.take(16) ?: "#${run.id}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${run.muestras} turnos · error ${run.maeModelo?.lavados() ?: "—"} vs ${run.maeReglas?.lavados() ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
                Text(
                    if (run.activo) "En uso" else "Guardado",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (run.activo) Mint else TextMuted,
                )
            }
        }
    }
}
