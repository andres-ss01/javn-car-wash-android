package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toService
import com.javn.carwash.data.mapper.toVehicleType
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.domain.model.Service
import com.javn.carwash.domain.model.VehicleType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class CatalogRepository @Inject constructor(
    private val api: ApiService,
) {
    private val mutex = Mutex()
    private var servicesCache: List<Service>? = null
    private var typesCache: List<VehicleType>? = null

    /** Servicios con sus precios por tipo de vehículo. Se guarda en memoria para Inicio, Servicios y Reservar. */
    suspend fun getServices(forceRefresh: Boolean = false): Result<List<Service>> = mutex.withLock {
        val cached = servicesCache
        if (cached != null && !forceRefresh) return@withLock Result.success(cached)

        apiCall {
            coroutineScope {
                // Los tipos solo rotulan los precios: si fallan, el catálogo se muestra igual.
                val typesRequest = async { runCatching { typesCache ?: fetchTypes() }.getOrNull() }
                val servicesJson = api.services()
                val types = typesRequest.await()
                if (types != null) typesCache = types
                servicesJson.toItemList()
                    .mapNotNull { it.asObject()?.toService(types.orEmpty().associate { type -> type.id to type.nombre }) }
            }
        }.onSuccess { servicesCache = it }
    }

    /** Tipos de vehículo (sedán, SUV...) para el formulario de vehículos y para fijar precios. */
    suspend fun getVehicleTypes(forceRefresh: Boolean = false): Result<List<VehicleType>> = mutex.withLock {
        val cached = typesCache
        if (cached != null && !forceRefresh) return@withLock Result.success(cached)

        apiCall { fetchTypes() }.onSuccess { typesCache = it }
    }

    private suspend fun fetchTypes(): List<VehicleType> =
        api.vehicleTypes().toItemList().mapNotNull { it.asObject()?.toVehicleType() }
}
