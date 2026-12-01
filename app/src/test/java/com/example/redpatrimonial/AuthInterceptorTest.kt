package com.example.redpatrimonial

import com.example.redpatrimonial.network.AuthInterceptor
import com.example.redpatrimonial.network.SesionEvents
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Pruebas del interceptor contra un servidor HTTP falso (MockWebServer), sin Android ni backend.
 */
class AuthInterceptorTest {

    private lateinit var servidor: MockWebServer

    @Before
    fun iniciar() {
        servidor = MockWebServer()
        servidor.start()
    }

    @After
    fun detener() {
        servidor.shutdown()
    }

    private fun llamar(token: String?, codigo: Int = 200) {
        servidor.enqueue(MockResponse().setResponseCode(codigo))
        val cliente = OkHttpClient.Builder().addInterceptor(AuthInterceptor { token }).build()
        cliente.newCall(Request.Builder().url(servidor.url("/api/recintos")).build()).execute().close()
    }

    @Test
    fun conSesionAgregaElHeaderBearer() {
        llamar(token = "abc123")
        assertEquals("Bearer abc123", servidor.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun sinSesionNoAgregaHeader() {
        llamar(token = null)
        assertNull(servidor.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun un401ConTokenAvisaQueLaSesionExpiro() = runTest(UnconfinedTestDispatcher()) {
        val aviso = async { withTimeoutOrNull(2_000) { SesionEvents.expirada.first() } }
        llamar(token = "vencido", codigo = 401)
        assertNotNull(aviso.await())
    }

    @Test
    fun un401SinTokenNoAvisaNada() = runTest(UnconfinedTestDispatcher()) {
        val aviso = async { withTimeoutOrNull(500) { SesionEvents.expirada.first() } }
        llamar(token = null, codigo = 401)
        assertNull(aviso.await())
    }
}
