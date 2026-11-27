package com.javn.carwash.data.mapper

import com.javn.carwash.core.asObject
import com.javn.carwash.core.double
import com.javn.carwash.core.int
import com.javn.carwash.core.normalized
import com.javn.carwash.core.obj
import com.javn.carwash.core.string
import com.javn.carwash.core.toItemList
import com.javn.carwash.domain.model.AdminUser
import com.javn.carwash.domain.model.AppNotification
import com.javn.carwash.domain.model.Appointment
import com.javn.carwash.domain.model.Order
import com.javn.carwash.domain.model.OrderTracking
import com.javn.carwash.domain.model.Payment
import com.javn.carwash.domain.model.PriceOption
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.Service
import com.javn.carwash.domain.model.TrackingEvent
import com.javn.carwash.domain.model.User
import com.javn.carwash.domain.model.Vehicle
import com.javn.carwash.domain.model.VehicleType
import com.javn.carwash.domain.model.WorkerOrder
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

fun JsonObject.toUser(): User = User(
    id = int("idUsuario", "id_usuario", "id"),
    nombre = string("nombre").orEmpty(),
    apellidos = string("apellidos", "apellido").orEmpty(),
    correo = string("correo", "email").orEmpty(),
    telefono = string("telefono"),
    rol = Role.fromApi(string("rol", "role")),
)

fun JsonObject.toVehicleType(): VehicleType? {
    val id = int("idTipoVehiculo", "idTipo", "id_tipo_vehiculo", "id") ?: return null
    return VehicleType(id = id, nombre = string("nombre") ?: "Tipo $id")
}

/** `types` es id -> nombre, para rotular los precios cuando la API solo manda el id del tipo. */
fun JsonObject.toService(types: Map<Int, String>): Service? {
    val id = int("idServicio", "id_servicio", "id") ?: return null
    return Service(
        id = id,
        nombre = string("nombre").orEmpty(),
        descripcion = string("descripcion").orEmpty(),
        duracionMin = int("duracionMin", "duracion_min", "duracion") ?: 0,
        precios = parsePrices(this["precios"], types, fallback = double("precio")),
    )
}

/**
 * La API puede devolver los precios como arreglo [{idTipoVehiculo, precio}], como objeto
 * {idTipo: precio} o como un único `precio` (mismo criterio que service-cards.js en la web).
 */
private fun parsePrices(
    element: JsonElement?,
    types: Map<Int, String>,
    fallback: Double?,
): List<PriceOption> = when (element) {
    is JsonArray -> element.mapNotNull { item ->
        val o = item.asObject() ?: return@mapNotNull null
        val precio = o.double("precio") ?: return@mapNotNull null
        val typeId = o.int("idTipoVehiculo", "idTipo", "id_tipo_vehiculo", "id")
        val tipo = o.string("tipo", "nombreTipo", "tipoVehiculo")
            ?: typeId?.let { types[it] ?: "Tipo $it" }
            ?: Service.GENERAL
        PriceOption(typeId, tipo, precio)
    }

    is JsonObject -> element.entries.mapNotNull { (key, value) ->
        val precio = (value as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
            ?: return@mapNotNull null
        val typeId = key.toIntOrNull()
        PriceOption(typeId, typeId?.let { types[it] } ?: "Tipo $key", precio)
    }

    else -> fallback?.let { listOf(PriceOption(null, Service.GENERAL, it)) } ?: emptyList()
}

// ---------------------------------------------------------------------------------------------
// Fase 3: vehículos
// ---------------------------------------------------------------------------------------------

/**
 * El tipo del vehículo puede venir como texto (`tipo`), como objeto (`tipo: { nombre }`), en campos
 * sueltos (`tipoVehiculo`, `nombreTipo`) o solo como id. `types` sirve para completar lo que falte.
 */
fun JsonObject.toVehicle(types: List<VehicleType>): Vehicle? {
    val id = int("idVehiculo", "id_vehiculo", "vehiculoId", "id") ?: return null
    val typeName = typeNameOrNull()
    val typeId = typeIdOrNull()
        ?: typeName?.let { name -> types.firstOrNull { it.nombre.normalized() == name.normalized() }?.id }
    return Vehicle(
        id = id,
        matricula = string("matricula").orEmpty(),
        idTipoVehiculo = typeId,
        tipo = typeName ?: typeId?.let { found -> types.firstOrNull { it.id == found }?.nombre } ?: "—",
        marca = string("marca").orEmpty(),
        modelo = string("modelo").orEmpty(),
        color = string("color")?.takeIf { it.isNotBlank() },
        anio = int("anio", "año", "year"),
    )
}

private fun JsonObject.typeNameOrNull(): String? {
    for (key in listOf("tipo", "tipoVehiculo", "nombreTipo", "tipo_vehiculo")) {
        when (val value = this[key]) {
            is JsonPrimitive -> value.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
            is JsonObject -> value.string("nombre")?.let { return it }
            else -> Unit
        }
    }
    return null
}

private fun JsonObject.typeIdOrNull(): Int? =
    int("idTipoVehiculo", "idTipo", "id_tipo_vehiculo")
        ?: obj("tipo", "tipoVehiculo")?.int("idTipoVehiculo", "idTipo", "id")

/** El id del recurso recién creado puede venir en la raíz o dentro de { data } / { <clave> }. */
fun JsonElement.extractId(vararg idKeys: String, wrapperKeys: List<String>): Int? {
    val root = asObject() ?: return null
    val candidates = listOf(root) + wrapperKeys.mapNotNull { root.obj(it) }
    return candidates.firstNotNullOfOrNull { it.int(*idKeys) }
}

// ---------------------------------------------------------------------------------------------
// Fase 4: horarios y disponibilidad
// ---------------------------------------------------------------------------------------------

private val DAY_NAMES = listOf("lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo")
private val HOUR_MINUTE = Regex("\\d{2}:\\d{2}")

/**
 * Día de la semana de un horario laboral. La API puede mandarlo como número (1-7 ó 0-6) o como
 * nombre ("Lunes"), y bajo varias claves (mismo criterio que `diaRaw()` de la web).
 * Devuelve el número tal cual venga, o 1-7 si venía como nombre.
 */
fun JsonObject.toScheduleDay(): Int? {
    val raw = string("diaSemana", "dia_semana", "dia", "diaDeLaSemana", "dia_de_semana", "numeroDia", "numero_dia")
        ?: keys
            .firstOrNull { it.contains("dia", true) && !it.contains("mes", true) && !it.contains("hora", true) }
            ?.let { string(it) }
        ?: return null
    val text = raw.trim()
    if (text.isNotEmpty() && text.all { it.isDigit() }) return text.toIntOrNull()
    val index = DAY_NAMES.indexOf(text.normalized())
    return if (index >= 0) index + 1 else null
}

/**
 * Días abiertos como 1 = lunes ... 7 = domingo. Si la API cuenta de 0 a 6 (domingo = 0) y no usa 7,
 * el 0 se toma como domingo. Lista vacía = sin información (no se bloquea ningún día).
 */
fun normalizeOpenDays(days: List<Int>): Set<Int> {
    val zeroBased = 0 in days && 7 !in days
    return days.map { if (zeroBased && it == 0) 7 else it }.filter { it in 1..7 }.toSet()
}

/** Lista de horas "HH:mm" disponibles; acepta texto u objetos y varias claves contenedoras. */
fun JsonElement.toSlots(): List<String> {
    val items = when (this) {
        is JsonArray -> this
        is JsonObject -> listOf("horarios", "slots", "disponibles", "data").firstNotNullOfOrNull { this[it] as? JsonArray }
            ?: emptyList()
        else -> emptyList()
    }
    return items
        .mapNotNull { item ->
            val text = when (item) {
                is JsonPrimitive -> item.contentOrNull
                is JsonObject -> item.string("hora", "inicio", "horaInicio", "fechaHora")
                else -> null
            }
            text?.let { HOUR_MINUTE.find(it)?.value }
        }
        .distinct()
}

// ---------------------------------------------------------------------------------------------
// Fases 5 y 6: citas, órdenes y seguimiento
// ---------------------------------------------------------------------------------------------

/**
 * Primer valor legible entre las claves: texto, o el `nombre`/`estado` de un objeto. Evita que un
 * estado que llega como objeto se muestre como "[object Object]" (misma idea que `txt()` de la web).
 */
private fun JsonObject.label(vararg keys: String): String? {
    for (key in keys) {
        when (val value = this[key]) {
            is JsonPrimitive -> value.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
            is JsonObject -> value.string("nombre", "estado", "descripcion")?.let { return it }
            else -> Unit
        }
    }
    return null
}

/**
 * Texto del vehículo: la API puede mandar `vehiculo` como objeto { marca, modelo, matricula }, como
 * texto o con campos sueltos (igual que `vehText()` de la web).
 */
private fun JsonObject.vehicleText(): String {
    val vehicle = this["vehiculo"]
    val source = (vehicle as? JsonObject) ?: this
    val base = (vehicle as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: listOf(source.string("marca"), source.string("modelo")).filter { !it.isNullOrBlank() }.joinToString(" ")
    val plate = source.string("matricula") ?: string("matricula", "vehiculoMatricula").orEmpty()
    return "$base ${if (plate.isNotEmpty() && !base.contains(plate)) plate else ""}".trim()
}

/** Nombres de los servicios de una cita, si la API los incluye (texto u objetos con `nombre`). */
private fun JsonObject.serviceNames(): List<String> =
    (this["servicios"] as? JsonArray).orEmpty().mapNotNull { item ->
        val name = when (item) {
            is JsonPrimitive -> item.contentOrNull
            is JsonObject -> item.string("nombre", "servicio")
            else -> null
        }
        name?.takeIf { it.isNotBlank() }
    }

fun JsonObject.toAppointment(): Appointment? {
    val id = int("idCita", "id_cita", "id") ?: return null
    return Appointment(
        id = id,
        fechaHoraInicio = string("fechaHoraInicio", "fecha_hora_inicio"),
        vehiculo = vehicleText().ifBlank { "Vehículo" },
        estado = label("estado") ?: "—",
        total = double("total", "totalEstimado", "total_estimado"),
        servicios = serviceNames(),
        cliente = peopleText("cliente", "clienteNombre"),
    )
}

fun JsonObject.toOrder(): Order? {
    val id = int("idOrden", "id_orden", "id") ?: return null
    return Order(
        id = id,
        idCita = int("idCita", "id_cita"),
        matricula = string("matricula", "vehiculoMatricula") ?: obj("vehiculo")?.string("matricula").orEmpty(),
        vehiculo = vehicleText(),
    )
}

/** Nombres de los estados de una orden, ordenados por su campo `orden` (Recepción, En proceso...). */
fun List<JsonElement>.toStateNames(): List<String> =
    mapNotNull { it.asObject() }
        .mapNotNull { state ->
            val name = state.label("nombre", "estado") ?: return@mapNotNull null
            (state.int("orden", "paso", "posicion") ?: Int.MAX_VALUE) to name
        }
        .sortedBy { it.first }
        .map { it.second }

/**
 * Seguimiento de una orden. La respuesta puede venir en la raíz o dentro de { data } / { seguimiento }.
 * Si la API no manda el paso, se deduce del nombre del estado actual (igual que seguimiento.js).
 */
fun JsonElement.toTracking(orderId: Int, steps: List<String>): OrderTracking? {
    val root = asObject() ?: return null
    val data = root.obj("data", "seguimiento") ?: root

    val current = data.label("estadoActual", "estado_actual", "estado")
    val deduced = current
        ?.let { name -> steps.indexOfFirst { it.normalized() == name.normalized() } }
        ?.takeIf { it >= 0 }
        ?.plus(1)
        ?: 1
    val step = (data.int("pasoActual", "paso_actual", "paso") ?: deduced).coerceIn(1, steps.size.coerceAtLeast(1))

    return OrderTracking(
        id = orderId,
        vehiculo = data.vehicleText(),
        estadoActual = current ?: steps.getOrElse(step - 1) { "—" },
        paso = step,
        pasos = steps,
        progreso = data.double("progreso", "porcentaje", "porcentajeProgreso")?.roundToInt(),
        fechaInicio = data.string("fechaInicio", "fecha_inicio"),
        entregaEstimada = data.string("entregaEstimada", "entrega_estimada"),
        trabajadores = (data["trabajadores"] as? JsonArray).orEmpty().mapNotNull { worker ->
            val name = when (worker) {
                is JsonPrimitive -> worker.contentOrNull
                is JsonObject -> listOfNotNull(worker.string("nombre"), worker.string("apellidos", "apellido"))
                    .joinToString(" ")
                else -> null
            }
            name?.takeIf { it.isNotBlank() }
        },
        historial = (data["historial"] as? JsonArray).orEmpty().mapNotNull { it.asObject() }.map { event ->
            TrackingEvent(
                estado = event.label("estado", "nombre", "estadoNombre").orEmpty(),
                fecha = event.string("fecha", "fechaCambio", "fecha_cambio"),
            )
        },
    )
}

// ---------------------------------------------------------------------------------------------
// Fase 7: notificaciones
// ---------------------------------------------------------------------------------------------

private val READ_VALUES = setOf("true", "1")

fun JsonObject.toNotification(): AppNotification? {
    val id = int("idNotificacion", "id_notificacion", "id") ?: return null
    // `leida` puede venir como true/false o como 1/0.
    val read = (string("leida", "leido")?.trim()?.lowercase() ?: "") in READ_VALUES
    return AppNotification(
        id = id,
        mensaje = string("mensaje", "message", "texto", "descripcion").orEmpty(),
        fecha = string("fecha", "fechaCreacion", "fecha_creacion", "createdAt", "created_at"),
        leida = read,
    )
}

/**
 * Cantidad de no leídas, igual que la campana de la web: `noLeidas` si la API lo manda;
 * si no, se cuentan las notificaciones sin leer de la lista.
 */
fun JsonElement.unreadCount(): Int =
    asObject()?.int("noLeidas", "no_leidas", "unread")
        ?: toItemList().count { it.asObject()?.toNotification()?.leida == false }

// ---------------------------------------------------------------------------------------------
// Fase 8: trabajador
// ---------------------------------------------------------------------------------------------

private fun personName(person: JsonObject): String =
    listOfNotNull(person.string("nombre"), person.string("apellidos", "apellido")).joinToString(" ")

/**
 * Personas (cliente, trabajadores) que la API puede mandar como texto, como objeto { nombre, apellidos }
 * o como arreglo de cualquiera de los dos. Devuelve un texto "Ana Pérez, Luis Gómez" o null.
 */
private fun JsonObject.peopleText(vararg keys: String): String? {
    for (key in keys) {
        val text = when (val value = this[key]) {
            is JsonPrimitive -> value.contentOrNull
            is JsonObject -> personName(value)
            is JsonArray -> value.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull
                    is JsonObject -> personName(item)
                    else -> null
                }?.takeIf { it.isNotBlank() }
            }.joinToString(", ")
            else -> null
        }
        if (!text.isNullOrBlank()) return text
    }
    return null
}

fun JsonObject.toWorkerOrder(): WorkerOrder? {
    val id = int("idOrden", "id_orden", "id") ?: return null
    return WorkerOrder(
        id = id,
        idCita = int("idCita", "id_cita"),
        vehiculo = vehicleText().ifBlank { "Vehículo" },
        estado = label("estadoActual", "estado_actual", "estado") ?: string("idEstadoOrden", "id_estado_orden") ?: "—",
        total = double("total"),
        saldo = double("saldo"),
        trabajadores = peopleText("trabajadores", "trabajadoresAsignados", "trabajadores_asignados", "asignados", "trabajador"),
        cliente = peopleText("cliente", "clienteNombre"),
        paso = obj("estado")?.int("paso") ?: int("paso"),
        totalPasos = obj("estado")?.int("totalPasos", "total_pasos") ?: int("totalPasos", "total_pasos"),
    )
}

// ---------------------------------------------------------------------------------------------
// Fase 9: administrador
// ---------------------------------------------------------------------------------------------

fun JsonObject.toAdminUser(): AdminUser? {
    val id = int("idUsuario", "id_usuario", "id") ?: return null
    return AdminUser(
        id = id,
        nombre = string("nombre").orEmpty(),
        apellidos = string("apellidos", "apellido").orEmpty(),
        correo = string("correo", "email").orEmpty(),
        telefono = string("telefono"),
        rol = Role.fromApi(string("rol", "role")),
        // `activo` puede venir como true/false o 1/0; si no viene se asume activo.
        activo = string("activo")?.trim()?.lowercase()?.let { it in READ_VALUES } ?: true,
    )
}

fun JsonObject.toPayment(): Payment? {
    val id = int("idPago", "id_pago", "id") ?: return null
    return Payment(
        id = id,
        idOrden = int("idOrden", "id_orden"),
        monto = double("monto"),
        metodo = string("metodo") ?: "—",
        estado = label("estado") ?: "—",
        fecha = string("fechaPago", "fecha_pago"),
        referencia = string("referencia")?.takeIf { it.isNotBlank() },
    )
}
