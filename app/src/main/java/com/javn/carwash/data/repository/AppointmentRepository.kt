package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.extractId
import com.javn.carwash.data.mapper.normalizeOpenDays
import com.javn.carwash.data.mapper.toAppointment
import com.javn.carwash.data.mapper.toScheduleDay
import com.javn.carwash.data.mapper.toSlots
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.AppointmentRequest
import com.javn.carwash.domain.model.Appointment
import com.javn.carwash.domain.model.BookingConfirmation
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Fase 4: horarios, disponibilidad y creación de citas. Fase 5: historial y cancelación. */
@Singleton
class AppointmentRepository @Inject constructor(
    private val api: ApiService,
) {
    /** Días en que el negocio abre (1 = lunes ... 7 = domingo). Vacío = la API no dijo, no se bloquea nada. */
    suspend fun getOpenDays(): Result<Set<Int>> = apiCall {
        normalizeOpenDays(api.schedules().toItemList().mapNotNull { it.asObject()?.toScheduleDay() })
    }

    /** Horas "HH:mm" libres para ese día con los servicios elegidos. */
    suspend fun getAvailability(date: LocalDate, serviceIds: Collection<Int>): Result<List<String>> = apiCall {
        // LocalDate.toString() ya es "YYYY-MM-DD".
        api.availability(date.toString(), serviceIds.joinToString(",")).toSlots()
    }

    suspend fun create(request: AppointmentRequest): Result<BookingConfirmation> = apiCall {
        val folio = api.createAppointment(request)?.extractId(
            "idCita", "id_cita", "id",
            wrapperKeys = listOf("data", "cita"),
        )
        BookingConfirmation(folio = folio?.toString())
    }

    /** Citas del usuario, de la más reciente a la más antigua (las fechas ilegibles quedan al final). */
    suspend fun getAppointments(): Result<List<Appointment>> = apiCall {
        api.appointments().toItemList()
            .mapNotNull { it.asObject()?.toAppointment() }
            .sortedWith(compareByDescending<Appointment> { it.fecha })
    }

    /** Si el servidor la rechaza (p. ej. ya no es cancelable) su mensaje llega tal cual al usuario. */
    suspend fun cancel(id: Int): Result<Unit> = apiCall {
        api.cancelAppointment(id)
    }
}
