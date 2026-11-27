package com.javn.carwash.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.javn.carwash.domain.model.DayStatus
import com.javn.carwash.ui.theme.Bad
import com.javn.carwash.ui.theme.Border
import com.javn.carwash.ui.theme.CardBgHigh
import com.javn.carwash.ui.theme.Mint
import com.javn.carwash.ui.theme.Neon
import com.javn.carwash.ui.theme.Purple
import com.javn.carwash.ui.theme.TextMuted

/** Fase 10/12: casilla de color e icono para el estado de un día del cronograma (admin y trabajador). */
data class CellLook(val icon: ImageVector?, val tint: Color, val background: Color)

fun scheduleLook(status: DayStatus): CellLook = when (status) {
    DayStatus.TRABAJA -> CellLook(Icons.Filled.Check, Mint, Mint.copy(alpha = 0.16f))
    DayStatus.DESCANSA -> CellLook(null, TextMuted, CardBgHigh)
    DayStatus.DESCANSA_CLIMA -> CellLook(Icons.Filled.Umbrella, Neon, Neon.copy(alpha = 0.12f))
    DayStatus.DESCANSA_PUNTUAL -> CellLook(Icons.Filled.EventBusy, TextMuted, CardBgHigh)
    DayStatus.AUSENTE -> CellLook(Icons.Filled.PersonOff, Bad, Bad.copy(alpha = 0.14f))
    DayStatus.TRABAJA_EXTRA -> CellLook(Icons.Filled.Add, Purple, Purple.copy(alpha = 0.16f))
}

@Composable
fun StatusCell(status: DayStatus, closed: Boolean, modifier: Modifier = Modifier) {
    val l = scheduleLook(status)
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .alpha(if (closed) 0.35f else 1f)
            .background(l.background, shape)
            .border(1.dp, if (l.icon == null) Border else Color.Transparent, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (l.icon != null) {
            Icon(l.icon, contentDescription = status.label, tint = l.tint, modifier = Modifier.size(18.dp))
        } else {
            Text("·", color = TextMuted)
        }
    }
}
