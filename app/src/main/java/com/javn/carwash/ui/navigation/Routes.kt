package com.javn.carwash.ui.navigation

object Routes {
    const val HOME = "home"
    const val SERVICES = "services"
    const val VEHICLES = "vehicles"
    const val HISTORY = "history"
    const val TRACKING = "tracking"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val WORKER_APPOINTMENTS = "worker_appointments"
    const val ADMIN_USERS = "admin_users"
    const val ADMIN_ORDERS = "admin_orders"
    const val ADMIN_PAYMENTS = "admin_payments"
    const val ADMIN_SCHEDULE = "admin_schedule"
    const val WORKER_SCHEDULE = "worker_schedule"
    const val ADMIN_SERVICES = "admin_services"
    const val ADMIN_ABOUT = "admin_about"
    const val ABOUT = "about"
    const val ADMIN_MODEL = "admin_model"
    const val REGISTER = "register"

    // login?registered=true  -> muestra "Cuenta creada. Inicia sesión."
    const val LOGIN_ARG = "registered"
    const val LOGIN_PATTERN = "login?$LOGIN_ARG={$LOGIN_ARG}"

    fun login(registered: Boolean = false) = "login?$LOGIN_ARG=$registered"

    // booking?serviceId=3&vehicleId=7 -> asistente de reserva con servicio y/o vehículo preseleccionados.
    // -1 significa "sin preselección".
    const val SERVICE_ARG = "serviceId"
    const val VEHICLE_ARG = "vehicleId"
    const val NO_ID = -1
    const val BOOKING_PATTERN = "booking?$SERVICE_ARG={$SERVICE_ARG}&$VEHICLE_ARG={$VEHICLE_ARG}"

    fun booking(serviceId: Int? = null, vehicleId: Int? = null) =
        "booking?$SERVICE_ARG=${serviceId ?: NO_ID}&$VEHICLE_ARG=${vehicleId ?: NO_ID}"
}
