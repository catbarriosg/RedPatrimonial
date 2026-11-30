import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)

}

// Hosts del backend, configurables en local.properties (no se sube al repo):
//   api.host.debug=10.0.2.2        -> emulador (por defecto). Con "adb reverse" en un teléfono: localhost
//   api.host.release=192.168.1.50  -> IP de la máquina en la LAN o servidor donde se despliegue
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val hostDebug: String = propiedadesLocales.getProperty("api.host.debug", "10.0.2.2")
val hostRelease: String = propiedadesLocales.getProperty("api.host.release", "10.0.2.2")
// API key de MapTiler para los mosaicos del mapa (cuenta gratuita en maptiler.com). No se sube al repo:
//   mapa.apikey=TU_KEY
val mapaApiKey: String = propiedadesLocales.getProperty("mapa.apikey", "")

// Las tres URLs base de los microservicios, como constantes de BuildConfig
fun com.android.build.api.dsl.ApplicationBuildType.urlsBackend(host: String) {
    buildConfigField("String", "URL_RECINTOS", "\"http://$host:8081/\"")
    buildConfigField("String", "URL_USUARIOS", "\"http://$host:8082/\"")
    buildConfigField("String", "URL_RUTAS", "\"http://$host:8083/\"")
}

android {
    namespace = "com.example.redpatrimonial"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.redpatrimonial"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "MAPA_API_KEY", "\"$mapaApiKey\"")
    }

    buildTypes {
        debug {
            urlsBackend(hostDebug)
        }
        release {
            urlsBackend(hostRelease)
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

}

/**
 * Genera res/xml/network_security_config.xml para cada variante.
 * Android bloquea HTTP sin cifrar por defecto; este archivo lo permite SOLO hacia los hosts del backend
 * (en debug: emulador y localhost; en release: el host configurado en api.host.release).
 */
abstract class GenerarConfigRedTask : DefaultTask() {
    @get:Input
    abstract val hosts: ListProperty<String>

    @get:OutputDirectory
    abstract val salida: DirectoryProperty

    @TaskAction
    fun generar() {
        val dominios = hosts.get().distinct().joinToString("\n") {
            "        <domain includeSubdomains=\"false\">$it</domain>"
        }
        val archivo = salida.file("xml/network_security_config.xml").get().asFile
        archivo.parentFile.mkdirs()
        archivo.writeText(
            """
            |<?xml version="1.0" encoding="utf-8"?>
            |<!-- Archivo generado por app/build.gradle.kts (GenerarConfigRedTask). No editar a mano. -->
            |<network-security-config>
            |    <domain-config cleartextTrafficPermitted="true">
            |$dominios
            |    </domain-config>
            |</network-security-config>
            |""".trimMargin()
        )
    }
}

androidComponents {
    onVariants { variante ->
        val hosts = if (variante.buildType == "release") {
            listOf(hostRelease)
        } else {
            listOf(hostDebug, "10.0.2.2", "localhost", "127.0.0.1")
        }
        val tarea = tasks.register<GenerarConfigRedTask>(
            "generar${variante.name.replaceFirstChar { it.uppercase() }}ConfigRed"
        ) {
            this.hosts.set(hosts)
        }
        variante.sources.res?.addGeneratedSourceDirectory(tarea, GenerarConfigRedTask::salida)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.core.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    ksp("androidx.room:room-compiler:2.8.3")

    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)

    // Íconos Material para la barra inferior y las pantallas
    implementation(libs.androidx.compose.material.icons.extended)

    // Cámara y lectura de códigos QR
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)

    // Generación del código QR de cada recinto
    implementation(libs.zxing.core)

    // Conexión con los microservicios: Retrofit (API REST) + Gson (JSON) + OkHttp (HTTP, interceptores, logs)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Guarda el token y los datos de la sesión entre aperturas de la app
    implementation(libs.androidx.datastore.preferences)

    // Mapa real con OpenStreetMap (no necesita API key) y ubicación GPS del usuario
    implementation(libs.osmdroid.android)
    implementation(libs.play.services.location)
}
