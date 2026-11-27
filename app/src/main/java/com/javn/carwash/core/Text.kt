package com.javn.carwash.core

import java.text.Normalizer

private val DIACRITICS = Regex("\\p{Mn}+")

/** Minúsculas y sin acentos, para comparar nombres ("Sedán" == "sedan"). Igual que `norm()` de la web. */
fun String.normalized(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase().trim()
