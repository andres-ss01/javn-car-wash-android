package com.javn.carwash.domain.model

/** Orden abierta vista por el trabajador (Fase 8): estado, saldo y trabajadores asignados. */
data class WorkerOrder(
    val id: Int,
    val idCita: Int?,
    val vehiculo: String,
    val estado: String,
    val total: Double?,
    val saldo: Double?,
    val trabajadores: String?,
    val cliente: String?,
    /** Paso actual y total de pasos del seguimiento (para saber si el siguiente es el último). */
    val paso: Int? = null,
    val totalPasos: Int? = null,
) {
    /** El siguiente "Avanzar" termina el lavado. */
    val nextIsLast: Boolean get() = paso != null && totalPasos != null && paso + 1 >= totalPasos
    val hasBalance: Boolean get() = (saldo ?: 0.0) > 0.005
}

/** Métodos de pago que acepta `POST /api/pagos` (los mismos de la web). */
val PAYMENT_METHODS = listOf("efectivo", "tarjeta", "transferencia")
