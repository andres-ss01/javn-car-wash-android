package com.javn.carwash.data.remote

import com.javn.carwash.data.remote.dto.AppointmentRequest
import com.javn.carwash.data.remote.dto.AppointmentStateRequest
import com.javn.carwash.data.remote.dto.AssignWorkerRequest
import com.javn.carwash.data.remote.dto.LoginRequest
import com.javn.carwash.data.remote.dto.OrderCreateRequest
import com.javn.carwash.data.remote.dto.PaymentRequest
import com.javn.carwash.data.remote.dto.PaymentStateRequest
import com.javn.carwash.data.remote.dto.UserActiveRequest
import com.javn.carwash.data.remote.dto.UserCreateRequest
import com.javn.carwash.data.remote.dto.RegisterRequest
import com.javn.carwash.data.remote.dto.ScheduleExceptionRequest
import com.javn.carwash.data.remote.dto.ScheduleTemplateRequest
import com.javn.carwash.data.remote.dto.SuggestionAnswerRequest
import com.javn.carwash.data.remote.dto.AbsenceRequest
import com.javn.carwash.data.remote.dto.AboutUsRequest
import com.javn.carwash.data.remote.dto.PayRateRequest
import com.javn.carwash.data.remote.dto.ServiceRequest
import com.javn.carwash.data.remote.dto.WorkerUpdateRequest
import com.javn.carwash.data.remote.dto.UserUpdateRequest
import com.javn.carwash.data.remote.dto.VehicleRequest
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints de la Car Wash API. Las respuestas se leen como [JsonElement] y se convierten
 * en modelos con los mappers (la API mezcla camelCase/snake_case y números como texto).
 *
 * Fase 9: administrador (usuarios, pagos, asignar trabajadores).
 */
interface ApiService {

    // ---- Fase 1: autenticación ----
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): JsonElement

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest)

    @GET("api/auth/me")
    suspend fun me(): JsonElement

    // ---- Fase 2: catálogo ----
    @GET("api/servicios")
    suspend fun services(): JsonElement

    @GET("api/tipos-vehiculo")
    suspend fun vehicleTypes(): JsonElement

    // ---- Fase 3: mis vehículos ----
    @GET("api/vehiculos")
    suspend fun vehicles(): JsonElement

    /** La respuesta puede venir vacía o con el vehículo creado (se usa para seleccionarlo al reservar). */
    @POST("api/vehiculos")
    suspend fun createVehicle(@Body body: VehicleRequest): JsonElement?

    @PATCH("api/vehiculos/{id}")
    suspend fun updateVehicle(@Path("id") id: Int, @Body body: VehicleRequest)

    @DELETE("api/vehiculos/{id}")
    suspend fun deleteVehicle(@Path("id") id: Int)

    // ---- Fase 4: reservar cita ----
    @GET("api/horarios")
    suspend fun schedules(): JsonElement

    /** `servicios` son los ids separados por coma (como en la web). */
    @GET("api/citas/disponibilidad")
    suspend fun availability(
        @Query("fecha") fecha: String,
        @Query("servicios") servicios: String,
    ): JsonElement

    @POST("api/citas")
    suspend fun createAppointment(@Body body: AppointmentRequest): JsonElement?

    // ---- Fase 5: historial de citas ----
    /** Citas del usuario con sesión (la API filtra por el token). */
    @GET("api/citas")
    suspend fun appointments(): JsonElement

    @PATCH("api/citas/{id}/cancelar")
    suspend fun cancelAppointment(@Path("id") id: Int)

    // ---- Fase 6: seguimiento de órdenes ----
    @GET("api/ordenes/estados")
    suspend fun orderStates(): JsonElement

    @GET("api/ordenes")
    suspend fun orders(): JsonElement

    @GET("api/ordenes/{id}/seguimiento")
    suspend fun orderTracking(@Path("id") id: Int): JsonElement

    // ---- Fase 7: notificaciones y perfil ----
    /** `leida = false` pide solo las no leídas; null no envía el parámetro (todas). */
    @GET("api/notificaciones")
    suspend fun notifications(@Query("leida") leida: Boolean?): JsonElement

    @PATCH("api/notificaciones/{id}/leida")
    suspend fun markNotificationRead(@Path("id") id: Int)

    @PATCH("api/notificaciones/leer-todas")
    suspend fun markAllNotificationsRead()

    @PATCH("api/usuarios/{id}")
    suspend fun updateUser(@Path("id") id: Int, @Body body: UserUpdateRequest)

    // ---- Fase 8: trabajador ----
    /** Órdenes abiertas (`abiertas=true`), como el panel de la web. */
    @GET("api/ordenes")
    suspend fun openOrders(@Query("abiertas") abiertas: Boolean): JsonElement

    /** Pasa la orden al siguiente estado; el cliente recibe una notificación. */
    @POST("api/ordenes/{id}/avanzar")
    suspend fun advanceOrder(@Path("id") id: Int)

    /** "Recibir vehículo": crea la orden de una cita. */
    @POST("api/ordenes")
    suspend fun createOrder(@Body body: OrderCreateRequest)

    @POST("api/pagos")
    suspend fun createPayment(@Body body: PaymentRequest)

    /** Todas las citas (el trabajador las ve completas); `estado` null no filtra. */
    @GET("api/citas")
    suspend fun appointmentsByState(@Query("estado") estado: String?): JsonElement

    @PATCH("api/citas/{id}/estado")
    suspend fun setAppointmentState(@Path("id") id: Int, @Body body: AppointmentStateRequest)

    // ---- Fase 9: administrador ----
    /** `rol` y `activo` (1/0) son filtros opcionales; null no los envía. */
    @GET("api/usuarios")
    suspend fun users(@Query("rol") rol: String?, @Query("activo") activo: Int?): JsonElement

    @POST("api/usuarios")
    suspend fun createUser(@Body body: UserCreateRequest)

    @PATCH("api/usuarios/{id}")
    suspend fun setUserActive(@Path("id") id: Int, @Body body: UserActiveRequest)

    /** Baja lógica: el usuario queda inactivo. */
    @DELETE("api/usuarios/{id}")
    suspend fun deleteUser(@Path("id") id: Int)

    /** Citas de un día ("YYYY-MM-DD"), para el panel. */
    @GET("api/citas")
    suspend fun appointmentsByDate(@Query("fecha") fecha: String): JsonElement

    @GET("api/pagos")
    suspend fun payments(@Query("estado") estado: String?): JsonElement

    @PATCH("api/pagos/{id}/estado")
    suspend fun setPaymentState(@Path("id") id: Int, @Body body: PaymentStateRequest)

    @POST("api/ordenes/{id}/trabajadores")
    suspend fun assignWorker(@Path("id") id: Int, @Body body: AssignWorkerRequest)

    // ---- Fase 10: portada (clima y personal de hoy) y cronograma ----
    /** Clima de hoy, lavados esperados / necesarios / programados por turno y sugerencias pendientes. */
    @GET("api/panel/hoy")
    suspend fun panelToday(): JsonElement

    /** Semana (lunes a domingo) que contiene `semana` ("YYYY-MM-DD"). */
    @GET("api/cronograma")
    suspend fun schedule(@Query("semana") semana: String): JsonElement

    /** Plantilla semanal; `dia` 1 = lunes … 7 = domingo. */
    @PUT("api/cronograma/{idTrabajador}/{dia}")
    suspend fun setScheduleTemplate(
        @Path("idTrabajador") workerId: Int,
        @Path("dia") dia: Int,
        @Body body: ScheduleTemplateRequest,
    )

    /** Excepción de una sola fecha (no cambia la plantilla). */
    @PUT("api/cronograma/{idTrabajador}/excepciones/{fecha}")
    suspend fun setScheduleException(
        @Path("idTrabajador") workerId: Int,
        @Path("fecha") fecha: String,
        @Body body: ScheduleExceptionRequest,
    )

    @DELETE("api/cronograma/{idTrabajador}/excepciones/{fecha}")
    suspend fun removeScheduleException(
        @Path("idTrabajador") workerId: Int,
        @Path("fecha") fecha: String,
    )

    // ---- Fase 12: el trabajador responde sugerencias y avisa ausencias ----
    /** Mis sugerencias desde hoy; `estado` null las trae todas. */
    @GET("api/sugerencias/mias")
    suspend fun mySuggestions(@Query("estado") estado: String?): JsonElement

    @PATCH("api/sugerencias/{id}")
    suspend fun answerSuggestion(@Path("id") id: Int, @Body body: SuggestionAnswerRequest)

    /** "Ausente solo ese día" (sin fecha = hoy). No cambia la plantilla. */
    @POST("api/cronograma/ausencia")
    suspend fun registerAbsence(@Body body: AbsenceRequest)

    @DELETE("api/cronograma/ausencia/{fecha}")
    suspend fun cancelAbsence(@Path("fecha") fecha: String)

    // ---- Equipo: trabajadores y nómina ----
    /** Alta de usuario que devuelve el usuario creado (para guardar después su pago por día). */
    @POST("api/usuarios")
    suspend fun createUserReturning(@Body body: UserCreateRequest): JsonElement

    @PATCH("api/usuarios/{id}")
    suspend fun updateWorker(@Path("id") id: Int, @Body body: WorkerUpdateRequest)

    @GET("api/nomina")
    suspend fun payrollWeek(@Query("semana") semana: String): JsonElement

    /** Semanas cerradas; `idTrabajador` solo lo usa el administrador. */
    @GET("api/nomina/historial")
    suspend fun payrollHistory(@Query("limite") limite: Int, @Query("idTrabajador") idTrabajador: Int?): JsonElement

    @GET("api/nomina/pagos")
    suspend fun payRates(): JsonElement

    @PUT("api/nomina/{idTrabajador}/pago")
    suspend fun setPayRate(@Path("idTrabajador") workerId: Int, @Body body: PayRateRequest)

    // ---- Servicios y precios (administrador) ----
    @GET("api/servicios/admin/todos")
    suspend fun adminServices(): JsonElement

    @POST("api/servicios")
    suspend fun createService(@Body body: ServiceRequest)

    @PUT("api/servicios/{id}")
    suspend fun updateService(@Path("id") id: Int, @Body body: ServiceRequest)

    // ---- Sobre nosotros ----
    @GET("api/contenido/sobre-nosotros")
    suspend fun aboutUs(): JsonElement

    @PUT("api/contenido/sobre-nosotros")
    suspend fun updateAboutUs(@Body body: AboutUsRequest)

    // ---- Modelo de demanda (machine learning, administrador) ----
    @GET("api/modelo")
    suspend fun modelStatus(): JsonElement

    @POST("api/modelo/entrenar")
    suspend fun trainModel(): JsonElement

    @POST("api/modelo/desactivar")
    suspend fun deactivateModel(): JsonElement
}
