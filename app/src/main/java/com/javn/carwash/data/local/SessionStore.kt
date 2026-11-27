package com.javn.carwash.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.javn.carwash.core.JwtUtils
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "session")

/** Guarda el token JWT y los datos del usuario (equivale a localStorage `javn_token` / `javn_user`). */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val ID = intPreferencesKey("user_id")
        val NOMBRE = stringPreferencesKey("nombre")
        val APELLIDOS = stringPreferencesKey("apellidos")
        val CORREO = stringPreferencesKey("correo")
        val TELEFONO = stringPreferencesKey("telefono")
        val ROL = stringPreferencesKey("rol")
    }

    /** Usuario con sesión activa, o null si no hay sesión (o el token venció). */
    val user: Flow<User?> = context.sessionDataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        if (token == null || JwtUtils.isExpired(token)) null else prefs.toUser()
    }

    /** Token vigente; si ya venció, cierra la sesión y devuelve null. */
    suspend fun currentToken(): String? {
        val token = context.sessionDataStore.data.first()[Keys.TOKEN] ?: return null
        if (JwtUtils.isExpired(token)) {
            clear()
            return null
        }
        return token
    }

    suspend fun saveToken(token: String) {
        context.sessionDataStore.edit { it[Keys.TOKEN] = token }
    }

    suspend fun save(token: String, user: User) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs.putUser(user)
        }
    }

    suspend fun saveUser(user: User) {
        context.sessionDataStore.edit { it.putUser(user) }
    }

    suspend fun clear() {
        context.sessionDataStore.edit { it.clear() }
    }

    private fun Preferences.toUser() = User(
        id = this[Keys.ID],
        nombre = this[Keys.NOMBRE].orEmpty(),
        apellidos = this[Keys.APELLIDOS].orEmpty(),
        correo = this[Keys.CORREO].orEmpty(),
        telefono = this[Keys.TELEFONO],
        rol = Role.fromApi(this[Keys.ROL]),
    )

    private fun androidx.datastore.preferences.core.MutablePreferences.putUser(user: User) {
        if (user.id != null) this[Keys.ID] = user.id else remove(Keys.ID)
        this[Keys.NOMBRE] = user.nombre
        this[Keys.APELLIDOS] = user.apellidos
        this[Keys.CORREO] = user.correo
        if (user.telefono != null) this[Keys.TELEFONO] = user.telefono else remove(Keys.TELEFONO)
        this[Keys.ROL] = user.rol.name.lowercase()
    }
}
