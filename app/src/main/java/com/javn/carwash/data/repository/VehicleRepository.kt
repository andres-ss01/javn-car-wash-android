package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.extractId
import com.javn.carwash.data.mapper.toVehicle
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.VehicleRequest
import com.javn.carwash.domain.model.Vehicle
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Fase 3: CRUD de los vehículos del cliente (/api/vehiculos). */
@Singleton
class VehicleRepository @Inject constructor(
    private val api: ApiService,
    private val catalog: CatalogRepository,
) {
    suspend fun getVehicles(): Result<List<Vehicle>> = apiCall {
        coroutineScope {
            // Los tipos completan el nombre del tipo si la API solo manda su id.
            val typesRequest = async { catalog.getVehicleTypes().getOrNull().orEmpty() }
            val json = api.vehicles()
            val types = typesRequest.await()
            json.toItemList().mapNotNull { it.asObject()?.toVehicle(types) }
        }
    }

    /** Devuelve el id del vehículo creado si la API lo incluye en su respuesta. */
    suspend fun create(request: VehicleRequest): Result<Int?> = apiCall {
        api.createVehicle(request)?.extractId(
            "idVehiculo", "id_vehiculo", "vehiculoId", "id",
            wrapperKeys = listOf("data", "vehiculo"),
        )
    }

    suspend fun update(id: Int, request: VehicleRequest): Result<Unit> = apiCall {
        api.updateVehicle(id, request)
    }

    /** La API rechaza borrar un vehículo que ya tiene citas; su mensaje llega tal cual al usuario. */
    suspend fun delete(id: Int): Result<Unit> = apiCall {
        api.deleteVehicle(id)
    }
}
