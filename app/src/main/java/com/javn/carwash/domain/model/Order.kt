package com.javn.carwash.domain.model

/** Orden de servicio (se crea a partir de una cita) del cliente (Fase 6). */
data class Order(
    val id: Int,
    val idCita: Int?,
    val matricula: String,
    val vehiculo: String,
) {
    /** "#12 ABC-123", como los chips de la web. */
    val etiqueta: String get() = "#$id $matricula".trim()
}

/** Un cambio de estado de la orden, para el historial del seguimiento. */
data class TrackingEvent(val estado: String, val fecha: String?)

/** Estado de avance de una orden: `pasos` son los nombres de todos los estados, en orden. */
data class OrderTracking(
    val id: Int,
    val vehiculo: String,
    val estadoActual: String,
    /** Paso actual, de 1 a `pasos.size`. */
    val paso: Int,
    val pasos: List<String>,
    /** Porcentaje de avance si la API lo manda. */
    val progreso: Int?,
    val fechaInicio: String?,
    val entregaEstimada: String?,
    val trabajadores: List<String>,
    val historial: List<TrackingEvent>,
) {
    /** En el último paso ya no hay nada que refrescar. */
    val finalizada: Boolean get() = paso >= pasos.size
}
