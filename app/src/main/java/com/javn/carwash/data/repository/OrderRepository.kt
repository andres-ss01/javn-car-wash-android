package com.javn.carwash.data.repository

import com.javn.carwash.core.ApiException
import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toOrder
import com.javn.carwash.data.mapper.toStateNames
import com.javn.carwash.data.mapper.toTracking
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.domain.model.Order
import com.javn.carwash.domain.model.OrderTracking
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Fase 6: órdenes de servicio y su seguimiento (/api/ordenes). */
@Singleton
class OrderRepository @Inject constructor(
    private val api: ApiService,
) {
    private val mutex = Mutex()
    private var stepsCache: List<String>? = null

    suspend fun getOrders(): Result<List<Order>> = apiCall {
        api.orders().toItemList().mapNotNull { it.asObject()?.toOrder() }
    }

    suspend fun getTracking(orderId: Int): Result<OrderTracking> = apiCall {
        val steps = getSteps()
        api.orderTracking(orderId).toTracking(orderId, steps)
            ?: throw ApiException("Respuesta inesperada del servidor")
    }

    /**
     * Nombres de los estados en orden. Si /ordenes/estados falla se usan los 4 estados habituales,
     * para que el seguimiento no dependa de ese catálogo; en ese caso no se guarda en caché.
     */
    private suspend fun getSteps(): List<String> = mutex.withLock {
        stepsCache?.let { return@withLock it }
        val fetched = apiCall { api.orderStates().toItemList().toStateNames() }.getOrNull().orEmpty()
        if (fetched.isNotEmpty()) stepsCache = fetched
        fetched.ifEmpty { DEFAULT_STEPS }
    }

    private companion object {
        val DEFAULT_STEPS = listOf("Recepción", "En proceso", "Secado/Acabado", "Listo para entrega")
    }
}
