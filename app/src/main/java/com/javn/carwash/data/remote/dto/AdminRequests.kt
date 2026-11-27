package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/** Datos extra del personal (la web los manda dentro de `perfil`). */
@Serializable
data class StaffProfile(
    val rfc: String? = null,
    val curp: String? = null,
    val turno: String? = null,
)

/** POST /api/usuarios (solo administrador). Los clientes van sin `perfil`. */
@Serializable
data class UserCreateRequest(
    val nombre: String,
    val apellidos: String,
    val telefono: String,
    val correo: String,
    val contrasena: String,
    val rol: String,
    val perfil: StaffProfile? = null,
)

/** PATCH /api/usuarios/{id} para activar (1) o desactivar (0). */
@Serializable
data class UserActiveRequest(val activo: Int)

/** PATCH /api/pagos/{id}/estado — pagado | rechazado | reembolsado. */
@Serializable
data class PaymentStateRequest(val estado: String)

/** POST /api/ordenes/{id}/trabajadores */
@Serializable
data class AssignWorkerRequest(val idTrabajador: Int)
