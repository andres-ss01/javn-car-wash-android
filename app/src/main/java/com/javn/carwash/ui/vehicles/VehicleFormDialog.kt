package com.javn.carwash.ui.vehicles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.javn.carwash.domain.model.VehicleType
import com.javn.carwash.ui.components.JavnDropdown
import com.javn.carwash.ui.components.JavnTextField

/** Diálogo de alta / edición de vehículo. Es "tonto": el estado vive en el ViewModel de la pantalla. */
@Composable
fun VehicleFormDialog(
    form: VehicleForm,
    types: List<VehicleType>,
    onChange: (VehicleForm) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Cualquier cambio limpia el error de ese campo y el mensaje del servidor.
    fun edit(field: VehicleField, update: VehicleForm.() -> VehicleForm) {
        onChange(form.update().copy(errors = form.errors - field, message = null))
    }

    AlertDialog(
        onDismissRequest = { if (!form.saving) onDismiss() },
        title = { Text(if (form.isEditing) "Editar vehículo" else "Nuevo vehículo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JavnTextField(
                    value = form.matricula,
                    onValueChange = { raw ->
                        val clean = raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' || it == '-' }.take(11)
                        edit(VehicleField.MATRICULA) { copy(matricula = clean) }
                    },
                    label = "Matrícula",
                    error = form.errors[VehicleField.MATRICULA],
                    enabled = !form.saving,
                )
                if (types.isEmpty()) {
                    Text(
                        text = "No se pudieron cargar los tipos de vehículo. Cierra y vuelve a intentarlo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                JavnDropdown(
                    label = "Tipo",
                    options = types,
                    selected = types.firstOrNull { it.id == form.tipoId },
                    optionLabel = { it.nombre },
                    onSelected = { type -> edit(VehicleField.TIPO) { copy(tipoId = type.id) } },
                    error = form.errors[VehicleField.TIPO],
                )
                JavnTextField(
                    value = form.marca,
                    onValueChange = { edit(VehicleField.MARCA) { copy(marca = it.take(30)) } },
                    label = "Marca",
                    error = form.errors[VehicleField.MARCA],
                    enabled = !form.saving,
                )
                JavnTextField(
                    value = form.modelo,
                    onValueChange = { edit(VehicleField.MODELO) { copy(modelo = it.take(30)) } },
                    label = "Modelo",
                    error = form.errors[VehicleField.MODELO],
                    enabled = !form.saving,
                )
                JavnTextField(
                    value = form.color,
                    onValueChange = { edit(VehicleField.COLOR) { copy(color = it.take(20)) } },
                    label = "Color (opcional)",
                    error = form.errors[VehicleField.COLOR],
                    enabled = !form.saving,
                )
                JavnTextField(
                    value = form.anio,
                    onValueChange = { raw ->
                        edit(VehicleField.ANIO) { copy(anio = raw.filter { it.isDigit() }.take(4)) }
                    },
                    label = "Año (opcional)",
                    error = form.errors[VehicleField.ANIO],
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    onImeAction = onSubmit,
                    enabled = !form.saving,
                )
                form.message?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = !form.saving) {
                Text(if (form.saving) "Guardando…" else if (form.isEditing) "Guardar" else "Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !form.saving) { Text("Cancelar") }
        },
    )
}
