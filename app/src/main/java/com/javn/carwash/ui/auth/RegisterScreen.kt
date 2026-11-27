package com.javn.carwash.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
fun RegisterScreen(
    onRegistered: () -> Unit,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.registered.collect { onRegistered() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }

        Text(
            text = "¡Bienvenid@!",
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
                Text("Crear cuenta", style = MaterialTheme.typography.titleLarge)

                JavnTextField(
                    value = state.nombre,
                    onValueChange = { viewModel.onChange(RegisterField.NOMBRE, it) },
                    label = "Nombre",
                    error = state.errors[RegisterField.NOMBRE],
                    enabled = !state.isLoading,
                )
                JavnTextField(
                    value = state.apellidos,
                    onValueChange = { viewModel.onChange(RegisterField.APELLIDOS, it) },
                    label = "Apellidos",
                    error = state.errors[RegisterField.APELLIDOS],
                    enabled = !state.isLoading,
                )
                JavnTextField(
                    value = state.telefono,
                    onValueChange = { viewModel.onChange(RegisterField.TELEFONO, it) },
                    label = "Teléfono (10 dígitos)",
                    error = state.errors[RegisterField.TELEFONO],
                    keyboardType = KeyboardType.Number,
                    enabled = !state.isLoading,
                )
                JavnTextField(
                    value = state.correo,
                    onValueChange = { viewModel.onChange(RegisterField.CORREO, it) },
                    label = "Correo electrónico",
                    error = state.errors[RegisterField.CORREO],
                    keyboardType = KeyboardType.Email,
                    enabled = !state.isLoading,
                )
                JavnTextField(
                    value = state.contrasena,
                    onValueChange = { viewModel.onChange(RegisterField.CONTRASENA, it) },
                    label = "Contraseña (mín. 8)",
                    error = state.errors[RegisterField.CONTRASENA],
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

                state.generalError?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                PrimaryButton(
                    text = "Crear cuenta",
                    onClick = viewModel::submit,
                    loading = state.isLoading,
                )
                SecondaryButton(text = "Iniciar sesión", onClick = onGoToLogin)
            }
        }
    }
}
