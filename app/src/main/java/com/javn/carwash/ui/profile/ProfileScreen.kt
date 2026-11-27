package com.javn.carwash.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.PrimaryButton
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag

private fun Role.label(): String = when (this) {
    Role.CLIENTE -> "Cliente"
    Role.TRABAJADOR -> "Trabajador"
    Role.ADMINISTRADOR -> "Administrador"
}

/** Fase 7: datos del usuario, edición de nombre/teléfono y cierre de sesión (pages/perfil.html). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: User,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(user.id) { viewModel.start(user) }

    val shown = state.original ?: user

    Scaffold(
        modifier = modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Mi perfil", color = MaterialTheme.colorScheme.primary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
                    Text(
                        text = shown.correo.ifBlank { "—" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    StatusTag(text = shown.rol.label())
                }
            }

            JavnTextField(
                value = state.nombre,
                onValueChange = { viewModel.onChange(ProfileField.NOMBRE, it) },
                label = "Nombre",
                error = state.errors[ProfileField.NOMBRE],
                enabled = !state.saving,
            )
            JavnTextField(
                value = state.apellidos,
                onValueChange = { viewModel.onChange(ProfileField.APELLIDOS, it) },
                label = "Apellidos",
                error = state.errors[ProfileField.APELLIDOS],
                enabled = !state.saving,
            )
            JavnTextField(
                value = state.telefono,
                onValueChange = { viewModel.onChange(ProfileField.TELEFONO, it) },
                label = "Teléfono (10 dígitos)",
                error = state.errors[ProfileField.TELEFONO],
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                onImeAction = viewModel::save,
                enabled = !state.saving,
            )

            state.message?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            PrimaryButton(
                text = "Guardar cambios",
                onClick = viewModel::save,
                enabled = state.hasChanges,
                loading = state.saving,
            )
            SecondaryButton(text = "Cerrar sesión", onClick = onLogout)
        }
    }
}
