package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val correo: String,
    val contrasena: String,
)

/** El registro siempre crea un usuario con rol "cliente". */
@Serializable
data class RegisterRequest(
    val nombre: String,
    val apellidos: String,
    val telefono: String,
    val correo: String,
    val contrasena: String,
)

/** PATCH /api/usuarios/{id}: datos que el usuario puede editar en su perfil. */
@Serializable
data class UserUpdateRequest(
    val nombre: String,
    val apellidos: String,
    val telefono: String,
)
