package com.javn.carwash.data.mapper

import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.int
import com.javn.carwash.core.obj
import com.javn.carwash.core.string
import com.javn.carwash.domain.model.DayStatus
import com.javn.carwash.domain.model.ScheduleDay
import com.javn.carwash.domain.model.ScheduleDayInfo
import com.javn.carwash.domain.model.ScheduleSummary
import com.javn.carwash.domain.model.ScheduleWorker
import com.javn.carwash.domain.model.ShiftForecast
import com.javn.carwash.domain.model.Suggestion
import com.javn.carwash.domain.model.TodayPanel
import com.javn.carwash.domain.model.WeatherToday
import com.javn.carwash.domain.model.WeekSchedule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Fase 10: JSON de /api/panel/hoy y /api/cronograma -> modelos de dominio. */

private fun JsonObject.flag(key: String): Boolean? = when (string(key)?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

private fun JsonObject.array(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.mapNotNull { it.asObject() } ?: emptyList()

private fun JsonObject.toWeather(): WeatherToday {
    val turnos = obj("turnos")
    return WeatherToday(
        probLluvia = int("probLluvia", "prob_lluvia"),
        probMatutino = turnos?.obj("matutino")?.int("probLluvia") ?: int("prob_lluvia_mat"),
        probVespertino = turnos?.obj("vespertino")?.int("probLluvia") ?: int("prob_lluvia_vesp"),
        tempMax = double("tempMax", "temp_max"),
        precipitacionMm = double("precipitacionMm", "precipitacion_mm"),
    )
}

fun JsonObject.toTodayPanel(): TodayPanel = TodayPanel(
    fecha = string("fecha"),
    cerrado = flag("cerrado") ?: false,
    clima = obj("clima")?.toWeather(),
    turnos = array("turnos").map {
        ShiftForecast(
            turno = it.string("turno").orEmpty(),
            probLluvia = it.int("probLluvia"),
            lavadosEstimados = it.double("lavadosEstimados"),
            necesarios = it.int("necesarios"),
            programados = it.int("programados"),
            metodo = it.string("metodo"),
        )
    },
    sugerenciasPendientes = int("sugerenciasPendientes") ?: 0,
)

fun JsonObject.toSuggestion(): Suggestion? {
    val id = int("id", "idSugerencia") ?: return null
    return Suggestion(
        id = id,
        fecha = string("fecha").orEmpty().take(10),
        tipo = string("tipo").orEmpty(),
        motivo = string("motivo").orEmpty(),
        estado = string("estado").orEmpty(),
    )
}

fun JsonObject.toWeekSchedule(): WeekSchedule = WeekSchedule(
    desde = string("desde").orEmpty(),
    hasta = string("hasta").orEmpty(),
    dias = array("dias").map {
        ScheduleDayInfo(
            fecha = it.string("fecha").orEmpty(),
            dia = it.int("dia") ?: 0,
            cerrado = it.flag("cerrado") ?: false,
        )
    },
    trabajadores = array("trabajadores").mapNotNull { w ->
        val id = w.int("id") ?: return@mapNotNull null
        val plantilla = w.obj("plantilla")
        ScheduleWorker(
            id = id,
            nombre = w.string("nombre").orEmpty().trim(),
            turno = w.string("turno"),
            plantilla = (1..7).associateWith { plantilla?.flag(it.toString()) ?: true },
            dias = w.array("dias").map { d ->
                val excepcion = d.obj("excepcion")
                ScheduleDay(
                    fecha = d.string("fecha").orEmpty(),
                    dia = d.int("dia") ?: 0,
                    estado = DayStatus.fromApi(d.string("estado")),
                    origenExcepcion = excepcion?.string("origen"),
                    nota = excepcion?.string("nota"),
                )
            },
        )
    },
    resumen = array("resumen").map { r ->
        val necesarios = r.obj("necesarios")
        ScheduleSummary(
            fecha = r.string("fecha").orEmpty(),
            cerrado = r.flag("cerrado") ?: false,
            vienen = r.int("vienen") ?: 0,
            necesarios = necesarios?.keys?.mapNotNull { k -> necesarios.int(k)?.let { k to it } }?.toMap() ?: emptyMap(),
        )
    },
)
