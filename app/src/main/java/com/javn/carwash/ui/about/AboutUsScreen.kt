package com.javn.carwash.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.AboutUs
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.TextMuted
import com.javn.carwash.ui.worker.MessageBanner
import com.javn.carwash.ui.worker.WorkerGate

/** "Sobre nosotros" para los clientes (mismo contenido y estilo que la web). */
@Composable
fun AboutUsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AboutUsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text("Sobre Nosotros", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        val about = state.about
        when {
            about != null -> AboutContent(about)
            state.isLoading -> LoadingBox()
            else -> ErrorMessage(state.error ?: "No se pudo cargar", onRetry = viewModel::load)
        }
    }
}

@Composable
fun AboutContent(about: AboutUs) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(about.introduccion, style = MaterialTheme.typography.bodyLarge)
            if (about.mision.isNotBlank()) Section("Nuestra misión", about.mision)
            if (about.vision.isNotBlank()) Section("Nuestra visión", about.vision)
            if (about.valores.isNotEmpty()) {
                Text("Nuestros valores", style = MaterialTheme.typography.titleLarge, color = Mint, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp))
                about.valores.forEach { v ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${v.titulo}: ") }
                            append(v.texto)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, color = Mint, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge)
}

/** Administrador: editar el texto de "Sobre nosotros" que ven los clientes. */
@Composable
fun AdminAboutScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AboutUsViewModel = hiltViewModel(),
) {
    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver al panel") }
        Text("Editar \"Sobre nosotros\"", style = MaterialTheme.typography.headlineMedium)
        val d = state.draft
        if (d == null) {
            if (state.isLoading) LoadingBox() else ErrorMessage(state.error ?: "No se pudo cargar", onRetry = viewModel::load)
            return@Column
        }
        val busy = state.saving
        JavnTextField(d.introduccion, viewModel::onIntro, "Introducción", singleLine = false, enabled = !busy)
        JavnTextField(d.mision, viewModel::onMision, "Nuestra misión", singleLine = false, enabled = !busy)
        JavnTextField(d.vision, viewModel::onVision, "Nuestra visión", singleLine = false, enabled = !busy)

        Text("Nuestros valores", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        d.valores.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Valor ${i + 1}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = TextMuted)
                TextButton(onClick = { viewModel.removeValue(i) }, enabled = !busy) { Text("Quitar") }
            }
            JavnTextField(v.titulo, { viewModel.onValueTitle(i, it) }, "Título (ej. Calidad)", enabled = !busy)
            JavnTextField(v.texto, { viewModel.onValueText(i, it) }, "Descripción", singleLine = false, enabled = !busy)
        }
        if (d.valores.size < 10) SecondaryButton("+ Agregar valor", viewModel::addValue, Modifier.fillMaxWidth(), enabled = !busy)

        state.notice?.let { MessageBanner(it, isError = false, onDismiss = {}) }
        state.saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PrimaryButton("Guardar", viewModel::save, Modifier.fillMaxWidth(), loading = busy)

        Text("Vista previa", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        AboutContent(d)
    }
}
