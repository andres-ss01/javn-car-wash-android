package com.javn.carwash.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * La API devuelve nombres de campo inconsistentes (camelCase / snake_case) y números como texto
 * (por ejemplo "150.00"). Estos helpers leen el JSON de forma tolerante, igual que la función
 * `pick(...)` de la web (js/utils/format.js).
 */

fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

/** Primer valor primitivo no nulo entre las claves indicadas, como texto. */
fun JsonObject.string(vararg keys: String): String? {
    for (key in keys) {
        val primitive = this[key] as? JsonPrimitive ?: continue
        val value = primitive.contentOrNull
        if (value != null) return value
    }
    return null
}

/** Primer valor que sea un objeto JSON entre las claves indicadas. */
fun JsonObject.obj(vararg keys: String): JsonObject? {
    for (key in keys) {
        val value = this[key] as? JsonObject
        if (value != null) return value
    }
    return null
}

fun JsonObject.int(vararg keys: String): Int? = string(*keys)?.toDoubleOrNull()?.toInt()

fun JsonObject.double(vararg keys: String): Double? = string(*keys)?.toDoubleOrNull()

/** Equivale a `list(r)` de la web: acepta un arreglo o un objeto con data / items / rows. */
fun JsonElement.toItemList(): List<JsonElement> = when (this) {
    is JsonArray -> this
    is JsonObject -> listOf("data", "items", "rows")
        .firstNotNullOfOrNull { this[it] as? JsonArray }
        ?: emptyList()
    else -> emptyList()
}
