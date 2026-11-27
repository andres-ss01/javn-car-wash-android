package com.javn.carwash.ui.admin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.worker.WorkerGate

private val TEAM_TABS = listOf("Cronograma", "Trabajadores", "Nómina")

/** Pestaña "Equipo" del administrador: cronograma, trabajadores (alta y datos) y nómina semanal. */
@Composable
fun AdminTeamScreen(
    user: User?,
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!WorkerGate(user, onGoToLogin, modifier, allowed = setOf(Role.ADMINISTRADOR))) return
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TEAM_TABS.forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> AdminScheduleScreen(user = user, onGoToLogin = onGoToLogin, modifier = Modifier.weight(1f))
            1 -> AdminWorkersScreen(modifier = Modifier.weight(1f))
            else -> AdminPayrollScreen(modifier = Modifier.weight(1f))
        }
    }
}
