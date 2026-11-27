package com.javn.carwash.domain.model

enum class Role {
    CLIENTE, TRABAJADOR, ADMINISTRADOR;

    companion object {
        fun fromApi(value: String?): Role = when (value?.trim()?.lowercase()) {
            "administrador", "admin" -> ADMINISTRADOR
            "trabajador" -> TRABAJADOR
            else -> CLIENTE
        }
    }
}

data class User(
    val id: Int?,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val telefono: String?,
    val rol: Role,
) {
    val nombreCompleto: String get() = "$nombre $apellidos".trim()
}
