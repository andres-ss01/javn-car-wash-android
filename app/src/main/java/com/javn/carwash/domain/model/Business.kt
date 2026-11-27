package com.javn.carwash.domain.model

/*
 * Equipo, nómina, servicios y "Sobre nosotros".
 */

/** Trabajador con sus datos laborales y su pago por día. */
data class WorkerInfo(
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val telefono: String?,
    val activo: Boolean,
    val turno: String?,
    val rfc: String?,
    val curp: String?,
    /** null = aún no se ha definido (se paga 0). */
    val pagoDia: Double?,
) {
    val nombreCompleto: String get() = "$nombre $apellidos".trim()
}

/** Un día en la nómina: factor 1 = pago completo, 0.5 = descanso por sugerencia aceptada, 0 = sin pago. */
data class PayDay(
    val fecha: String,
    val estado: String,
    val factor: Double,
    val monto: Double,
    val futuro: Boolean,
) {
    val estadoLegible: String
        get() = when (estado) {
            "cerrado" -> "Cerrado"
            "trabaja" -> "Trabajó"
            "trabaja_extra" -> "Día extra"
            "descansa_clima" -> "Descanso por clima (medio pago)"
            "ausente" -> "Ausente"
            "descansa_puntual" -> "Descanso (solo ese día)"
            else -> "Descanso"
        }
}

/** Nómina de un trabajador en una semana (lunes a domingo). */
data class WorkerPayWeek(
    val idTrabajador: Int,
    val nombre: String,
    /** Lunes de la semana, "YYYY-MM-DD". */
    val semana: String,
    /** true = la semana terminó y quedó guardada en el historial. */
    val cerrada: Boolean,
    val pagoDia: Double,
    val diasCompletos: Int,
    val diasMedios: Int,
    val total: Double,
    /** Lo ganado hasta hoy (en semanas cerradas, igual al total). */
    val totalHastaHoy: Double,
    val detalle: List<PayDay>,
)

data class PayrollWeek(
    val semana: String,
    val hasta: String,
    val terminada: Boolean,
    val trabajadores: List<WorkerPayWeek>,
    val total: Double,
)

/** Servicio visto por el administrador (incluye los desactivados). */
data class AdminServiceItem(val service: Service, val activo: Boolean)

data class AboutValue(val titulo: String, val texto: String)

/** Contenido de "Sobre nosotros" (editable por el administrador). */
data class AboutUs(
    val introduccion: String,
    val mision: String,
    val vision: String,
    val valores: List<AboutValue>,
)
