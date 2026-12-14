package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.CuentaApi
import com.example.pruebaaplicacionesmoviles.core.network.PerfilSolicitud
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class PerfilViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: CuentaApi
    private lateinit var vm: PerfilViewModel

    private val yo = UsuarioRemoto(3, "EST01", "Estudiante Demo", "ESTUDIANTE", true)

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        coEvery { api.miPerfil() } returns yo
        vm = PerfilViewModel(api)
    }

    @After fun terminar() { Dispatchers.resetMain() }

    private fun TestScope.cargado() {
        vm.cargar()
        advanceUntilIdle()
    }

    @Test fun cargaDatosDelUsuario() = runTest {
        cargado()
        val s = vm.estado.value
        assertEquals("EST01", s.codigo)
        assertEquals("ESTUDIANTE", s.rol)
        assertEquals("Estudiante Demo", s.nombre)
        assertFalse(s.cargando)
        assertFalse(s.hayCambios)
    }

    @Test fun errorAlCargar() = runTest {
        coEvery { api.miPerfil() } throws IOException()
        cargado()
        assertEquals("Sin conexión con el servidor", vm.estado.value.error)
    }

    @Test fun sinCambiosNoLlamaAlServidor() = runTest {
        cargado()
        vm.guardar()
        advanceUntilIdle()
        assertEquals("No hay cambios que guardar", vm.estado.value.mensaje)
        coVerify(exactly = 0) { api.actualizarPerfil(any()) }
        vm.descartarMensaje()
        assertNull(vm.estado.value.mensaje)
    }

    @Test fun cambiarSoloNombreNoPideClave() = runTest {
        cargado()
        val enviado = slot<PerfilSolicitud>()
        coEvery { api.actualizarPerfil(capture(enviado)) } returns yo.copy(nombreCompleto = "Ana Pérez")
        vm.campo("nombre", " Ana Pérez ")
        assertFalse(vm.estado.value.pideClaveActual)
        vm.guardar()
        advanceUntilIdle()

        assertEquals("Ana Pérez", enviado.captured.nombreCompleto)
        assertNull(enviado.captured.claveActual)
        assertNull(enviado.captured.nuevaClave)
        assertEquals("Perfil actualizado", vm.estado.value.mensaje)
        assertEquals("Ana Pérez", vm.estado.value.nombreOriginal)
    }

    @Test fun nombreInvalido() = runTest {
        cargado()
        vm.campo("nombre", "A")
        vm.guardar()
        advanceUntilIdle()
        assertEquals("El nombre es demasiado corto", vm.estado.value.errores["nombre"])
    }

    @Test fun cambioDeClaveExigeClaveActualYConfirmacion() = runTest {
        cargado()
        vm.alternarCambioClave(true)
        assertTrue(vm.estado.value.pideClaveActual)
        vm.campo("nuevaClave", "nueva12345")
        vm.campo("confirmacion", "distinta1")
        vm.guardar()
        advanceUntilIdle()
        val errores = vm.estado.value.errores
        assertEquals("Ingresa tu contraseña actual", errores["claveActual"])
        assertEquals("Las contraseñas no coinciden", errores["confirmacion"])
        coVerify(exactly = 0) { api.actualizarPerfil(any()) }
    }

    @Test fun nuevaClaveDebeSerDistinta() = runTest {
        cargado()
        vm.alternarCambioClave(true)
        vm.campo("claveActual", "demo1234")
        vm.campo("nuevaClave", "demo1234")
        vm.campo("confirmacion", "demo1234")
        vm.guardar()
        advanceUntilIdle()
        assertEquals("Debe ser distinta de la actual", vm.estado.value.errores["nuevaClave"])
    }

    @Test fun cambioDeClaveExitosoLimpiaFormulario() = runTest {
        cargado()
        val enviado = slot<PerfilSolicitud>()
        coEvery { api.actualizarPerfil(capture(enviado)) } returns yo
        vm.alternarCambioClave(true)
        vm.campo("claveActual", "demo1234")
        vm.campo("nuevaClave", "nueva12345")
        vm.campo("confirmacion", "nueva12345")
        vm.guardar()
        advanceUntilIdle()

        assertNull(enviado.captured.nombreCompleto)
        assertEquals("demo1234", enviado.captured.claveActual)
        assertEquals("nueva12345", enviado.captured.nuevaClave)
        val s = vm.estado.value
        assertFalse(s.cambiarClave)
        assertEquals("", s.claveActual)
        assertEquals("Perfil actualizado", s.mensaje)
    }

    @Test fun claveActualIncorrecta() = runTest {
        cargado()
        coEvery { api.actualizarPerfil(any()) } throws
            HttpException(Response.error<Any>(400, "".toResponseBody(null)))
        vm.alternarCambioClave(true)
        vm.campo("claveActual", "mala1234")
        vm.campo("nuevaClave", "nueva12345")
        vm.campo("confirmacion", "nueva12345")
        vm.guardar()
        advanceUntilIdle()
        assertEquals("La contraseña actual no es correcta", vm.estado.value.error)
        assertTrue(vm.estado.value.cambiarClave)
    }

    @Test fun cambioDePreguntaValidaYEnvia() = runTest {
        cargado()
        vm.alternarCambioPregunta(true)
        vm.campo("claveActual", "demo1234")
        vm.guardar()
        advanceUntilIdle()
        assertEquals("Elige una pregunta de seguridad", vm.estado.value.errores["pregunta"])
        assertEquals("Ingresa la respuesta", vm.estado.value.errores["respuesta"])

        val enviado = slot<PerfilSolicitud>()
        coEvery { api.actualizarPerfil(capture(enviado)) } returns yo
        vm.campo("pregunta", PREGUNTAS_SEGURIDAD[1])
        vm.campo("respuesta", " Santiago ")
        vm.guardar()
        advanceUntilIdle()
        assertEquals(PREGUNTAS_SEGURIDAD[1], enviado.captured.preguntaSeguridad)
        assertEquals("Santiago", enviado.captured.respuestaSeguridad)
        assertFalse(vm.estado.value.cambiarPregunta)
    }

    @Test fun desactivarInterruptoresLimpiaCampos() = runTest {
        cargado()
        vm.alternarCambioClave(true)
        vm.campo("nuevaClave", "algo12345")
        vm.alternarCambioClave(false)
        assertEquals("", vm.estado.value.nuevaClave)
        vm.alternarCambioPregunta(true)
        vm.campo("pregunta", PREGUNTAS_SEGURIDAD[0])
        vm.alternarCambioPregunta(false)
        assertNull(vm.estado.value.pregunta)
        assertFalse(vm.estado.value.hayCambios)
    }

    @Test fun limpiarReiniciaEstado() = runTest {
        cargado()
        vm.limpiar()
        assertEquals("", vm.estado.value.codigo)
    }
}
