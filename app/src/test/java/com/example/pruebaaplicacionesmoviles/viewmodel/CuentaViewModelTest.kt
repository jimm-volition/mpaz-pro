package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.CuentaApi
import com.example.pruebaaplicacionesmoviles.core.network.PreguntaSeguridad
import com.example.pruebaaplicacionesmoviles.core.network.RecuperacionSolicitud
import com.example.pruebaaplicacionesmoviles.core.network.RegistroSolicitud
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CuentaViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: CuentaApi
    private lateinit var vm: CuentaViewModel

    private val pregunta = PREGUNTAS_SEGURIDAD.first()

    private fun httpError(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        vm = CuentaViewModel(api)
    }

    @After fun terminar() { Dispatchers.resetMain() }

    private fun llenarRegistroValido() {
        vm.registroCampo("codigo", " est02 ")
        vm.registroCampo("nombre", " Ana Pérez ")
        vm.registroCampo("clave", "clave1234")
        vm.registroCampo("confirmacion", "clave1234")
        vm.registroCampo("pregunta", pregunta)
        vm.registroCampo("respuesta", " Firulais ")
    }

    // ---------- Validador ----------

    @Test fun validadorCuentaReglasBasicas() {
        assertEquals("Ingresa el código de usuario", ValidadorCuenta.codigo(" "))
        assertEquals("Solo letras y números (3 a 30 caracteres)", ValidadorCuenta.codigo("ab"))
        assertEquals("", ValidadorCuenta.codigo("est02"))
        assertEquals("Ingresa una contraseña", ValidadorCuenta.clave(""))
        assertEquals("Mínimo 8 caracteres", ValidadorCuenta.clave("1234567"))
        assertEquals("", ValidadorCuenta.clave("12345678"))
    }

    @Test fun validadorConfirmacionYPregunta() {
        assertEquals("Repite la contraseña", ValidadorCuenta.confirmacion("abc", ""))
        assertEquals("Las contraseñas no coinciden", ValidadorCuenta.confirmacion("abc", "abd"))
        assertEquals("", ValidadorCuenta.confirmacion("abc", "abc"))
        assertEquals("Elige una pregunta de seguridad", ValidadorCuenta.pregunta(null))
        assertEquals("", ValidadorCuenta.pregunta(pregunta))
    }

    @Test fun validadorRespuesta() {
        assertEquals("Ingresa la respuesta", ValidadorCuenta.respuesta("  "))
        assertEquals("La respuesta es demasiado corta", ValidadorCuenta.respuesta("a"))
        assertEquals("Máximo 100 caracteres", ValidadorCuenta.respuesta("a".repeat(101)))
        assertEquals("", ValidadorCuenta.respuesta("azul"))
    }

    // ---------- Registro ----------

    @Test fun registroVacioMarcaTodosLosCampos() = runTest {
        vm.registrar()
        advanceUntilIdle()
        assertEquals(
            setOf("codigo", "nombre", "clave", "confirmacion", "pregunta", "respuesta"),
            vm.registro.value.errores.keys
        )
        coVerify(exactly = 0) { api.registrar(any()) }
    }

    @Test fun escribirEnUnCampoLimpiaSoloSuError() {
        vm.registrar()
        vm.registroCampo("codigo", "EST02")
        assertFalse("codigo" in vm.registro.value.errores)
        assertTrue("nombre" in vm.registro.value.errores)
    }

    @Test fun clavesDistintasNoSeEnvian() = runTest {
        llenarRegistroValido()
        vm.registroCampo("confirmacion", "otra12345")
        vm.registrar()
        advanceUntilIdle()
        assertEquals("Las contraseñas no coinciden", vm.registro.value.errores["confirmacion"])
        coVerify(exactly = 0) { api.registrar(any()) }
    }

    @Test fun registroExitosoNormalizaYEntregaCodigo() = runTest {
        val enviado = slot<RegistroSolicitud>()
        coEvery { api.registrar(capture(enviado)) } returns
            UsuarioRemoto(7, "EST02", "Ana Pérez", "ESTUDIANTE", true)

        llenarRegistroValido()
        vm.registrar()
        advanceUntilIdle()

        assertEquals("EST02", enviado.captured.codigoUsuario)
        assertEquals("Ana Pérez", enviado.captured.nombreCompleto)
        assertEquals("Firulais", enviado.captured.respuestaSeguridad)
        assertEquals("EST02", vm.registro.value.registrado)
        assertFalse(vm.registro.value.enviando)

        vm.reiniciarRegistro()
        assertNull(vm.registro.value.registrado)
        assertEquals("", vm.registro.value.codigo)
    }

    @Test fun registroCodigoDuplicado() = runTest {
        coEvery { api.registrar(any()) } throws httpError(409)
        llenarRegistroValido()
        vm.registrar()
        advanceUntilIdle()
        assertEquals("Ese código de usuario ya está en uso", vm.registro.value.error)
        assertNull(vm.registro.value.registrado)
    }

    @Test fun registroSinConexion() = runTest {
        coEvery { api.registrar(any()) } throws IOException()
        llenarRegistroValido()
        vm.registrar()
        advanceUntilIdle()
        assertEquals("Sin conexión con el servidor", vm.registro.value.error)
    }

    // ---------- Recuperación ----------

    @Test fun pasoUnoExigeCodigoValido() = runTest {
        vm.buscarPregunta()
        advanceUntilIdle()
        assertEquals("Ingresa el código de usuario", vm.recuperacion.value.errores["codigo"])
        coVerify(exactly = 0) { api.obtenerPregunta(any()) }
    }

    @Test fun pasoUnoMuestraPreguntaYAvanza() = runTest {
        coEvery { api.obtenerPregunta(any()) } returns PreguntaSeguridad("EST01", pregunta)
        vm.recuperacionCampo("codigo", "est01")
        vm.buscarPregunta()
        advanceUntilIdle()
        assertEquals(2, vm.recuperacion.value.paso)
        assertEquals(pregunta, vm.recuperacion.value.pregunta)
        assertEquals("EST01", vm.recuperacion.value.codigo)
    }

    @Test fun pasoUnoUsuarioInexistenteODeshabilitado() = runTest {
        vm.recuperacionCampo("codigo", "NADIE01")
        coEvery { api.obtenerPregunta(any()) } throws httpError(404)
        vm.buscarPregunta()
        advanceUntilIdle()
        assertEquals("No existe un usuario con ese código", vm.recuperacion.value.error)

        coEvery { api.obtenerPregunta(any()) } throws httpError(403)
        vm.buscarPregunta()
        advanceUntilIdle()
        assertEquals("Tu cuenta está deshabilitada. Contacta al administrador.", vm.recuperacion.value.error)

        coEvery { api.obtenerPregunta(any()) } throws httpError(409)
        vm.buscarPregunta()
        advanceUntilIdle()
        assertEquals(
            "La cuenta no tiene pregunta de seguridad. Contacta al administrador.",
            vm.recuperacion.value.error
        )
        assertEquals(1, vm.recuperacion.value.paso)
    }

    private fun irAlPasoDos() = runTest {
        coEvery { api.obtenerPregunta(any()) } returns PreguntaSeguridad("EST01", pregunta)
        vm.recuperacionCampo("codigo", "EST01")
        vm.buscarPregunta()
        advanceUntilIdle()
    }

    @Test fun pasoDosValidaCampos() = runTest {
        irAlPasoDos()
        vm.recuperacionCampo("nuevaClave", "corta")
        vm.cambiarClave()
        advanceUntilIdle()
        val errores = vm.recuperacion.value.errores
        assertEquals("Ingresa la respuesta", errores["respuesta"])
        assertEquals("Mínimo 8 caracteres", errores["nuevaClave"])
        assertEquals("Repite la contraseña", errores["confirmacion"])
    }

    @Test fun pasoDosRespuestaIncorrecta() = runTest {
        irAlPasoDos()
        coEvery { api.recuperar(any()) } returns Response.error(400, "".toResponseBody(null))
        vm.recuperacionCampo("respuesta", "otra")
        vm.recuperacionCampo("nuevaClave", "nueva12345")
        vm.recuperacionCampo("confirmacion", "nueva12345")
        vm.cambiarClave()
        advanceUntilIdle()
        assertEquals("La respuesta no es correcta", vm.recuperacion.value.error)
        assertFalse(vm.recuperacion.value.completado)
    }

    @Test fun pasoDosExitoso() = runTest {
        irAlPasoDos()
        val enviado = slot<RecuperacionSolicitud>()
        coEvery { api.recuperar(capture(enviado)) } returns Response.success(Unit)
        vm.recuperacionCampo("respuesta", " firulais ")
        vm.recuperacionCampo("nuevaClave", "nueva12345")
        vm.recuperacionCampo("confirmacion", "nueva12345")
        vm.cambiarClave()
        advanceUntilIdle()
        assertEquals("EST01", enviado.captured.codigoUsuario)
        assertEquals("firulais", enviado.captured.respuestaSeguridad)
        assertTrue(vm.recuperacion.value.completado)
    }

    @Test fun volverAlPasoUnoConservaCodigo() = runTest {
        irAlPasoDos()
        vm.recuperacionCampo("respuesta", "algo")
        vm.volverAlPasoUno()
        assertEquals(1, vm.recuperacion.value.paso)
        assertEquals("EST01", vm.recuperacion.value.codigo)
        assertEquals("", vm.recuperacion.value.respuesta)
        vm.reiniciarRecuperacion()
        assertEquals("", vm.recuperacion.value.codigo)
    }

    @Test fun mensajesDeErrorGenericos() {
        assertEquals("Sesión expirada, vuelve a iniciar sesión", mensajeErrorCuenta(httpError(401)))
        assertEquals("Error del servidor (500)", mensajeErrorCuenta(httpError(500)))
        assertEquals("falló", mensajeErrorCuenta(IllegalStateException("falló")))
        assertEquals("Error inesperado", mensajeErrorCuenta(IllegalStateException()))
    }
}
