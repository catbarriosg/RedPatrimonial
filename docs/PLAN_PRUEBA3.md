# Plan Prueba 3 – Red Patrimonial (1 persona, desarrollo por etapas)

## Contexto
La versión anterior de este plan repartía el trabajo entre 2 personas (A/B). Ahora lo hace una sola persona, así que se quitan la "Fase 0 contrato" y la coordinación, y se ordena por dependencias reales: primero el backend con seguridad (para tener algo contra qué probar), después la red de la app, luego el login, el mapa y al final el release. Se incorporan las correcciones de la revisión: cleartext en release, lista explícita de GETs públicos, dependencia jjwt, `TokenStore` síncrono, evento de 401, caché por reemplazo, login offline de solo lectura, `JWT_SECRET` en los tests y user-agent de osmdroid.

Estado verificado: Spring Boot 3.5.14 en los 3 servicios (puertos 8081 recintos / 8082 usuarios / 8083 rutas). En la app no hay Retrofit, DataStore, mapas, location ni permiso `INTERNET`. `SesionViewModel` vive solo en memoria. Room usa `fallbackToDestructiveMigration(true)` (`database/DatabaseProvider.kt:41`). No hay recurso de visitas en el backend.

## Etapas (cada una = 1 commit/PR pequeño, se compila y prueba antes de pasar a la siguiente)

### Etapa 1 – JWT en el backend
- En los 3 `pom.xml`: agregar `io.jsonwebtoken:jjwt-api/jjwt-impl/jjwt-jackson` 0.12.x.
- En cada servicio, `security/JwtUtil.java` (generar/validar HS256, claims `sub`=idUsuario y `rol`, 8 h) y `security/JwtFilter.java` (`OncePerRequestFilter`, sin Spring Security completo). Responde 401 si falta o es inválido el token y 403 si el rol no alcanza. Se copian iguales en los 3 servicios.
- `jwt.secret=${JWT_SECRET:dev-secret-de-al-menos-32-bytes...}` en `application.properties` de main y de test.
- Rutas públicas (todo lo demás exige token):
  - recintos: `GET /api/recintos`, `/api/recintos/{id}`, `/{id}/horarios`, `/{id}/multimedia`, `/api/eventos`, `/api/eventos/cercanos`, `/api/eventos/{id}`, `/api/eventos/recinto/{id}`, `/api/comunas`, `/api/tipos-recinto`
  - rutas: `GET /api/rutas`, `/api/rutas/{id}`
  - usuarios: `POST /api/auth/login`
  - siempre: Swagger (`/swagger-ui/**`, `/v3/api-docs/**`)
- Escrituras en ms-recintos: rol ENCARGADO o ADMIN. Gestión de usuarios: solo ADMIN.
- ms-usuarios: `SesionDTO` + campo `token`; `UsuarioServiceImpl.login` lo genera.
- Tests: login devuelve token, clave mala da 401, endpoint protegido sin token da 401 y con token da 200.

### Etapa 2 – Llamada `ms-rutas` → `ms-recintos`
- `clients/RecintosClient.java` con `RestClient`, `recintos.url=${RECINTOS_URL:http://localhost:8081}`.
- `RutaServiceImpl` crear/editar: calcula `distanciaKm` y `trasladoDesdeAnteriorMin` con Haversine (portado de `ms-recintos/util/Distancia.java`). Si ms-recintos no responde, 503.
- `RutaServiceImplTest` con `RecintosClient` mockeado.

### Etapa 3 – Base de red en la app
- `libs.versions.toml` + `app/build.gradle.kts`: Retrofit, Gson converter, OkHttp + logging, DataStore. `buildConfig = true`. Se quita el `core-ktx` duplicado.
- Base URLs por `buildTypes` (`BuildConfig.URL_RECINTOS/USUARIOS/RUTAS`): hosts en `local.properties` con `api.host.debug` (por defecto `10.0.2.2`) y `api.host.release`.
- Manifest: `INTERNET`, `ACCESS_FINE/COARSE_LOCATION` y `networkSecurityConfig`. El XML lo genera Gradle por variante (`GenerarConfigRedTask`): HTTP solo hacia los hosts configurados. El token se excluye de los respaldos.
- `network/ApiClient.kt`, `network/TokenStore.kt` (DataStore + caché en memoria `@Volatile`, con `token()`, `guardar()`, `borrar()`), `network/AuthInterceptor.kt` (agrega el header y, ante un 401, emite en `SesionEvents.expirada: SharedFlow<Unit>`).

### Etapa 4 – Recintos/eventos desde la API
- `network/api/RecintosApi.kt`, `network/dto/` con los mappers (`nombreOficial→nombre`, catálogos id→string, `Horario[]`→semana/sábado/domingo, fechas→fecha+hora, `visibilidad→visible`, Long→Int).
- `RecintoRepository`/`EventoRepository(dao, api)` con `refrescar()`: `@Transaction deleteAll + insertAll` en Room. La UI sigue leyendo el `Flow`. Si falla la red, error suave y se muestra la caché.
- Ajustar los ViewModels que los construyen. Favoritos siguen locales.

### Etapa 5 – Login con token y sesión persistente
- `UsuariosApi.kt`. `UsuarioRepository.validar()` llama a `/api/auth/login` y guarda el token.
- Fallback offline para usuarios demo: modo solo lectura, sin cerrar la sesión.
- `SesionViewModel` restaura la sesión desde DataStore, `cerrar()` borra el token y observa `SesionEvents.expirada` para volver al login.
- `LoginViewModel`/`LoginScreen`: errores de red y de credenciales por separado.
- Escrituras de encargado/admin (ficha, horarios, estado, aperturas, eventos, registro de nodo, moderación) pasan a la API: primero el servidor y, si acepta, Room. Errores con el mensaje del backend.
- Backend: nuevo `PUT /api/recintos/{id}/horarios` en ms-recintos (reemplaza el horario semanal; antes solo se podía agregar).

### Etapa 6 – Rutas, salidas, solicitudes y visitas
- `RutasApi.kt` + DTOs (`duracionTotalMin→duracionMin`, paradas anidadas ↔ `paradas_ruta` según el orden en la lista, `LocalDateTime↔Long`).
- `RutaRepository`/`VisitaRepository(dao, api)` + `refrescar()`; ajustar sus ViewModels.
- Rutas: las del servidor usan su id (positivo); las que crea un visitante sin sesión quedan solo en el teléfono con id negativo y refrescar no las borra. Con sesión, las rutas nuevas se crean en ms-rutas (que calcula la distancia real con ms-recintos).
- Salidas, solicitudes, asignaciones y disponibilidad: escrituras primero en ms-rutas, luego Room; cada panel sincroniza su parte (docente, recinto o guía).
- Backend: nuevo `GET /api/solicitudes/resumen` en ms-rutas, que entrega cada solicitud con el estado combinado de su asignación (PENDIENTE, ASIGNADA, ACEPTADA, RECHAZADA) y el guía.
- Visitas QR: quedan locales (el backend no tiene ese recurso).

### Etapa 7 – Mapa real + GPS
- osmdroid en `AndroidView` con mosaicos de **MapTiler** (cuenta gratuita; key en `local.properties` como `mapa.apikey`, fuera del repo). Los servidores de OpenStreetMap (`tile.openstreetmap.org`) bloquean la app y CARTO ahora exige key; sin key se usa OSM como respaldo.
- Reescribir `view/HomeScreen.kt`: marcadores desde `MapaViewModel`, tarjeta inferior y marcador "Tú".
- `util/UbicacionProvider.kt` (play-services-location + permiso en runtime, `StateFlow`, fallback a la Plaza de Armas).
- `CalculadoraTiempos.distanciaDesdeUsuarioKm(lat, lon, origenLat = LATITUD_SIMULADA, origenLon = LONGITUD_SIMULADA)`.

### Etapa 8 – APK release firmado
- Keystore fuera del repo; agregar `*.jks` y `keystore.properties` al `.gitignore`. `signingConfigs.release`, minify y reglas keep (Retrofit/Gson/DTOs/Room/osmdroid) en `app/src/main/keepRules/rules.keep`.
- Generar `app-release.apk`, probarlo en un dispositivo y documentarlo en el README. Para depurar en un dispositivo físico: `adb reverse tcp:808X tcp:808X`.

## Forma de trabajo
Una etapa por vez, en orden: se compila y se prueba (`./mvnw test` o `./gradlew test`) antes de pasar a la siguiente. Rama de trabajo: `Santiago-dev`, PR hacia `develop`.

## Verificación final
1. `./mvnw test` en `backend/` pasa.
2. Swagger: login → token → POST protegido OK; sin token, 401. Crear una ruta y ver la distancia calculada.
3. Emulador como visitante: mapa con recintos de la API + GPS (Extended controls → Location). Backend apagado → la caché sigue visible.
4. `encargado@demo.cl`/`1234` → cambiar el estado → se refleja en el backend. Reabrir la app → la sesión se mantiene.
5. APK release en un dispositivo real.
6. `./gradlew test` pasa.
