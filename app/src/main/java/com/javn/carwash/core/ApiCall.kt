package com.javn.carwash.core

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/** Error "listo para mostrar": su mensaje se puede enseñar tal cual al usuario. */
class ApiException(message: String, val code: Int? = null) : Exception(message)

/**
 * Ejecuta una llamada de red y devuelve un [Result] con un [ApiException] legible
 * (mensaje del servidor, sin conexión, respuesta inesperada, etc.).
 */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: ApiException) {
    Result.failure(e)
} catch (e: HttpException) {
    Result.failure(ApiException(e.serverMessage() ?: "Error ${e.code()}", e.code()))
} catch (e: IOException) {
    Result.failure(ApiException("No se pudo conectar con el servidor"))
} catch (e: SerializationException) {
    Result.failure(ApiException("Respuesta inesperada del servidor"))
} catch (e: Exception) {
    Result.failure(ApiException(e.message ?: "Error inesperado"))
}

/** La API responde errores como { "message": "..." } o { "error": "..." }. */
private fun HttpException.serverMessage(): String? = try {
    val body = response()?.errorBody()?.string().orEmpty()
    Json.parseToJsonElement(body).asObject()?.string("message", "error", "mensaje")
} catch (e: Exception) {
    null
}
