package com.javn.carwash.data.repository

import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.parseDateTime
import com.javn.carwash.core.toItemList
import com.javn.carwash.data.mapper.toNotification
import com.javn.carwash.data.mapper.unreadCount
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.domain.model.AppNotification
import javax.inject.Inject
import javax.inject.Singleton

/** Fase 7: notificaciones del usuario (/api/notificaciones). */
@Singleton
class NotificationRepository @Inject constructor(
    private val api: ApiService,
) {
    /** Todas las notificaciones, las más recientes primero (si la fecha no se entiende, se respeta el orden de la API). */
    suspend fun getNotifications(): Result<List<AppNotification>> = apiCall {
        api.notifications(null)
            .toItemList()
            .mapNotNull { it.asObject()?.toNotification() }
            .sortedByDescending { parseDateTime(it.fecha) }
    }

    /** Cantidad de no leídas (para el contador de la campana). */
    suspend fun getUnreadCount(): Result<Int> = apiCall {
        api.notifications(false).unreadCount()
    }

    suspend fun markRead(id: Int): Result<Unit> = apiCall { api.markNotificationRead(id) }

    suspend fun markAllRead(): Result<Unit> = apiCall { api.markAllNotificationsRead() }
}
