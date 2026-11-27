package com.javn.carwash.data.remote.dto

import kotlinx.serialization.Serializable

/** PUT /api/cronograma/{idTrabajador}/{dia} — cambia la plantilla semanal. */
@Serializable
data class ScheduleTemplateRequest(val trabaja: Boolean)

/** PUT /api/cronograma/{idTrabajador}/excepciones/{fecha} — estado: descansa | trabaja | ausente. */
@Serializable
data class ScheduleExceptionRequest(val estado: String, val nota: String? = null)

/** Fase 12 — PATCH /api/sugerencias/{id}: aceptada | rechazada. */
@Serializable
data class SuggestionAnswerRequest(val estado: String)

/** Fase 12 — POST /api/cronograma/ausencia: "ausente solo ese día" (sin fecha = hoy). */
@Serializable
data class AbsenceRequest(val fecha: String? = null, val nota: String? = null)
