package com.javn.carwash.domain.model

/** Vehículo registrado por el cliente (Fase 3). */
data class Vehicle(
    val id: Int,
    val matricula: String,
    val idTipoVehiculo: Int?,
    /** Nombre del tipo (Sedán, SUV...) o "—" si la API no lo devolvió. */
    val tipo: String,
    val marca: String,
    val modelo: String,
    val color: String?,
    val anio: Int?,
) {
    val titulo: String get() = "$marca $modelo".trim()
}
