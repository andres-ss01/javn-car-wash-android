package com.javn.carwash.domain.model

import com.javn.carwash.core.normalized

data class VehicleType(val id: Int, val nombre: String)

/** Precio de un servicio para un tipo de vehículo (sedán, SUV, pickup...). */
data class PriceOption(val idTipoVehiculo: Int?, val tipo: String, val precio: Double)

data class Service(
    val id: Int,
    val nombre: String,
    val descripcion: String,
    val duracionMin: Int,
    val precios: List<PriceOption>,
) {
    /** Precio mínimo mayor a cero, para mostrar "Desde $X". */
    val precioDesde: Double? get() = precios.map { it.precio }.filter { it > 0 }.minOrNull()

    /**
     * Precio para un tipo de vehículo (equivale a `priceFor()` de la web): primero por id de tipo,
     * luego por nombre y, si el servicio tiene un precio único, ese. Sin coincidencia devuelve 0.
     */
    fun precioPara(idTipo: Int?, nombreTipo: String? = null): Double {
        if (idTipo != null) {
            precios.firstOrNull { it.idTipoVehiculo == idTipo }?.let { return it.precio }
        }
        if (!nombreTipo.isNullOrBlank()) {
            val wanted = nombreTipo.normalized()
            precios.firstOrNull { it.tipo.normalized() == wanted }?.let { return it.precio }
        }
        return precios.firstOrNull { it.idTipoVehiculo == null && it.tipo == GENERAL }?.precio ?: 0.0
    }

    companion object {
        /** Etiqueta que usa el mapper cuando la API manda un único `precio` sin tipo. */
        const val GENERAL = "General"
    }
}
