package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toAdminUser
import com.javn.carwash.data.mapper.toAppointment
import com.javn.carwash.data.mapper.toWorkerOrder
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.AppointmentStateRequest
import com.javn.carwash.data.remote.dto.AssignWorkerRequest
import com.javn.carwash.data.remote.dto.OrderCreateRequest
import com.javn.carwash.data.remote.dto.PaymentRequest
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.Appointment
import com.javn.carwash.domain.model.WorkerOrder
import javax.inject.Inject
import javax.inject.Singleton

/** Fase 8: panel del trabajador — órdenes abiertas, avanzar estado, cobrar y gestionar citas. */
@Singleton
class WorkerRepository @Inject constructor(
    private val api: ApiService,
) {
    suspend fun getOpenOrders(): Result<List<WorkerOrder>> = apiCall {
        api.openOrders(abiertas = true).toItemList().mapNotNull { it.asObject()?.toWorkerOrder() }
    }

    suspend fun advance(orderId: Int): Result<Unit> = apiCall { api.advanceOrder(orderId) }

    suspend fun charge(request: PaymentRequest): Result<Unit> = apiCall { api.createPayment(request) }

    /** Todas las citas, de la más reciente a la más antigua. */
    suspend fun getAppointments(): Result<List<Appointment>> = apiCall {
        api.appointmentsByState(null).toItemList()
            .mapNotNull { it.asObject()?.toAppointment() }
            .sortedWith(compareByDescending<Appointment> { it.fecha })
    }

    suspend fun setAppointmentState(id: Int, state: String): Result<Unit> = apiCall {
        api.setAppointmentState(id, AppointmentStateRequest(state))
    }

    /** "Recibir vehículo": crea la orden de la cita. */
    suspend fun receiveVehicle(appointmentId: Int): Result<Unit> = apiCall {
        api.createOrder(OrderCreateRequest(appointmentId))
    }

    /** Fase 9 (administrador): trabajadores activos para asignar a una orden. */
    suspend fun getActiveWorkers(): Result<List<AdminUser>> = apiCall {
        api.users("trabajador", 1).toItemList().mapNotNull { it.asObject()?.toAdminUser() }
    }

    suspend fun assignWorker(orderId: Int, workerId: Int): Result<Unit> = apiCall {
        api.assignWorker(orderId, AssignWorkerRequest(workerId))
    }
}
