package com.javn.carwash.ui.vehicles

import com.javn.carwash.core.Validators
import com.javn.carwash.data.remote.dto.VehicleRequest
import com.javn.carwash.domain.model.Vehicle

enum class VehicleField { MATRICULA, TIPO, MARCA, MODELO, COLOR, ANIO }

/**
 * Formulario de vehículo (alta y edición). Lo comparten "Mis vehículos" y el paso 1 de "Reservar cita".
 * Las reglas son las de la web: matrícula 5-11 caracteres, marca y modelo obligatorios, año opcional.
 */
data class VehicleForm(
    /** Vehículo que se edita; null = alta. */
    val original: Vehicle? = null,
    val matricula: String = "",
    val tipoId: Int? = null,
    val marca: String = "",
    val modelo: String = "",
    val color: String = "",
    val anio: String = "",
    val errors: Map<VehicleField, String> = emptyMap(),
    /** Mensaje del servidor (por ejemplo, matrícula repetida). */
    val message: String? = null,
    val saving: Boolean = false,
) {
    val isEditing: Boolean get() = original != null

    /** Mismo formulario con `errors` llenado; si queda vacío, los datos son válidos. */
    fun validated(): VehicleForm {
        val found = buildMap<VehicleField, String> {
            if (!Validators.isPlate(matricula)) put(VehicleField.MATRICULA, "5 a 11 caracteres (letras, números o guion)")
            if (tipoId == null) put(VehicleField.TIPO, "Selecciona el tipo de vehículo")
            if (marca.isBlank()) put(VehicleField.MARCA, "Ingresa la marca")
            if (modelo.isBlank()) put(VehicleField.MODELO, "Ingresa el modelo")
            if (!Validators.isYear(anio)) put(VehicleField.ANIO, "Año entre 1950 y ${java.time.Year.now().value + 1}")
        }
        return copy(errors = found, message = null)
    }

    /** Cuerpo del POST: los opcionales vacíos no se envían. */
    fun toCreateRequest(): VehicleRequest = VehicleRequest(
        matricula = matricula.trim().uppercase(),
        idTipoVehiculo = tipoId,
        marca = marca.trim(),
        modelo = modelo.trim(),
        color = color.trim().ifEmpty { null },
        anio = anio.trim().toIntOrNull(),
    )

    /**
     * Cuerpo del PATCH con solo lo que cambió respecto al vehículo original, o null si no hay cambios.
     * Si se borra el color se envía vacío para que el servidor lo limpie.
     */
    fun toUpdateRequest(): VehicleRequest? {
        val base = original ?: return toCreateRequest()
        val plate = matricula.trim().uppercase()
        val newYear = anio.trim().toIntOrNull()
        val request = VehicleRequest(
            matricula = plate.takeIf { it != base.matricula.uppercase() },
            idTipoVehiculo = tipoId.takeIf { it != base.idTipoVehiculo },
            marca = marca.trim().takeIf { it != base.marca },
            modelo = modelo.trim().takeIf { it != base.modelo },
            color = color.trim().takeIf { it != base.color.orEmpty() },
            anio = newYear.takeIf { it != null && it != base.anio },
        )
        return request.takeIf { it != VehicleRequest() }
    }

    companion object {
        fun from(vehicle: Vehicle) = VehicleForm(
            original = vehicle,
            matricula = vehicle.matricula,
            tipoId = vehicle.idTipoVehiculo,
            marca = vehicle.marca,
            modelo = vehicle.modelo,
            color = vehicle.color.orEmpty(),
            anio = vehicle.anio?.toString().orEmpty(),
        )
    }
}
