package com.javn.carwash.domain.model

/** Método de pago preferido al reservar (el cobro se hace en el local). */
enum class PaymentMethod(val label: String, val apiValue: String) {
    EFECTIVO("Efectivo", "efectivo"),
    TARJETA("Tarjeta", "tarjeta"),
    TRANSFERENCIA("Transferencia", "transferencia"),
}

/** Resultado de agendar una cita: el folio puede no venir en la respuesta. */
data class BookingConfirmation(val folio: String?)
