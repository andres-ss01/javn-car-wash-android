package com.javn.carwash.data.repository

import com.javn.carwash.core.ApiException
import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.string
import com.javn.carwash.data.local.SessionStore
import com.javn.carwash.data.mapper.toUser
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.data.remote.dto.LoginRequest
import com.javn.carwash.data.remote.dto.RegisterRequest
import com.javn.carwash.data.remote.dto.UserUpdateRequest
import com.javn.carwash.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonElement

@Singleton
class AuthRepository @Inject constructor(
    private val api: ApiService,
    private val session: SessionStore,
) {
    /** Usuario con sesión activa (null = invitado). */
    val user: Flow<User?> = session.user

    suspend fun login(correo: String, contrasena: String): Result<User> = apiCall {
        val body = api.login(LoginRequest(correo, contrasena)).asObject()
            ?: throw ApiException("Respuesta inesperada del servidor")
        val token = body.string("token")
            ?: throw ApiException("El servidor no devolvió un token")

        val user = body.extractUser() ?: run {
            // Si el login no trae el usuario, se pide a /auth/me con el token recién guardado.
            session.saveToken(token)
            api.me().extractUser() ?: throw ApiException("No se pudo obtener el perfil")
        }
        session.save(token, user)
        user
    }

    suspend fun register(
        nombre: String,
        apellidos: String,
        telefono: String,
        correo: String,
        contrasena: String,
    ): Result<Unit> = apiCall {
        api.register(RegisterRequest(nombre, apellidos, telefono, correo, contrasena))
    }

    suspend fun logout() = session.clear()

    // ---- Fase 7: perfil ----

    /**
     * Pide /auth/me y guarda el resultado en la sesión. Si la respuesta no trae el rol, el id o el
     * teléfono, se conservan los de la sesión (para no degradar, por ejemplo, a un trabajador a cliente).
     */
    suspend fun refreshProfile(): Result<User> = apiCall {
        val root = api.me().asObject() ?: throw ApiException("Respuesta inesperada del servidor")
        val data = (root["usuario"] ?: root["user"] ?: root["data"]).asObject() ?: root
        val parsed = data.toUser()
        if (parsed.correo.isBlank()) throw ApiException("No se pudo obtener el perfil")

        val current = session.user.first()
        val merged = parsed.copy(
            id = parsed.id ?: current?.id,
            telefono = parsed.telefono ?: current?.telefono,
            rol = if (data.string("rol", "role") != null) parsed.rol else current?.rol ?: parsed.rol,
        )
        // Si mientras tanto se cerró la sesión, no se vuelve a escribir el usuario.
        if (session.currentToken() != null) session.saveUser(merged)
        merged
    }

    /** PATCH /usuarios/{id} con los datos editables; al terminar actualiza el usuario guardado. */
    suspend fun updateProfile(nombre: String, apellidos: String, telefono: String): Result<User> = apiCall {
        val current = session.user.first() ?: throw ApiException("Tu sesión expiró. Inicia sesión de nuevo.")
        val id = current.id ?: throw ApiException("No se pudo identificar tu cuenta")

        api.updateUser(id, UserUpdateRequest(nombre = nombre, apellidos = apellidos, telefono = telefono))

        val updated = current.copy(nombre = nombre, apellidos = apellidos, telefono = telefono)
        if (session.currentToken() != null) session.saveUser(updated)
        updated
    }

    /** El usuario puede venir en { usuario }, { user }, { data } o en la raíz. */
    private fun JsonElement.extractUser(): User? {
        val root = asObject() ?: return null
        val inner = (root["usuario"] ?: root["user"] ?: root["data"]).asObject()
        return (inner ?: root.takeIf { it.string("correo", "email") != null })?.toUser()
    }
}
