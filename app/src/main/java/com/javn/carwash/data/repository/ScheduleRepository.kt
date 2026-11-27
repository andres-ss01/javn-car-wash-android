package com.javn.carwash.data.repository

import com.javn.carwash.core.ApiException
import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toSuggestion
import com.javn.carwash.data.mapper.toTodayPanel
import com.javn.carwash.data.mapper.toWeekSchedule
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.AbsenceRequest
import com.javn.carwash.data.remote.dto.ScheduleExceptionRequest
import com.javn.carwash.data.remote.dto.ScheduleTemplateRequest
import com.javn.carwash.data.remote.dto.SuggestionAnswerRequest
import com.javn.carwash.domain.model.Suggestion
import com.javn.carwash.domain.model.TodayPanel
import com.javn.carwash.domain.model.WeekSchedule
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Fase 10: portada del día (clima + personal) y cronograma semanal del administrador. */
@Singleton
class ScheduleRepository @Inject constructor(
    private val api: ApiService,
) {
    suspend fun getToday(): Result<TodayPanel> = apiCall {
        api.panelToday().asObject()?.toTodayPanel() ?: throw ApiException("Respuesta inesperada del servidor")
    }

    /** `day` puede ser cualquier día de la semana; la API devuelve de lunes a domingo. */
    suspend fun getWeek(day: LocalDate): Result<WeekSchedule> = apiCall {
        api.schedule(day.toString()).asObject()?.toWeekSchedule() ?: throw ApiException("Respuesta inesperada del servidor")
    }

    /** Plantilla: ¿trabaja los `dia` (1 = lunes … 7 = domingo)? */
    suspend fun setTemplate(workerId: Int, dia: Int, works: Boolean): Result<Unit> = apiCall {
        api.setScheduleTemplate(workerId, dia, ScheduleTemplateRequest(works))
    }

    /** Excepción de una sola fecha; `state == null` la quita y vuelve a regir la plantilla. */
    suspend fun setException(workerId: Int, fecha: String, state: String?): Result<Unit> = apiCall {
        if (state == null) {
            api.removeScheduleException(workerId, fecha)
        } else {
            api.setScheduleException(workerId, fecha, ScheduleExceptionRequest(state))
        }
    }

    // ---- Fase 12: trabajador ----

    /** Mis sugerencias desde hoy (pendientes y ya respondidas), ordenadas por fecha. */
    suspend fun getMySuggestions(): Result<List<Suggestion>> = apiCall {
        api.mySuggestions(null).toItemList().mapNotNull { it.asObject()?.toSuggestion() }.sortedBy { it.fecha }
    }

    suspend fun answerSuggestion(id: Int, accept: Boolean): Result<Unit> = apiCall {
        api.answerSuggestion(id, SuggestionAnswerRequest(if (accept) "aceptada" else "rechazada"))
    }

    /** "Ausente solo ese día"; `fecha` null = hoy (según la hora del negocio). */
    suspend fun registerAbsence(fecha: String?): Result<Unit> = apiCall {
        api.registerAbsence(AbsenceRequest(fecha = fecha))
    }

    suspend fun cancelAbsence(fecha: String): Result<Unit> = apiCall { api.cancelAbsence(fecha) }
}
