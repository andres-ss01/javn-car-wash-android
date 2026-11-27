package com.javn.carwash.domain.model

/*
 * Fase 10: portada del administrador (clima y personal de hoy) y cronograma semanal.
 * Vienen de /api/panel/hoy y /api/cronograma (Fase 11 del backend).
 */

/** Clima del día; las probabilidades de lluvia van en % (null = sin dato). */
data class WeatherToday(
    val probLluvia: Int?,
    val probMatutino: Int?,
    val probVespertino: Int?,
    val tempMax: Double?,
    val precipitacionMm: Double?,
) {
    /** La probabilidad más alta conocida del día (general o de algún turno). */
    val maxProb: Int? get() = listOfNotNull(probLluvia, probMatutino, probVespertino).maxOrNull()
}

/** Lavados esperados y lavadores de un turno ("matutino" | "vespertino"). */
data class ShiftForecast(
    val turno: String,
    val probLluvia: Int?,
    val lavadosEstimados: Double?,
    val necesarios: Int?,
    val programados: Int?,
    /** Fase 13: "modelo-v1" (machine learning) o "reglas-v1"; null si la API no lo manda. */
    val metodo: String? = null,
) {
    val etiqueta: String get() = shiftLabel(turno)
    val usaModelo: Boolean get() = metodo?.startsWith("modelo") == true
    val faltan: Boolean get() = necesarios != null && programados != null && programados < necesarios
}

/** GET /api/panel/hoy */
data class TodayPanel(
    val fecha: String?,
    val cerrado: Boolean,
    val clima: WeatherToday?,
    val turnos: List<ShiftForecast>,
    val sugerenciasPendientes: Int,
)

/** Estado de un trabajador en una fecha, tal como lo calcula la API. */
enum class DayStatus(val api: String, val label: String, val works: Boolean) {
    TRABAJA("trabaja", "Trabaja", true),
    DESCANSA("descansa", "Descansa (plantilla)", false),
    DESCANSA_CLIMA("descansa_clima", "Descansa por clima", false),
    DESCANSA_PUNTUAL("descansa_puntual", "Descansa solo ese día", false),
    AUSENTE("ausente", "Ausente", false),
    TRABAJA_EXTRA("trabaja_extra", "Día extra", true);

    companion object {
        fun fromApi(value: String?): DayStatus =
            entries.firstOrNull { it.api == value?.trim()?.lowercase() } ?: TRABAJA
    }
}

/** Excepción de una fecha: "descansa" | "trabaja" | "ausente". */
val EXCEPTION_STATES = listOf("descansa", "trabaja", "ausente")

data class ScheduleDay(
    val fecha: String,
    /** 1 = lunes … 7 = domingo */
    val dia: Int,
    val estado: DayStatus,
    /** "admin" | "sugerencia" | "trabajador"; null = sin excepción (rige la plantilla). */
    val origenExcepcion: String?,
    val nota: String?,
) {
    val tieneExcepcion: Boolean get() = origenExcepcion != null

    /** Estado de la excepción para la API ("descansa" | "trabaja" | "ausente"), o null si no hay. */
    val excepcionApi: String?
        get() = if (!tieneExcepcion) null else when (estado) {
            DayStatus.AUSENTE -> "ausente"
            DayStatus.TRABAJA_EXTRA -> "trabaja"
            else -> "descansa"
        }
}

data class ScheduleWorker(
    val id: Int,
    val nombre: String,
    /** "matutino" | "vespertino" | "mixto" */
    val turno: String?,
    /** día de la semana (1..7) -> trabaja según la plantilla */
    val plantilla: Map<Int, Boolean>,
    val dias: List<ScheduleDay>,
) {
    /** Turnos que cubre: el mixto cuenta en los dos. */
    val turnosQueCubre: List<String>
        get() = when (turno) {
            "mixto" -> listOf("matutino", "vespertino")
            else -> listOfNotNull(turno)
        }
}

data class ScheduleDayInfo(val fecha: String, val dia: Int, val cerrado: Boolean)

/** Lavadores necesarios por turno según la predicción (vacío si aún no se calculó). */
data class ScheduleSummary(val fecha: String, val cerrado: Boolean, val vienen: Int, val necesarios: Map<String, Int>)

data class WeekSchedule(
    val desde: String,
    val hasta: String,
    val dias: List<ScheduleDayInfo>,
    val trabajadores: List<ScheduleWorker>,
    val resumen: List<ScheduleSummary>,
) {
    /** Cuántos cubren cada turno en el día `index` (0 = lunes). */
    fun coverage(index: Int): Map<String, Int> {
        val working = trabajadores.filter { it.dias.getOrNull(index)?.estado?.works == true }
        return listOf("matutino", "vespertino").associateWith { shift -> working.count { shift in it.turnosQueCubre } }
    }

    /** true si algún turno del día queda por debajo de lo necesario. */
    fun isShort(index: Int): Boolean {
        val needed = resumen.getOrNull(index)?.necesarios ?: return false
        val have = coverage(index)
        return needed.any { (shift, n) -> (have[shift] ?: 0) < n }
    }
}

fun shiftLabel(turno: String?): String = when (turno) {
    "matutino" -> "Mañana"
    "vespertino" -> "Tarde"
    "mixto" -> "Mixto"
    else -> turno.orEmpty()
}

// ---- Fase 12: sugerencias para el trabajador ----

/** Sugerencia de descansar (poca demanda / lluvia) o de trabajar (refuerzo voluntario). */
data class Suggestion(
    val id: Int,
    val fecha: String,
    /** "descansar" | "trabajar" */
    val tipo: String,
    val motivo: String,
    /** "pendiente" | "aceptada" | "rechazada" | "expirada" */
    val estado: String,
) {
    val isRest: Boolean get() = tipo == "descansar"
    val isPending: Boolean get() = estado == "pendiente"
}
