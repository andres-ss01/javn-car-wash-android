package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/** PUT /api/nomina/{idTrabajador}/pago */
@Serializable
data class PayRateRequest(val pagoDia: Double)

/** PATCH /api/usuarios/{id} de un trabajador: datos personales y laborales (solo administrador). */
@Serializable
data class WorkerUpdateRequest(
    val nombre: String,
    val apellidos: String,
    val telefono: String,
    val perfil: StaffProfile,
)

@Serializable
data class ServicePriceRequest(val idTipoVehiculo: Int, val precio: Double)

/** POST /api/servicios y PUT /api/servicios/{id}; `precios` reemplaza todos los precios. */
@Serializable
data class ServiceRequest(
    val nombre: String,
    val descripcion: String,
    val duracionMin: Int,
    val activo: Boolean,
    val precios: List<ServicePriceRequest>,
)

@Serializable
data class AboutValueDto(val titulo: String, val texto: String)

/** PUT /api/contenido/sobre-nosotros */
@Serializable
data class AboutUsRequest(
    val introduccion: String,
    val mision: String,
    val vision: String,
    val valores: List<AboutValueDto>,
)
