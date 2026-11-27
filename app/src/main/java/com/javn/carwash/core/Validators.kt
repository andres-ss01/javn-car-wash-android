package com.javn.carwash.core

import java.time.Year

/** Mismas reglas que js/utils/validators.js de la web. */
object Validators {
    private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val PLATE = Regex("^[A-Za-z0-9-]{5,11}$")
    private val YEAR = Regex("^\\d{4}$")

    fun isEmail(value: String) = EMAIL.matches(value.trim())

    fun isPhone(value: String) = value.length == 10 && value.all { it in '0'..'9' }

    fun isPassword(value: String) = value.length >= 8

    fun isName(value: String) = value.trim().length >= 2

    /** Matrícula: 5 a 11 caracteres entre letras, números y guion. */
    fun isPlate(value: String) = PLATE.matches(value.trim())

    /** Año opcional: vacío es válido; si se escribe, 4 dígitos entre 1950 y el año que viene. */
    fun isYear(value: String): Boolean {
        val text = value.trim()
        if (text.isEmpty()) return true
        val year = text.toIntOrNull() ?: return false
        return YEAR.matches(text) && year in 1950..(Year.now().value + 1)
    }
}
