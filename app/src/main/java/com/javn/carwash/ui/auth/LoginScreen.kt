package com.javn.carwash.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton

@Composable
fun LoginScreen(
    justRegistered: Boolean,
    onLoggedIn: () -> Unit,
    onGoToRegister: () -> Unit,
    /** null = es la primera pantalla de la app: no se muestra "Volver". */
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loggedIn.collect { onLoggedIn() }
    }

    // Centrado vertical: la columna mide al menos el alto de la pantalla y reparte el espacio arriba y abajo.
    // Con el teclado abierto (o en pantallas chicas) sigue pudiendo desplazarse.
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
    val screenHeight = maxHeight
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = screenHeight)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        if (onBack != null) TextButton(onClick = onBack) { Text("← Volver") }

        Text(
            text = "¡Bienvenid@ de nuevo!",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Iniciar sesión", style = MaterialTheme.typography.titleLarge)

                if (justRegistered) {
                    Text(
                        text = "Cuenta creada. Inicia sesión.",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                JavnTextField(
                    value = state.correo,
                    onValueChange = viewModel::onCorreoChange,
                    label = "Correo",
                    error = state.correoError,
                    keyboardType = KeyboardType.Email,
                    enabled = !state.isLoading,
                )
                JavnTextField(
                    value = state.contrasena,
                    onValueChange = viewModel::onContrasenaChange,
                    label = "Contraseña",
                    error = state.contrasenaError,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    onImeAction = viewModel::submit,
                    hideText = !state.showPassword,
                    enabled = !state.isLoading,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.showPassword,
                        onCheckedChange = viewModel::onShowPasswordChange,
                    )
                    Text("Mostrar contraseña", style = MaterialTheme.typography.bodyMedium)
                }

                state.generalMessage?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                PrimaryButton(
                    text = "Iniciar sesión",
                    onClick = viewModel::submit,
                    loading = state.isLoading,
                )
                TextButton(
                    onClick = viewModel::onForgotPassword,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("¿Olvidaste tu contraseña?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SecondaryButton(text = "Crear cuenta", onClick = onGoToRegister)
            }
        }
    }
    }
}
