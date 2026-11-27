package com.javn.carwash.domain.model

import com.javn.carwash.core.normalized

/** Usuario tal como lo ve el administrador (Fase 9). */
data class AdminUser(
    val id: Int,
    val nombre: String,
    val apellidos: String,
    val correo: String,
    val telefono: String?,
    val rol: Role,
    val activo: Boolean,
) {
    val nombreCompleto: String get() = "$nombre $apellidos".trim()
}

/** Pago de una orden. */
data class Payment(
    val id: Int,
    val idOrden: Int?,
    val monto: Double?,
    val metodo: String,
    val estado: String,
    val fecha: String?,
    val referencia: String?,
) {
    /** "pendiente", "pagado", "rechazado", "reembolsado"... normalizado para comparar. */
    val estadoClave: String get() = estado.normalized()
    val estadoLegible: String get() = estado.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }
}

/** Cifras del panel; null = esa consulta falló (se muestra "—", como la web con allSettled). */
data class DashboardStats(
    val usuariosActivos: Int?,
    val citasHoy: Int?,
    val ordenesAbiertas: Int?,
    val cobrado: Double?,
)

val USER_ROLES = listOf("cliente", "trabajador", "administrador")

/** Roles que se gestionan en "Usuarios"; los trabajadores están en "Equipo". */
val ADMIN_USER_ROLES = listOf("cliente", "administrador")
val WORK_SHIFTS = listOf("matutino", "vespertino", "mixto")
val PAYMENT_STATES = listOf("pendiente", "pagado", "rechazado", "reembolsado")
