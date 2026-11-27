package com.javn.carwash.domain.model

/** Notificación del usuario (Fase 7). Se llama AppNotification para no chocar con android.app.Notification. */
data class AppNotification(
    val id: Int,
    val mensaje: String,
    /** Fecha tal como la manda la API; se muestra con `toDateTimeDisplay()`. */
    val fecha: String?,
    val leida: Boolean,
)
