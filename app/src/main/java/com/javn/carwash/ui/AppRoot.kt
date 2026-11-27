package com.javn.carwash.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.javn.carwash.domain.model.Role
import com.javn.carwash.domain.model.User
import com.javn.carwash.ui.admin.AdminDashboardScreen
import com.javn.carwash.ui.admin.AdminPaymentsScreen
import com.javn.carwash.ui.admin.AdminTeamScreen
import com.javn.carwash.ui.admin.AdminServicesScreen
import com.javn.carwash.ui.admin.AdminModelScreen
import com.javn.carwash.ui.about.AboutUsScreen
import com.javn.carwash.ui.about.AdminAboutScreen
import com.javn.carwash.ui.admin.AdminUsersScreen
import com.javn.carwash.ui.auth.LoginScreen
import com.javn.carwash.ui.auth.RegisterScreen
import com.javn.carwash.ui.booking.BookingScreen
import com.javn.carwash.ui.history.HistoryScreen
import com.javn.carwash.ui.home.HomeScreen
import com.javn.carwash.ui.navigation.Routes
import com.javn.carwash.ui.notifications.NotificationsScreen
import com.javn.carwash.ui.notifications.NotificationsViewModel
import com.javn.carwash.ui.profile.ProfileScreen
import com.javn.carwash.ui.services.ServicesScreen
import com.javn.carwash.ui.tracking.TrackingScreen
import com.javn.carwash.ui.vehicles.VehiclesScreen
import com.javn.carwash.ui.worker.WorkerAppointmentsScreen
import com.javn.carwash.ui.worker.WorkerOrdersScreen
import com.javn.carwash.ui.worker.WorkerScheduleScreen

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Routes.HOME, "Inicio", Icons.Filled.Home),
    BottomItem(Routes.SERVICES, "Servicios", Icons.Filled.Build),
    BottomItem(Routes.VEHICLES, "Vehículos", Icons.Filled.DirectionsCar),
    BottomItem(Routes.HISTORY, "Historial", Icons.Filled.History),
    BottomItem(Routes.TRACKING, "Seguimiento", Icons.Filled.LocationOn),
)

// Fase 8: el trabajador tiene su propia barra. "Órdenes" usa la ruta HOME (su pantalla de inicio).
private val workerItems = listOf(
    BottomItem(Routes.HOME, "Órdenes", Icons.Filled.Build),
    BottomItem(Routes.WORKER_APPOINTMENTS, "Citas", Icons.Filled.DateRange),
    // Fase 12: sugerencias, ausencias y su cronograma
    BottomItem(Routes.WORKER_SCHEDULE, "Mi semana", Icons.Filled.CalendarMonth),
)

// Fase 9: el administrador tiene sus pestañas. "Panel" usa la ruta HOME. Fase 10: "Equipo" (cronograma).
private val adminItems = listOf(
    BottomItem(Routes.HOME, "Panel", Icons.Filled.Home),
    BottomItem(Routes.ADMIN_USERS, "Usuarios", Icons.Filled.People),
    BottomItem(Routes.ADMIN_SCHEDULE, "Equipo", Icons.Filled.CalendarMonth),
    BottomItem(Routes.ADMIN_ORDERS, "Órdenes", Icons.Filled.Build),
    BottomItem(Routes.WORKER_APPOINTMENTS, "Citas", Icons.Filled.DateRange),
    BottomItem(Routes.ADMIN_PAYMENTS, "Pagos", Icons.Filled.AttachMoney),
)

@Composable
fun AppRoot(
    sessionViewModel: SessionViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val session by sessionViewModel.session.collectAsStateWithLifecycle()
    val user = session.user
    val notifications by notificationsViewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val snackbarHost = remember { SnackbarHostState() }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val isWorker = user?.rol == Role.TRABAJADOR
    val isAdmin = user?.rol == Role.ADMINISTRADOR
    val tabs = when {
        isWorker -> workerItems
        isAdmin -> adminItems
        else -> bottomItems
    }
    val showBars = (bottomItems + workerItems + adminItems).any { it.route == currentRoute }

    // Reservar exige sesión: sin ella lleva a iniciar sesión; con ella abre el asistente (Fase 4).
    val onReserve: (Int?) -> Unit = { serviceId ->
        if (user == null) {
            navController.navigate(Routes.login())
        } else {
            navController.navigate(Routes.booking(serviceId = serviceId))
        }
    }

    // Fase 7: el contador de la campana se consulta cada 30 s, solo con la app visible y con sesión.
    LaunchedEffect(user?.id, user == null) {
        if (user == null) {
            notificationsViewModel.reset()
        } else {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { notificationsViewModel.pollUnread() }
        }
    }

    // Sin sesión solo se puede estar en "Iniciar sesión" o "Crear cuenta": al cerrar sesión (o si el
    // servidor responde 401) se va al inicio de sesión y se limpia el historial de pantallas.
    LaunchedEffect(session.loaded, user == null, currentRoute) {
        val enAuth = currentRoute == Routes.LOGIN_PATTERN || currentRoute == Routes.REGISTER
        if (session.loaded && user == null && currentRoute != null && !enAuth) {
            navController.navigate(Routes.login()) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Mientras se lee la sesión guardada no se muestra nada (evita ver el login un instante con sesión).
    if (!session.loaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            if (showBars) {
                JavnTopBar(
                    user = user,
                    unread = notifications.unread,
                    onLogin = { navController.navigate(Routes.login()) },
                    onNotifications = { navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
                    onProfile = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } },
                    onLogout = sessionViewModel::logout,
                )
            }
        },
        bottomBar = {
            if (showBars) BottomBar(tabs, currentRoute, navController)
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            AppNavHost(
                navController = navController,
                user = user,
                notificationsViewModel = notificationsViewModel,
                onReserve = onReserve,
                onLogout = sessionViewModel::logout,
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    user: User?,
    notificationsViewModel: NotificationsViewModel,
    onReserve: (Int?) -> Unit,
    onLogout: () -> Unit,
) {
    // Al entrar a la app: sin sesión, directo a "Iniciar sesión"; con sesión, a su inicio.
    // Se decide una sola vez (cambiar startDestination después reconstruiría la navegación).
    val startDestination = remember { if (user == null) Routes.LOGIN_PATTERN else Routes.HOME }

    // Tras iniciar sesión (o terminar una reserva) se va al inicio sin dejar pantallas atrás.
    val goHome: () -> Unit = {
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
    // "Crear cuenta" / "Ya tengo cuenta": cambia entre las dos pantallas sin apilarlas.
    val goToLogin: (Boolean) -> Unit = { registered ->
        navController.navigate(Routes.login(registered = registered)) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.HOME) {
            // Fase 8/9: el trabajador entra a sus órdenes y el administrador a su panel; el resto, al Inicio.
            if (user?.rol == Role.TRABAJADOR) {
                WorkerOrdersScreen(
                    user = user,
                    onGoToLogin = { navController.navigate(Routes.login()) },
                )
            } else if (user?.rol == Role.ADMINISTRADOR) {
                AdminDashboardScreen(
                    user = user,
                    onGoToLogin = { navController.navigate(Routes.login()) },
                    onOpenSchedule = { navController.navigateToTab(Routes.ADMIN_SCHEDULE) },
                    onOpenServices = { navController.navigate(Routes.ADMIN_SERVICES) { launchSingleTop = true } },
                    onOpenAbout = { navController.navigate(Routes.ADMIN_ABOUT) { launchSingleTop = true } },
                    onOpenModel = { navController.navigate(Routes.ADMIN_MODEL) { launchSingleTop = true } },
                )
            } else {
                HomeScreen(
                    user = user,
                    onSeeServices = { navController.navigateToTab(Routes.SERVICES) },
                    onReserve = onReserve,
                    onGoToRegister = { navController.navigate(Routes.REGISTER) },
                    onGoToLogin = { navController.navigate(Routes.login()) },
                    onAbout = { navController.navigate(Routes.ABOUT) { launchSingleTop = true } },
                )
            }
        }
        composable(Routes.ABOUT) {
            AboutUsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ADMIN_SERVICES) {
            AdminServicesScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ADMIN_MODEL) {
            AdminModelScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ADMIN_ABOUT) {
            AdminAboutScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ADMIN_USERS) {
            AdminUsersScreen(user = user, onGoToLogin = { navController.navigate(Routes.login()) })
        }
        composable(Routes.ADMIN_SCHEDULE) {
            AdminTeamScreen(user = user, onGoToLogin = { navController.navigate(Routes.login()) })
        }
        composable(Routes.WORKER_SCHEDULE) {
            WorkerScheduleScreen(user = user, onGoToLogin = { navController.navigate(Routes.login()) })
        }
        composable(Routes.ADMIN_ORDERS) {
            WorkerOrdersScreen(user = user, onGoToLogin = { navController.navigate(Routes.login()) })
        }
        composable(Routes.ADMIN_PAYMENTS) {
            AdminPaymentsScreen(user = user, onGoToLogin = { navController.navigate(Routes.login()) })
        }
        composable(Routes.WORKER_APPOINTMENTS) {
            WorkerAppointmentsScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
            )
        }
        composable(Routes.SERVICES) {
            ServicesScreen(onReserve = { id -> onReserve(id) })
        }
        composable(Routes.VEHICLES) {
            VehiclesScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
                onBook = { vehicleId ->
                    navController.navigate(Routes.booking(vehicleId = vehicleId))
                },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
                onBook = { onReserve(null) },
            )
        }
        composable(Routes.TRACKING) {
            TrackingScreen(
                user = user,
                onGoToLogin = { navController.navigate(Routes.login()) },
            )
        }
        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                viewModel = notificationsViewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PROFILE) {
            if (user != null) {
                ProfileScreen(
                    user = user,
                    onBack = { navController.popBackStack() },
                    onLogout = onLogout,
                )
            }
        }
        composable(
            route = Routes.BOOKING_PATTERN,
            arguments = listOf(
                navArgument(Routes.SERVICE_ARG) {
                    type = NavType.IntType
                    defaultValue = Routes.NO_ID
                },
                navArgument(Routes.VEHICLE_ARG) {
                    type = NavType.IntType
                    defaultValue = Routes.NO_ID
                },
            ),
        ) {
            BookingScreen(
                onClose = { navController.popBackStack() },
                onGoHome = goHome,
                onGoVehicles = { navController.navigateToTab(Routes.VEHICLES) },
                onGoHistory = { navController.navigateToTab(Routes.HISTORY) },
            )
        }
        composable(
            route = Routes.LOGIN_PATTERN,
            arguments = listOf(
                navArgument(Routes.LOGIN_ARG) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { entry ->
            LoginScreen(
                justRegistered = entry.arguments?.getBoolean(Routes.LOGIN_ARG) ?: false,
                onLoggedIn = goHome,
                onGoToRegister = {
                    navController.navigate(Routes.REGISTER) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                // Es la primera pantalla: no hay a dónde volver (el botón Atrás del sistema cierra la app).
                onBack = null,
            )
        }
        composable(Routes.REGISTER) {
            // Atrás (botón o gesto del sistema) regresa a "Iniciar sesión" en lugar de cerrar la app.
            BackHandler { goToLogin(false) }
            RegisterScreen(
                onRegistered = { goToLogin(true) },
                onGoToLogin = { goToLogin(false) },
                onBack = { goToLogin(false) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JavnTopBar(
    user: User?,
    unread: Int,
    onLogin: () -> Unit,
    onNotifications: () -> Unit,
    onProfile: () -> Unit,
    onLogout: () -> Unit,
) {
    TopAppBar(
        title = { Text("JAVN Car Wash", color = MaterialTheme.colorScheme.primary) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        actions = {
            if (user == null) {
                TextButton(onClick = onLogin) { Text("Iniciar sesión") }
            } else {
                IconButton(onClick = onNotifications) {
                    BadgedBox(
                        badge = {
                            if (unread > 0) {
                                Badge { Text(if (unread > 99) "99+" else unread.toString()) }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = if (unread > 0) "Notificaciones, $unread sin leer" else "Notificaciones",
                        )
                    }
                }
                IconButton(onClick = onProfile) {
                    Icon(Icons.Filled.Person, contentDescription = "Mi perfil")
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión")
                }
            }
        },
    )
}

@Composable
private fun BottomBar(items: List<BottomItem>, currentRoute: String?, navController: NavHostController) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = { navController.navigateToTab(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                // Con 5 pestañas (cliente) cada una mide ~70 dp: etiqueta pequeña y de una sola línea.
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

/** Navegación entre pestañas: sin duplicar pantallas y conservando su estado. */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        // Inicio (HOME) es siempre la raíz después de iniciar sesión
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
