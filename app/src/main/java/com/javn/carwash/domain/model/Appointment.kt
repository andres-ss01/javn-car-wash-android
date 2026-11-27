package com.javn.carwash.domain.model

import com.javn.carwash.core.normalized
import com.javn.carwash.core.parseDateTime
import java.time.LocalDateTime

/** Cita del cliente (Fase 5). */
data class Appointment(
    val id: Int,
    /** Fecha y hora tal como las manda la API ("YYYY-MM-DD HH:mm" o ISO). */
    val fechaHoraInicio: String?,
    val vehiculo: String,
    /** Estado tal como lo manda la API: programada, confirmada, cancelada, no_asistio... */
    val estado: String,
    val total: Double?,
    val servicios: List<String>,
    /** Nombre del cliente (solo lo manda la API al personal). */
    val cliente: String? = null,
) {
    val fecha: LocalDateTime? get() = parseDateTime(fechaHoraInicio)

    /** Estado normalizado ("no_asistio"), para comparar y filtrar. */
    val estadoClave: String get() = estado.normalized()

    /** "no_asistio" -> "No asistio". */
    val estadoLegible: String
        get() = estado.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }

    /** Igual que la web: solo se cancelan las citas programadas o confirmadas. */
    val puedeCancelarse: Boolean get() = estadoClave in CANCELABLES

    private companion object {
        val CANCELABLES = setOf("programada", "confirmada")
    }
}
