package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Cuerpo para crear (POST) o editar (PATCH) un vehículo. Los campos nulos no se envían
 * (el Json de la app no codifica valores por defecto), así un PATCH solo manda lo que cambió.
 */
@Serializable
data class VehicleRequest(
    val matricula: String? = null,
    val idTipoVehiculo: Int? = null,
    val marca: String? = null,
    val modelo: String? = null,
    val color: String? = null,
    val anio: Int? = null,
)
