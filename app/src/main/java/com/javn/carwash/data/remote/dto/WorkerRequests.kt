package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/** POST /api/ordenes — "Recibir vehículo": crea la orden de una cita. */
@Serializable
data class OrderCreateRequest(val idCita: Int)

/** PATCH /api/citas/{id}/estado — confirmada | cancelada | no_asistio. */
@Serializable
data class AppointmentStateRequest(val estado: String)

/**
 * POST /api/pagos. Nunca se envía el número completo de tarjeta ni el CVV:
 * solo últimos 4 dígitos, marca y la referencia de la pasarela (igual que la web).
 */
@Serializable
data class PaymentRequest(
    val idOrden: Int,
    val monto: Double,
    val metodo: String,
    val referencia: String? = null,
    val ultimos4: String? = null,
    val marcaTarjeta: String? = null,
)
