package com.javn.carwash.data.repository

import com.javn.carwash.core.ApiException
import com.javn.carwash.core.apiCall
import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.int
import com.javn.carwash.core.obj
import com.javn.carwash.core.string
import com.javn.carwash.data.remote.ApiService
import com.javn.carwash.domain.model.ModelEffect
import com.javn.carwash.domain.model.ModelRun
import com.javn.carwash.domain.model.ModelStatus
import com.javn.carwash.domain.model.TrainResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private fun JsonObject.flag(key: String): Boolean? = when (string(key)?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

private fun JsonObject.objects(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.mapNotNull { it.asObject() } ?: emptyList()

private fun JsonObject.toEffects(): List<ModelEffect> = objects("efectos").map {
    ModelEffect(variable = it.string("variable").orEmpty(), factor = it.double("factor") ?: 1.0, texto = it.string("texto").orEmpty())
}

private fun JsonObject.toModelRun(): ModelRun? {
    val id = int("id", "idModelo") ?: return null
    return ModelRun(
        id = id,
        entrenado = string("entrenado"),
        muestras = int("muestras") ?: 0,
        desde = string("desde")?.take(10),
        hasta = string("hasta")?.take(10),
        maeModelo = double("maeModelo"),
        maeReglas = double("maeReglas"),
        activo = flag("activo") ?: false,
        motivo = string("motivo"),
    )
}

/** Fase 13 en la app: estado del modelo de demanda, reentrenar y volver a las reglas (administrador). */
@Singleton
class ModelRepository @Inject constructor(
    private val api: ApiService,
) {
    suspend fun getStatus(): Result<ModelStatus> = apiCall {
        val o = api.modelStatus().asObject() ?: throw ApiException("Respuesta inesperada del servidor")
        val activo = o.obj("activo")
        ModelStatus(
            usandoModelo = o.string("usando") == "modelo",
            apagadoPorConfig = o.flag("apagadoPorConfig") ?: false,
            activo = activo?.toModelRun(),
            efectos = activo?.toEffects().orEmpty(),
            historial = o.objects("historial").mapNotNull { it.toModelRun() },
            minMuestras = o.obj("config")?.int("minMuestras"),
            diasReentrenar = o.obj("config")?.int("diasReentrenar"),
        )
    }

    suspend fun train(): Result<TrainResult> = apiCall {
        val o = api.trainModel().asObject() ?: throw ApiException("Respuesta inesperada del servidor")
        TrainResult(
            guardado = o.flag("guardado") ?: false,
            activo = o.flag("activo") ?: false,
            motivo = o.string("motivo").orEmpty(),
            muestras = o.int("muestras") ?: 0,
            minMuestras = o.int("minMuestras"),
            maeModelo = o.double("maeModelo"),
            maeReglas = o.double("maeReglas"),
            mejora = o.double("mejora"),
            diasAbiertos = o.int("diasAbiertos"),
            diasConClima = o.int("diasConClima"),
            efectos = o.toEffects(),
        )
    }

    suspend fun deactivate(): Result<Unit> = apiCall { api.deactivateModel(); Unit }
}
