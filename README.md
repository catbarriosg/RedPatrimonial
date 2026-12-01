# Red Patrimonial

MVP móvil de la Red de Patrimonio Histórico de la Arquidiócesis de Santiago (DSY1105, Duoc UC).
Todos los datos son sintéticos.

El repositorio tiene dos partes:

- `app/`: aplicación Android en Kotlin con Jetpack Compose, MVVM, Navigation, Room y lectura de QR con CameraX + ML Kit.
- `backend/`: tres microservicios Spring Boot 3.5 con MySQL. Desde la Prueba 3 la app se conecta a ellos con Retrofit y usa Room como caché (funciona sin conexión con los datos guardados).

## Ejecutar la app

1. Abrir la carpeta raíz en Android Studio y ejecutar la configuración `app` (minSdk 26).
2. La primera vez, Room crea la base `red_patrimonial_db` y la llena con el catálogo de prueba (`database/seed`).
3. Para probar el QR en el emulador, escribir el código a mano en la pantalla QR (por ejemplo `redpatrimonial://recinto/3` o solo `3`). El código de cada recinto se muestra en el panel de su encargado.

### Usuarios de prueba (contraseña `1234`)

| Correo | Rol | Recinto |
|---|---|---|
| docente@demo.cl | Docente | — |
| encargado@demo.cl | Encargado | Iglesia de San Francisco |
| encargado2@demo.cl | Encargado | Basílica de la Merced |
| guia@demo.cl | Guía voluntario | — |
| guia2@demo.cl | Guía voluntario | — |
| admin@demo.cl | Administrador de red | — |

Los visitantes usan la app sin iniciar sesión.

## Estructura de la app

```
com.example.redpatrimonial
├── model/        Entidades Room y enums
├── dao/          Consultas Room
├── database/     AppDatabase, DatabaseProvider y datos de prueba (seed/)
├── repository/   Capa entre ViewModels y DAOs
├── viewmodel/    Un ViewModel por funcionalidad, más SesionViewModel
├── view/         Pantallas Compose (encargado/, admin/, docente/, guia/)
├── navigation/   Routes, AppNavigation y un grafo por persona
├── ui/           Tema y componentes compartidos
└── util/         Cálculo de tiempos, validaciones y códigos QR
```

### Reparto del trabajo

| | Persona A: exploración y recinto | Persona B: acceso, rutas, visitas y QR |
|---|---|---|
| Pantallas | Mapa, Buscador, Detalle, Eventos, Detalle evento, Favoritos, panel y formularios del encargado, panel admin, Registrar nodo, Moderar | Inicio, Login, Rutas, Detalle ruta, Ruta personalizada, QR, docente, guía, Solicitudes del recinto, Rutas oficiales |
| Tablas Room | recintos, eventos, favoritos, historial_estado, aperturas_especiales | usuarios, rutas, paradas_ruta, salidas_pedagogicas, solicitudes_guia, disponibilidad_guia, visitas_qr |
| Navegación | `navigation/NavExploracion.kt` | `navigation/NavRutasVisitas.kt` |
| Backend | `ms-recintos` | `ms-usuarios`, `ms-rutas` |

Archivos compartidos (se cambian solo con un PR que el otro aprueba): `Routes.kt`, `AppNavigation.kt`, `AppDatabase.kt`, `DatabaseProvider.kt`, `ui/`, `util/Validaciones.kt`, Gradle y Manifest.

## Ejecutar el backend

Requisitos: Java 21 o superior y MySQL en `localhost:3306`. Cada servicio crea su propia base de datos y carga datos de prueba al primer arranque.

```bash
cd backend/ms-recintos && ./mvnw spring-boot:run   # puerto 8081
cd backend/ms-usuarios && ./mvnw spring-boot:run   # puerto 8082
cd backend/ms-rutas    && ./mvnw spring-boot:run   # puerto 8083
```

El usuario y la clave de MySQL se configuran con las variables `DB_USER` y `DB_PASS` (por defecto `root` sin clave).
La documentación Swagger de cada servicio queda en `http://localhost:<puerto>/swagger-ui.html`.

Pruebas (usan H2 en memoria, no necesitan MySQL): `./mvnw test` dentro de cada servicio, o desde `backend/` para los tres.

| Servicio | Recursos principales |
|---|---|
| ms-recintos | `/api/recintos` (filtros, ficha, estado, historial, horarios, aperturas, multimedia), `/api/eventos` (cercanos, publicar, moderar), `/api/comunas`, `/api/tipos-recinto` |
| ms-usuarios | `/api/auth/login`, `/api/usuarios`, `/api/roles`, `/api/docentes`, `/api/guias` |
| ms-rutas | `/api/rutas`, `/api/salidas`, `/api/solicitudes`, `/api/asignaciones`, `/api/guias/{id}/disponibilidad`, `/api/guias/{id}/agenda` |

Endpoints agregados en la Prueba 3: `PUT /api/recintos/{id}/horarios` (reemplaza el horario semanal) y `GET /api/solicitudes/resumen` (solicitud con el estado de su asignación y el guía).

## Prueba 3

El detalle del plan está en `docs/PLAN_PRUEBA3.md`.

### Autenticación con token (JWT)

- `POST /api/auth/login` (ms-usuarios) devuelve los datos del usuario y un `token` JWT (HS256, 8 horas).
- La app lo envía en `Authorization: Bearer <token>`. Los tres servicios lo validan con el mismo secreto, configurado en la variable `JWT_SECRET` (por defecto trae uno solo para desarrollo).
- Sin token solo se puede leer el catálogo: recintos, eventos visibles, comunas, tipos y rutas. Sin token o con token vencido: 401. Rol sin permiso: 403.
- En Swagger, el botón **Authorize** permite pegar el token del login.

### Llamada entre microservicios

Al crear o editar una ruta, `ms-rutas` le pide a `ms-recintos` las coordenadas de cada parada y calcula la distancia y los minutos caminando (variable `RECINTOS_URL`, por defecto `http://localhost:8081`). Si `ms-recintos` no responde, devuelve 503.

### Conexión de la app

- Las URLs del backend salen de `local.properties` (no se sube al repo):
  ```properties
  api.host.debug=10.0.2.2          # emulador (por defecto)
  api.host.release=192.168.1.50    # IP del PC en la red local, para el APK release
  ```
- **Si la app no llega al backend** (aviso "Sin conexión" con los servicios levantados), se puede usar `adb reverse`, que redirige los puertos del dispositivo al PC por el cable USB o la conexión del emulador:
  1. Agregar `api.host.debug=localhost` en `local.properties` y volver a instalar la app (build debug).
  2. Con el emulador o teléfono conectado, ejecutar:
     ```powershell
     adb reverse tcp:8081 tcp:8081; adb reverse tcp:8082 tcp:8082; adb reverse tcp:8083 tcp:8083
     ```
  3. Comprobar con `adb reverse --list`. La redirección se pierde al reiniciar el emulador o desconectar el teléfono; hay que repetir el paso 2.

  Sirve en dos casos:
  - **Teléfono físico con build debug**, sin tener que configurar la IP del PC.
  - **Emuladores donde `10.0.2.2` no responde a la app**: en un emulador con API 37 la app quedaba en timeout hacia `10.0.2.2` aunque el puerto respondía desde `adb shell`; con `adb reverse` + `localhost` funcionó.

  Para volver a la configuración normal, quitar la línea de `local.properties` y ejecutar `adb reverse --remove-all`.
- Android solo permite HTTP sin cifrar hacia esos hosts (`network_security_config` generado por Gradle).
- La sesión queda guardada al cerrar la app. Si el backend responde 401, la app cierra la sesión y vuelve al login.
- Las visitas por QR y los favoritos quedan solo en el teléfono.
- **Galería (CU-03):** la ficha muestra las fotos de `GET /api/recintos/{id}/multimedia`. Son fotos reales de Wikimedia Commons (CC BY-SA), cargadas por `GaleriaInicial` en ms-recintos, con autor y licencia bajo cada imagen. Sin conexión se ven recuadros de referencia.
- **Aperturas especiales (CU-04):** son públicas (`GET /api/recintos/{id}/aperturas`), así que el visitante ve las que programó el encargado desde su teléfono.
- **Notificaciones de novedades (CU-07, simulado):** no hay servicio push. Al sincronizar, si un recinto en favoritos tiene un evento o una apertura especial nueva, la app muestra una notificación local. Requiere el permiso de notificaciones, que se pide al abrir la app en Android 13 o superior.

### APK firmado (release)

1. Crear la keystore **fuera del repositorio** (pide nombre y contraseñas):
   ```bash
   keytool -genkeypair -v -keystore C:/claves/red-patrimonial-release.jks -alias redpatrimonial -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Crear `keystore.properties` en la raíz del proyecto (está en `.gitignore`):
   ```properties
   storeFile=C:/claves/red-patrimonial-release.jks
   storePassword=...
   keyAlias=redpatrimonial
   keyPassword=...
   ```
3. Configurar `api.host.release` en `local.properties` con la IP del PC donde corre el backend, en la misma red Wi-Fi que el teléfono.
4. Generar el APK: `./gradlew :app:assembleRelease`. Queda en `app/build/outputs/apk/release/app-release.apk`. Sin `keystore.properties` se genera `app-release-unsigned.apk`.
5. Instalar en el teléfono: `adb install app/build/outputs/apk/release/app-release.apk`.

El release activa R8 (reduce y ofusca el código). Las reglas keep para los DTOs de Gson y los modelos de Room están en `app/src/main/keepRules/rules.keep`.
