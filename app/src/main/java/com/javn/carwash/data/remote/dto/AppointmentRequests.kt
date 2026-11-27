package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/** POST /api/citas — `fechaHoraInicio` va como "YYYY-MM-DD HH:mm". */
@Serializable
data class AppointmentRequest(
    val idVehiculo: Int,
    val fechaHoraInicio: String,
    val servicios: List<Int>,
    val notas: String,
)
