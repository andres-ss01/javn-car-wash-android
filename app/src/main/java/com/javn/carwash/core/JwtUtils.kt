package com.javn.carwash.core

import android.util.Base64
import kotlinx.serialization.json.Json

object JwtUtils {
    /** true si el token trae `exp` y ya venció (la web hace lo mismo en api-client.js). */
    fun isExpired(token: String, nowMillis: Long = System.currentTimeMillis()): Boolean = try {
        val payload = token.split(".")[1]
        val bytes = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val exp = Json.parseToJsonElement(String(bytes, Charsets.UTF_8)).asObject()?.double("exp")
        exp != null && exp * 1000 < nowMillis
    } catch (e: Exception) {
        false
    }
}
