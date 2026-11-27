package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toAdminUser
import com.javn.carwash.data.mapper.toPayment
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.PaymentStateRequest
import com.javn.carwash.data.remote.dto.StaffProfile
import com.javn.carwash.data.remote.dto.UserActiveRequest
import com.javn.carwash.data.remote.dto.UserCreateRequest
import com.javn.carwash.data.remote.dto.UserUpdateRequest
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.DashboardStats
import com.javn.carwash.domain.model.Payment
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Fase 9: panel, usuarios y pagos del administrador. */
@Singleton
class AdminRepository @Inject constructor(
    private val api: ApiService,
) {
    /** Cuatro consultas en paralelo; si una falla solo esa cifra queda en null (como `allSettled` en la web). */
    suspend fun getStats(today: LocalDate): DashboardStats = coroutineScope {
        val users = async { apiCall { api.users(null, 1).toItemList().size } }
        val appointments = async { apiCall { api.appointmentsByDate(today.toString()).toItemList().size } }
        val orders = async { apiCall { api.openOrders(abiertas = true).toItemList().size } }
        val paid = async {
            apiCall { api.payments("pagado").toItemList().sumOf { it.asObject()?.double("monto") ?: 0.0 } }
        }
        DashboardStats(
            usuariosActivos = users.await().getOrNull(),
            citasHoy = appointments.await().getOrNull(),
            ordenesAbiertas = orders.await().getOrNull(),
            cobrado = paid.await().getOrNull(),
        )
    }

    // ---- Usuarios ----

    suspend fun getUsers(role: String?): Result<List<AdminUser>> = apiCall {
        api.users(role, null).toItemList()
            .mapNotNull { it.asObject()?.toAdminUser() }
            .sortedBy { it.nombreCompleto.lowercase() }
    }

    suspend fun createUser(
        nombre: String,
        apellidos: String,
        telefono: String,
        correo: String,
        contrasena: String,
        rol: String,
        rfc: String,
        curp: String,
        turno: String,
    ): Result<Unit> = apiCall {
        // Igual que la web: los clientes van sin `perfil`; el personal lleva RFC/CURP y, si es trabajador, turno.
        val profile = if (rol == "cliente") {
            null
        } else {
            StaffProfile(
                rfc = rfc.trim().uppercase().takeIf { it.isNotEmpty() },
                curp = curp.trim().uppercase().takeIf { it.isNotEmpty() },
                turno = turno.takeIf { rol == "trabajador" },
            )
        }
        api.createUser(UserCreateRequest(nombre.trim(), apellidos.trim(), telefono, correo.trim(), contrasena, rol, profile))
    }

    suspend fun updateUser(id: Int, nombre: String, apellidos: String, telefono: String): Result<Unit> = apiCall {
        api.updateUser(id, UserUpdateRequest(nombre.trim(), apellidos.trim(), telefono))
    }

    suspend fun setActive(id: Int, active: Boolean): Result<Unit> = apiCall {
        api.setUserActive(id, UserActiveRequest(if (active) 1 else 0))
    }

    suspend fun removeUser(id: Int): Result<Unit> = apiCall { api.deleteUser(id) }

    // ---- Pagos ----

    suspend fun getPayments(): Result<List<Payment>> = apiCall {
        api.payments(null).toItemList().mapNotNull { it.asObject()?.toPayment() }.sortedByDescending { it.id }
    }

    suspend fun setPaymentState(id: Int, state: String): Result<Unit> = apiCall {
        api.setPaymentState(id, PaymentStateRequest(state))
    }
}
