package com.javn.carwash.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.ADMIN_USER_ROLES
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.WORK_SHIFTS
import com.javn.carwash.ui.components.EmptyState
import com.javn.carwash.ui.components.ErrorMessage
import com.javn.carwash.ui.components.JavnDropdown
import com.javn.carwash.ui.components.JavnTextField
import com.javn.carwash.ui.components.LoadingBox
import com.javn.carwash.ui.components.SecondaryButton
import com.javn.carwash.ui.components.StatusTag
import com.javn.carwash.ui.worker.DetailRow
import com.javn.carwash.ui.worker.MessageBanner
import com.javn.carwash.ui.worker.WorkerGate

private fun String.cap() = replaceFirstChar { it.uppercase() }

/** Fase 9: gestión de usuarios (admin/usuarios.js): filtrar por rol, crear, editar, activar y dar de baja. */
@Composable
fun AdminUsersScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminUsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isAdmin = user?.rol == Role.ADMINISTRADOR

    LaunchedEffect(user?.id, isAdmin) {
        if (isAdmin) viewModel.load() else viewModel.reset()
    }

    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Usuarios", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = viewModel::openCreate) { Text("+ Nuevo") }
            }
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = state.roleFilter == null, onClick = { viewModel.onRoleFilter(null) }, label = { Text("Todos") })
                ADMIN_USER_ROLES.forEach { role ->
                    FilterChip(
                        selected = state.roleFilter == role,
                        onClick = { viewModel.onRoleFilter(role) },
                        label = { Text(role.cap()) },
                    )
                }
            }
        }

        state.notice?.let { item { MessageBanner(it, isError = false, onDismiss = viewModel::dismissMessages) } }
        state.actionError?.let { item { MessageBanner(it, isError = true, onDismiss = viewModel::dismissMessages) } }

        when {
            state.isLoading && state.users.isEmpty() -> item { LoadingBox() }

            state.error != null && state.users.isEmpty() -> item {
                ErrorMessage("No se pudieron cargar los usuarios: ${state.error}", onRetry = viewModel::load)
            }

            state.users.isEmpty() -> item { EmptyState(title = "Sin usuarios", message = "No hay usuarios con ese filtro.") }

            else -> {
                state.error?.let { m -> item { ErrorMessage("No se pudo actualizar: $m", onRetry = viewModel::load) } }
                items(state.users, key = { it.id }) { item ->
                    UserCard(
                        user = item,
                        isSelf = item.id == user?.id,
                        busy = state.busyId == item.id,
                        anyBusy = state.busyId != null,
                        onEdit = { viewModel.openEdit(item) },
                        onToggle = { viewModel.toggleActive(item) },
                        onRemove = { viewModel.askRemove(item) },
                    )
                }
            }
        }
    }

    state.form?.let { form -> UserFormDialog(form = form, viewModel = viewModel) }

    state.removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRemove,
            title = { Text("Dar de baja") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Baja lógica: ${target.nombreCompleto} queda inactivo. ¿Continuar?")
                    state.removeError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRemove, enabled = !state.removing) {
                    Text(if (state.removing) "Procesando…" else "Dar de baja", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissRemove, enabled = !state.removing) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun UserCard(
    user: AdminUser,
    isSelf: Boolean,
    busy: Boolean,
    anyBusy: Boolean,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = user.nombreCompleto.ifBlank { "Usuario #${user.id}" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                StatusTag(text = user.rol.name.lowercase().cap())
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            DetailRow("Correo", user.correo.ifBlank { "—" })
            DetailRow("Teléfono", user.telefono ?: "—")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Activo", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val color: Color = if (user.activo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                Text(if (user.activo) "Sí" else "No", style = MaterialTheme.typography.bodyMedium, color = color)
            }
            Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Editar", onEdit, enabled = !anyBusy, modifier = Modifier.weight(1f))
                SecondaryButton(
                    text = if (busy) "…" else if (user.activo) "Desactivar" else "Activar",
                    onClick = onToggle,
                    // No te desactivas ni das de baja a ti mismo: perderías el acceso.
                    enabled = !anyBusy && !isSelf,
                    modifier = Modifier.weight(1f),
                )
            }
            if (!isSelf) SecondaryButton("Dar de baja", onRemove, enabled = !anyBusy)
        }
    }
}

@Composable
private fun UserFormDialog(form: UserForm, viewModel: AdminUsersViewModel) {
    val busy = form.submitting
    AlertDialog(
        onDismissRequest = viewModel::dismissForm,
        title = { Text(if (form.isEditing) "Editar usuario" else "Nuevo usuario") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JavnTextField(form.nombre, viewModel::onNombre, "Nombre", error = form.errors[UserField.NOMBRE], enabled = !busy)
                JavnTextField(form.apellidos, viewModel::onApellidos, "Apellidos", error = form.errors[UserField.APELLIDOS], enabled = !busy)
                JavnTextField(
                    form.telefono, viewModel::onTelefono, "Teléfono (10 dígitos)",
                    error = form.errors[UserField.TELEFONO], keyboardType = KeyboardType.Phone, enabled = !busy,
                    imeAction = if (form.isEditing) ImeAction.Done else ImeAction.Next,
                )
                if (!form.isEditing) {
                    JavnTextField(
                        form.correo, viewModel::onCorreo, "Correo",
                        error = form.errors[UserField.CORREO], keyboardType = KeyboardType.Email, enabled = !busy,
                    )
                    JavnTextField(
                        form.contrasena, viewModel::onContrasena, "Contraseña (mín. 8)",
                        error = form.errors[UserField.CONTRASENA], hideText = true, keyboardType = KeyboardType.Password,
                        enabled = !busy, imeAction = ImeAction.Done,
                    )
                    JavnDropdown(
                        label = "Rol", options = ADMIN_USER_ROLES, selected = form.rol,
                        optionLabel = { it.cap() }, onSelected = viewModel::onRol,
                    )
                    if (form.rol != "cliente") {
                        JavnTextField(form.rfc, viewModel::onRfc, "RFC (personal)", enabled = !busy)
                        JavnTextField(form.curp, viewModel::onCurp, "CURP (personal)", enabled = !busy, imeAction = ImeAction.Done)
                    }
                    if (form.rol == "trabajador") {
                        JavnDropdown(
                            label = "Turno", options = WORK_SHIFTS, selected = form.turno,
                            optionLabel = { it.cap() }, onSelected = viewModel::onTurno,
                        )
                    }
                }
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::submitForm, enabled = !busy) {
                Text(if (busy) "Guardando…" else if (form.isEditing) "Guardar" else "Crear")
            }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissForm, enabled = !busy) { Text("Cancelar") } },
    )
}
