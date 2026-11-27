package com.javn.carwash.domain.model

/*
 * Modelo de machine learning de la demanda (Fase 13), tal como lo ve el administrador.
 * Viene de GET /api/modelo y POST /api/modelo/entrenar.
 */

/** Lo que aprendió el modelo de una variable: `factor` multiplica la demanda (0.7 = −30 %). */
data class ModelEffect(val variable: String, val factor: Double, val texto: String) {
    val percent: Int get() = Math.round((factor - 1) * 100).toInt()

    /** Nombre corto para mostrar. */
    val label: String
        get() = when (variable) {
            "base" -> "Historial del mismo día"
            "vespertino" -> "Turno de la tarde"
            "lluvia" -> "Probabilidad de lluvia"
            "precipitacion" -> "Lluvia pronosticada (mm)"
            "temperatura" -> "Temperatura"
            "agendadas" -> "Citas ya agendadas"
            "finDeSemana" -> "Fin de semana"
            "quincena" -> "Quincena"
            "festivo" -> "Día festivo"
            else -> variable
        }
}

/** Un entrenamiento guardado en el historial. */
data class ModelRun(
    val id: Int,
    val entrenado: String?,
    val muestras: Int,
    val desde: String?,
    val hasta: String?,
    /** Error medio (lavados por turno) en las fechas de prueba. */
    val maeModelo: Double?,
    val maeReglas: Double?,
    val activo: Boolean,
    val motivo: String?,
) {
    /** Cuánto menos se equivoca que las reglas (0.3 = 30 %). */
    val mejora: Double?
        get() = if (maeModelo != null && maeReglas != null && maeReglas > 0) (maeReglas - maeModelo) / maeReglas else null
}

data class ModelStatus(
    /** true = las predicciones las hace el modelo; false = las reglas. */
    val usandoModelo: Boolean,
    val apagadoPorConfig: Boolean,
    val activo: ModelRun?,
    val efectos: List<ModelEffect>,
    val historial: List<ModelRun>,
    val minMuestras: Int?,
    val diasReentrenar: Int?,
)

/** Resultado de POST /api/modelo/entrenar. */
data class TrainResult(
    val guardado: Boolean,
    val activo: Boolean,
    val motivo: String,
    val muestras: Int,
    val minMuestras: Int?,
    val maeModelo: Double?,
    val maeReglas: Double?,
    val mejora: Double?,
    val diasAbiertos: Int?,
    val diasConClima: Int?,
    val efectos: List<ModelEffect>,
)
