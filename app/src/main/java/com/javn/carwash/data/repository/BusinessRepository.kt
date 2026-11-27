package com.javn.carwash.data.repository

import com.javn.carwash.core.ApiException
import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.int
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toAboutUs
import com.javn.carwash.data.mapper.toAdminServiceItem
import com.javn.carwash.data.mapper.toPayrollWeek
import com.javn.carwash.data.mapper.toWorkerInfo
import com.javn.carwash.data.mapper.toWorkerPayWeek
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.AboutUsRequest
import com.javn.carwash.data.remote.dto.AboutValueDto
import com.javn.carwash.data.remote.dto.PayRateRequest
import com.javn.carwash.data.remote.dto.ServicePriceRequest
import com.javn.carwash.data.remote.dto.ServiceRequest
import com.javn.carwash.data.remote.dto.StaffProfile
import com.javn.carwash.data.remote.dto.UserCreateRequest
import com.javn.carwash.data.remote.dto.WorkerUpdateRequest
import com.javn.carwash.domain.model.AboutUs
import com.javn.carwash.domain.model.AdminServiceItem
import com.javn.carwash.domain.model.PayrollWeek
import com.javn.carwash.domain.model.VehicleType
import com.javn.carwash.domain.model.WorkerInfo
import com.javn.carwash.domain.model.WorkerPayWeek
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Datos del trabajador que pide el formulario de alta / edición. */
data class WorkerDraft(
    val nombre: String,
    val apellidos: String,
    val telefono: String,
    val correo: String,
    val contrasena: String,
    val rfc: String,
    val curp: String,
    val turno: String,
    val pagoDia: Double,
)

/** Equipo (trabajadores y nómina), servicios con precios y "Sobre nosotros". */
@Singleton
class BusinessRepository @Inject constructor(
    private val api: ApiService,
    private val catalog: CatalogRepository,
) {
    // ---- Trabajadores ----

    suspend fun getWorkers(): Result<List<WorkerInfo>> = apiCall {
        coroutineScope {
            val users = async { api.users("trabajador", null).toItemList() }
            // Sin la migración 005 no hay pagos: se muestran los trabajadores igual
            val rates = async {
                runCatching {
                    api.payRates().toItemList().mapNotNull { e ->
                        val o = e.asObject() ?: return@mapNotNull null
                        val id = o.int("idTrabajador") ?: return@mapNotNull null
                        id to (o.double("pagoDia") ?: 0.0)
                    }.toMap()
                }.getOrDefault(emptyMap())
            }
            val pagos = rates.await()
            users.await().mapNotNull { it.asObject()?.toWorkerInfo(pagos) }
                .sortedWith(compareBy<WorkerInfo> { !it.activo }.thenBy { it.nombreCompleto.lowercase() })
        }
    }

    /** Alta completa: crea la cuenta de trabajador y luego guarda su pago por día. */
    suspend fun createWorker(d: WorkerDraft): Result<Unit> = apiCall {
        val created = api.createUserReturning(
            UserCreateRequest(
                nombre = d.nombre.trim(),
                apellidos = d.apellidos.trim(),
                telefono = d.telefono,
                correo = d.correo.trim(),
                contrasena = d.contrasena,
                rol = "trabajador",
                perfil = StaffProfile(rfc = d.rfc.trim().uppercase(), curp = d.curp.trim().uppercase(), turno = d.turno),
            ),
        )
        val id = created.asObject()?.int("id", "idUsuario")
            ?: throw ApiException("Se creó el trabajador, pero no se pudo guardar su pago por día. Edítalo para agregarlo.")
        try {
            api.setPayRate(id, PayRateRequest(d.pagoDia))
        } catch (e: Exception) {
            throw ApiException("Se creó el trabajador, pero no se guardó su pago por día. Edítalo para agregarlo.")
        }
    }

    /** Edición: datos personales, laborales y pago por día (no cambia correo ni contraseña). */
    suspend fun updateWorker(id: Int, d: WorkerDraft): Result<Unit> = apiCall {
        api.updateWorker(
            id,
            WorkerUpdateRequest(
                nombre = d.nombre.trim(),
                apellidos = d.apellidos.trim(),
                telefono = d.telefono,
                perfil = StaffProfile(rfc = d.rfc.trim().uppercase(), curp = d.curp.trim().uppercase(), turno = d.turno),
            ),
        )
        api.setPayRate(id, PayRateRequest(d.pagoDia))
    }

    // ---- Nómina ----

    suspend fun getPayrollWeek(day: LocalDate): Result<PayrollWeek> = apiCall {
        api.payrollWeek(day.toString()).asObject()?.toPayrollWeek() ?: throw ApiException("Respuesta inesperada del servidor")
    }

    /** Semanas cerradas (más recientes primero). El trabajador recibe solo las suyas. */
    suspend fun getPayrollHistory(limit: Int = 24, workerId: Int? = null): Result<List<WorkerPayWeek>> = apiCall {
        api.payrollHistory(limit, workerId).toItemList().mapNotNull { it.asObject()?.toWorkerPayWeek() }
    }

    // ---- Servicios ----

    suspend fun getAdminServices(): Result<Pair<List<AdminServiceItem>, List<VehicleType>>> = apiCall {
        val types = catalog.getVehicleTypes().getOrThrow()
        val names = types.associate { it.id to it.nombre }
        val items = api.adminServices().toItemList()
            .mapNotNull { it.asObject()?.toAdminServiceItem(names) }
            .sortedWith(compareBy<AdminServiceItem> { !it.activo }.thenBy { it.service.nombre.lowercase() })
        items to types
    }

    /** `id == null` crea; con id actualiza. `prices`: idTipoVehiculo -> precio. */
    suspend fun saveService(
        id: Int?,
        nombre: String,
        descripcion: String,
        duracionMin: Int,
        activo: Boolean,
        prices: Map<Int, Double>,
    ): Result<Unit> = apiCall {
        val body = ServiceRequest(
            nombre = nombre.trim(),
            descripcion = descripcion.trim(),
            duracionMin = duracionMin,
            activo = activo,
            precios = prices.map { (tipo, precio) -> ServicePriceRequest(tipo, precio) },
        )
        if (id == null) api.createService(body) else api.updateService(id, body)
        catalog.getServices(forceRefresh = true) // el catálogo de los clientes se actualiza
        Unit
    }

    // ---- Sobre nosotros ----

    suspend fun getAboutUs(): Result<AboutUs> = apiCall {
        api.aboutUs().asObject()?.toAboutUs() ?: throw ApiException("Respuesta inesperada del servidor")
    }

    suspend fun saveAboutUs(about: AboutUs): Result<Unit> = apiCall {
        api.updateAboutUs(
            AboutUsRequest(
                introduccion = about.introduccion.trim(),
                mision = about.mision.trim(),
                vision = about.vision.trim(),
                valores = about.valores
                    .filter { it.titulo.isNotBlank() && it.texto.isNotBlank() }
                    .map { AboutValueDto(it.titulo.trim(), it.texto.trim()) },
            ),
        )
    }
}
