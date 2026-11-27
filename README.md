# JAVN Car Wash — App Android (Kotlin + Jetpack Compose + MVVM)

Versión móvil nativa de la web **JAVN Car Wash**. Consume la misma API REST
(`https://car-wash-sigma-seven.vercel.app`) con autenticación JWT.

## Estado

| Fase | Contenido | Estado |
|---|---|---|
| 0 | Base: Gradle, Hilt, Retrofit, tema oscuro, navegación | ✅ |
| 1 | Autenticación: login, registro, sesión persistente, cerrar sesión | ✅ |
| 2 | Inicio + catálogo de servicios con precios por tipo de vehículo | ✅ |
| 3 | Mis vehículos: listar, agregar, editar y eliminar | ✅ |
| 4 | Reservar cita: asistente de 4 pasos | ✅ |
| 5 | Historial: lista de citas, filtros, cancelar y compartir recibo | ✅ |
| 6 | Seguimiento: órdenes, avance por pasos y refresco cada 10 s | ✅ |
| 7 | Notificaciones y perfil: campana con contador, marcar leídas y editar datos | ✅ |
| 8 | Trabajador: órdenes (avanzar y cobrar) y citas (confirmar, recibir vehículo) | ✅ |
| 9 | Administrador: panel, usuarios, órdenes (asignar), citas y pagos | ✅ |
| 10 | Administrador: tarjeta de bienvenida (hora, fecha y clima), personal de hoy y cronograma semanal (pestaña Equipo) | ✅ |
| 12 | Trabajador (pestaña Mi semana): sugerencias con Aceptar/Rechazar, "Ausente solo hoy", marcar o quitar ausencia de un día y su cronograma | ✅ |
| 13 | Machine learning en el backend (regresión de Poisson); el panel indica si la predicción viene del modelo o de las reglas | ✅ |
| 14 | Equipo (cronograma, trabajadores con alta completa, nómina semanal con pago por día), servicios/precios y "Sobre nosotros" editables, "Sobre nosotros" para clientes, cobrar antes de terminar una orden | ✅ |

## Cómo abrirlo

1. **Android Studio** Ladybug (2024.2) o más nuevo, con JDK 17 (el JBR que trae sirve).
2. `File ▸ Open` y elige esta carpeta (`javn-car-wash-android`).
3. Espera el *Gradle Sync* (la primera vez descarga dependencias y Gradle 8.9).
4. Ejecuta en un emulador o dispositivo con Android 8.0 (API 26) o superior.

Si Android Studio ofrece actualizar el plugin de Gradle o dependencias, puedes aceptarlo.

## Configuración de la API

La URL vive en `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"https://car-wash-sigma-seven.vercel.app/\"")
```

Debe terminar con `/`. Para apuntar a otro backend, cámbiala ahí.
La app **no** se conecta a la base de datos: solo habla con la API.

## Arquitectura (MVVM + capas)

```
com.javn.carwash
├── core/          Utilidades: validadores, formato de dinero, JWT, lectura tolerante de JSON, apiCall()
├── domain/model/  Modelos puros: User, Role, Service, PriceOption, VehicleType, Vehicle, PaymentMethod, Appointment, Order, OrderTracking
├── data/
│   ├── remote/    ApiService (Retrofit), AuthInterceptor (Bearer token), dto/ (cuerpos de petición)
│   ├── local/     SessionStore (DataStore: token + usuario)
│   ├── mapper/    JSON de la API -> modelos de dominio
│   └── repository/ AuthRepository, CatalogRepository, VehicleRepository, AppointmentRepository, OrderRepository
├── di/            NetworkModule (Hilt: Json, OkHttp, Retrofit, ApiService)
└── ui/
    ├── theme/       Colores de la web (menta sobre negro) y tema Material 3
    ├── components/  Campos, botones, estados de carga/error, ServiceCard
    ├── auth/        LoginScreen + LoginViewModel, RegisterScreen + RegisterViewModel
    ├── home/        HomeScreen + HomeViewModel
    ├── services/    ServicesScreen + ServicesViewModel
    ├── vehicles/    VehiclesScreen + VehiclesViewModel, VehicleForm (validación) y VehicleFormDialog
    ├── booking/     BookingScreen + BookingViewModel (estado del asistente) y BookingSteps (los 4 pasos)
    ├── history/     HistoryScreen + HistoryViewModel (Fase 5)
    ├── notifications/ NotificationsScreen + NotificationsViewModel (Fase 7; el VM se crea en AppRoot y se comparte con la campana)
    ├── profile/     ProfileScreen + ProfileViewModel (Fase 7)
    ├── admin/       AdminDashboard, AdminUsers, AdminPayments: Screen + ViewModel (Fase 9)
    │                WelcomeCard y AdminSchedule (cronograma) + ScheduleRepository (Fase 10)
    │                worker/WorkerSchedule: sugerencias y ausencias del trabajador (Fase 12)
    ├── worker/      WorkerOrdersScreen/ViewModel, WorkerAppointmentsScreen/ViewModel, WorkerCommon (Fase 8)
    ├── tracking/    TrackingScreen + TrackingViewModel (Fase 6)
    ├── navigation/  Rutas
    ├── AppRoot.kt   Scaffold, barras y NavHost
    └── SessionViewModel.kt  Sesión global (usuario / cerrar sesión)
```

Flujo de datos: `Screen` (Compose) → `ViewModel` (StateFlow de un `UiState`) →
`Repository` → `ApiService` / `SessionStore`.

### Por qué el JSON se lee "a mano"
La API mezcla camelCase y snake_case (`idServicio` / `id_servicio`) y puede mandar números como
texto (`"150.00"`). Por eso `data/mapper` lee cada campo con varias alternativas
(`core/JsonExt.kt`), igual que la función `pick()` de la web, en lugar de DTOs estrictos.

## Equivalencias con la web

| Web | Android |
|---|---|
| `js/services/api-client.js` | `AuthInterceptor` + `apiCall()` |
| `localStorage` (`javn_token`, `javn_user`) | `SessionStore` (DataStore) |
| `pages/login.js`, `registro.js` | `ui/auth/*` |
| `index.html`, `service-cards.js` | `ui/home/*`, `ServiceCard` |
| `pages/servicios.html` | `ui/services/*` |
| `pages/perfil.js` / `pages/vehiculos.js` (CRUD de vehículos) | `ui/vehicles/*` |
| `pages/reservar-cita.js` | `ui/booking/*` |
| `pages/historial.js` | `ui/history/*` |
| `pages/seguimiento.js` (+ `POLL_MS`) | `ui/tracking/*` |
| `trabajador/ordenes.js` (+ `paymentForm`) | `ui/worker/WorkerOrders*` |
| `trabajador/dashboard.js` → `admin/citas.js` | `ui/worker/WorkerAppointments*` |
| `admin/dashboard.js`, `usuarios.js`, `pagos.js` | `ui/admin/*` |
| `priceFor()` (`service-cards.js`) | `Service.precioPara()` |

## Notas de esta versión

- **Roles**: el **trabajador** entra a sus órdenes (Fase 8), el **administrador** a su panel (Fase 9) y el
  cliente al Inicio.
- **Reservar** pide iniciar sesión y abre el asistente de la Fase 4. Desde un servicio llega con ese servicio
  marcado; desde un vehículo, con ese vehículo elegido.
- Primera petición lenta: Vercel puede tardar unos segundos (*cold start*); los timeouts son de 30 s.
- Tipografía: se usa la del sistema (la web usa Outfit). Se puede añadir con Google Fonts más adelante.
- Release: `minify` y `shrinkResources` están activos; las reglas están en `app/proguard-rules.pro`.

## Fase 3 — Mis vehículos

- Pestaña **Vehículos** (sin sesión muestra un aviso con botón para iniciar sesión).
- `GET/POST /api/vehiculos`, `PATCH/DELETE /api/vehiculos/{id}`.
- Mismas validaciones que la web: matrícula de 5 a 11 caracteres (letras, números, guion; se guarda en
  mayúsculas), tipo obligatorio, marca y modelo obligatorios, color opcional (máx. 20), año opcional (1950 a año+1).
- **Editar** envía solo los campos que cambiaron (PATCH). Si no cambió nada, cierra sin llamar a la API.
- **Eliminar** pide confirmación; si el servidor lo rechaza (p. ej. el vehículo tiene citas) su mensaje se
  muestra dentro del diálogo.
- Limitación conocida: una vez guardado, el **año** no se puede dejar en blanco desde la app (el campo vacío no
  se envía). El color sí se puede borrar.

## Fase 4 — Reservar cita

Asistente de 4 pasos (vehículo, servicios, fecha y hora, confirmar), igual que la web:

1. **Vehículo**: elige uno o agrega uno nuevo ahí mismo (queda seleccionado).
2. **Servicios**: selección múltiple; el precio mostrado depende del tipo del vehículo elegido, con total y duración.
3. **Fecha y hora**: calendario mensual (lunes a domingo) que bloquea días pasados y días en que el negocio no
   abre (`/api/horarios`); al tocar un día se piden los horarios libres a `/api/citas/disponibilidad`.
4. **Confirmar**: resumen, método de pago preferido (se cobra en el local) y notas. Se envía a `POST /api/citas`
   con `fechaHoraInicio = "YYYY-MM-DD HH:mm"` y `notas = "Pago preferido: …"`, igual que la web.

Detalles: el botón "Atrás" del sistema retrocede de paso; si `/api/horarios` falla no se bloquea ningún día; si la
sesión caduca a mitad de la reserva (401) la app lleva a iniciar sesión. Al terminar se muestra el folio si la API
lo devuelve. Desde la pantalla final, "Ver mis citas" lleva al historial (Fase 5).

## Fase 5 — Historial

- Pestaña **Historial** (sin sesión muestra un aviso con botón para iniciar sesión).
- `GET /api/citas` y `PATCH /api/citas/{id}/cancelar`.
- Cada cita muestra número, estado (con color), fecha y hora, vehículo, servicios (si la API los manda) y total.
  Se ordenan de la más reciente a la más antigua.
- **Buscador** por vehículo o matrícula y **filtro por estado** (Todas / Programada / Confirmada...), ambos locales.
  La web también filtra por fecha en el servidor; aquí no se incluyó para no depender de un selector de fecha.
- **Cancelar** solo aparece en citas *programadas* o *confirmadas* (igual que la web) y pide confirmación; si el
  servidor la rechaza, su mensaje se muestra dentro del diálogo.
- **Compartir recibo**: la web abre una ventana para imprimir; en Android el recibo se comparte como texto
  (WhatsApp, correo, etc.).

## Fase 6 — Seguimiento

- Pestaña **Seguimiento**. Carga `GET /api/ordenes` y muestra una pestaña por orden (`#12 ABC-123`); abre la primera.
- Detalle desde `GET /api/ordenes/{id}/seguimiento`: avance por pasos (✓ completados, actual resaltado), estado y
  porcentaje, inicio, entrega estimada, trabajador (o "Por asignar") e historial de cambios.
- Los nombres de los pasos salen de `GET /api/ordenes/estados`; si ese catálogo falla se usan los 4 habituales
  (Recepción, En proceso, Secado/Acabado, Listo para entrega).
- **Refresco cada 10 s** mientras la pantalla está visible y la orden no llegó al último paso. Se pausa al salir
  de la pestaña o enviar la app a segundo plano y se reanuda al volver. Si la primera carga falla no insiste:
  el botón "Reintentar" reanuda el refresco.
- **Buscador**: acepta número de orden, número de cita o matrícula; un número que no está en la lista se consulta
  directo a la API.
- Limitación conocida: la lista de órdenes se pide al entrar a la pestaña; una orden creada mientras se está en
  ella aparece al salir y volver.

## Fase 8 — Trabajador

Al iniciar sesión con rol `trabajador`, la barra inferior cambia a dos pestañas (la pantalla de inicio es *Órdenes*):

- **Órdenes** (`GET /api/ordenes?abiertas=true`): número, estado, cliente, vehículo, cita, total, saldo y
  trabajadores asignados.
  - **Avanzar** → `POST /api/ordenes/{id}/avanzar` (el cliente recibe una notificación). Si el servidor lo rechaza
    (p. ej. ya está en el último estado) se muestra su mensaje.
  - **Cobrar** → `POST /api/pagos`. Método efectivo / tarjeta / transferencia; el monto se sugiere con el saldo.
    Tarjeta y transferencia exigen referencia; últimos 4 dígitos (4 números) y marca son opcionales. **Nunca** se
    pide número completo de tarjeta ni CVV.
- **Citas** (`GET /api/citas`): filtro por estado y acciones como en la web:
  **Confirmar** (solo programadas, `PATCH /api/citas/{id}/estado`), **Recibir vehículo** (`POST /api/ordenes` con
  `idCita`, crea la orden), **No asistió** y **Cancelar** (con confirmación), estas tres en citas programadas o confirmadas.
- Cada lista se actualiza sola tras una acción y con el botón **Actualizar**.
- Si una cuenta que no es trabajador llega a estas pantallas verá "Solo para personal".
- Limitaciones: no se incluyó "Asignar trabajador" (es del administrador, Fase 9), ni la pantalla de seguimiento
  del trabajador; el filtro de estado de citas es local y no hay filtro por fecha.

## Fase 9 — Administrador

Con rol `administrador` la barra inferior tiene 5 pestañas:

- **Panel** (inicio): usuarios activos, citas de hoy, órdenes abiertas y total cobrado. Las 4 consultas van en
  paralelo; si una falla solo esa cifra muestra "—".
- **Usuarios** (`GET /api/usuarios`): filtro por rol, **Nuevo** (`POST`, con RFC/CURP en `perfil` para el personal y
  turno para trabajadores), **Editar** (nombre, apellidos, teléfono), **Activar/Desactivar** (`PATCH {activo}`) y
  **Dar de baja** (`DELETE`, baja lógica, con confirmación). No puedes desactivarte ni darte de baja a ti mismo.
- **Órdenes**: la misma pantalla del trabajador más **Asignar trabajador** (`POST /api/ordenes/{id}/trabajadores`).
- **Citas**: la misma pantalla del trabajador (el administrador también la ve).
- **Pagos** (`GET /api/pagos`): filtro por estado; **Marcar pagado** y **Rechazar** en pendientes, **Reembolsar**
  (con confirmación) en pagados. Los pagos nuevos se registran desde Órdenes ▸ Cobrar.
- No incluido: Servicios, Vehículos, Trabajadores y Configuración (horarios) del administrador, ni quitar una
  asignación. La web supone el formato de datos de staff/servicios (lo marca con ⚠), así que conviene validar contra tu API.

## Dependencias nuevas

- `androidx.compose.material:material-icons-extended` (ícono del auto en la barra inferior; la versión la fija el BOM de Compose).
