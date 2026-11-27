package com.javn.carwash.data.mapper

import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.int
import com.javn.carwash.core.obj
import com.javn.carwash.core.string
import com.javn.carwash.domain.model.AboutUs
import com.javn.carwash.domain.model.AboutValue
import com.javn.carwash.domain.model.AdminServiceItem
import com.javn.carwash.domain.model.PayDay
import com.javn.carwash.domain.model.PayrollWeek
import com.javn.carwash.domain.model.WorkerInfo
import com.javn.carwash.domain.model.WorkerPayWeek
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Equipo, nómina, servicios del administrador y "Sobre nosotros". */

private fun JsonObject.flag(key: String): Boolean? = when (string(key)?.lowercase()) {
    "true", "1" -> true
    "false", "0" -> false
    else -> null
}

private fun JsonObject.objects(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.mapNotNull { it.asObject() } ?: emptyList()

fun JsonObject.toWorkerInfo(pagos: Map<Int, Double>): WorkerInfo? {
    val id = int("idUsuario", "id") ?: return null
    val perfil = obj("perfil")
    return WorkerInfo(
        id = id,
        nombre = string("nombre").orEmpty(),
        apellidos = string("apellidos").orEmpty(),
        correo = string("correo").orEmpty(),
        telefono = string("telefono"),
        activo = flag("activo") ?: true,
        turno = perfil?.string("turno") ?: string("turno"),
        rfc = perfil?.string("rfc") ?: string("rfc"),
        curp = perfil?.string("curp") ?: string("curp"),
        pagoDia = pagos[id],
    )
}

private fun JsonObject.toPayDay(): PayDay = PayDay(
    fecha = string("fecha").orEmpty().take(10),
    estado = string("estado").orEmpty(),
    factor = double("factor") ?: 0.0,
    monto = double("monto") ?: 0.0,
    futuro = flag("futuro") ?: false,
)

fun JsonObject.toWorkerPayWeek(): WorkerPayWeek? {
    val id = int("idTrabajador") ?: return null
    val total = double("total") ?: 0.0
    return WorkerPayWeek(
        idTrabajador = id,
        nombre = string("nombre").orEmpty(),
        semana = string("semana").orEmpty().take(10),
        cerrada = flag("cerrada") ?: false,
        pagoDia = double("pagoDia") ?: 0.0,
        diasCompletos = int("diasCompletos") ?: 0,
        diasMedios = int("diasMedios") ?: 0,
        total = total,
        totalHastaHoy = double("totalHastaHoy") ?: total,
        detalle = objects("detalle").map { it.toPayDay() },
    )
}

fun JsonObject.toPayrollWeek(): PayrollWeek = PayrollWeek(
    semana = string("semana").orEmpty().take(10),
    hasta = string("hasta").orEmpty().take(10),
    terminada = flag("terminada") ?: false,
    trabajadores = objects("trabajadores").mapNotNull { it.toWorkerPayWeek() },
    total = double("total") ?: 0.0,
)

fun JsonObject.toAdminServiceItem(types: Map<Int, String>): AdminServiceItem? {
    val service = toService(types) ?: return null
    return AdminServiceItem(service = service, activo = flag("activo") ?: true)
}

fun JsonObject.toAboutUs(): AboutUs = AboutUs(
    introduccion = string("introduccion").orEmpty(),
    mision = string("mision").orEmpty(),
    vision = string("vision").orEmpty(),
    valores = objects("valores").map { AboutValue(it.string("titulo").orEmpty(), it.string("texto").orEmpty()) },
)
