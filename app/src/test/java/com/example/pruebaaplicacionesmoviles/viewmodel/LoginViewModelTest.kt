package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.MpazApp
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.LoginRequest
import com.example.pruebaaplicacionesmoviles.core.network.LoginResponse
import com.example.pruebaaplicacionesmoviles.core.network.MpazApi
import com.example.pruebaaplicacionesmoviles.core.network.SesionRemota
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import com.example.pruebaaplicacionesmoviles.data.model.Usuario
import com.example.pruebaaplicacionesmoviles.data.repository.MpazRepository
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: MpazApi
    private lateinit var repositorio: MpazRepository
    private lateinit var vm: LoginViewModel

    private fun json(texto: String): JsonObject = JsonParser.parseString(texto).asJsonObject
    private val est01 = json("""{"id":3,"codigoUsuario":"EST01","rol":"ESTUDIANTE"}""")

    private fun httpError(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        repositorio = mockk()
        coEvery { repositorio.buscarUsuario(any()) } returns null

        val app = mockk<MpazApp>()
        every { app.repositorio } returns repositorio
        every { app.preparacion } returns CompletableDeferred(Unit)

        mockkObject(ApiCliente)
        every { ApiCliente.servicio } returns api
        SesionRemota.cerrar()

        vm = LoginViewModel(app)
    }

    @After fun terminar() {
        unmockkAll()
        SesionRemota.cerrar()
        Dispatchers.resetMain()
    }

    private fun TestScope.ingresar(codigo: String = "est01", clave: String = "demo1234", rol: Rol? = Rol.ESTUDIANTE) {
        vm.actualizarUsuario(codigo)
        vm.actualizarClave(clave)
        rol?.let(vm::actualizarRol)
        vm.validarLogin()
        advanceUntilIdle()
    }

    // ---------- Validación local ----------

    @Test fun camposVaciosMuestranErrores() = runTest {
        vm.validarLogin()
        advanceUntilIdle()
        assertEquals("Ingresa tu usuario", vm.errorUsuario.value)
        assertEquals("Ingresa tu contraseña", vm.errorClave.value)
        assertEquals("Selecciona un rol", vm.errorRol.value)
        coVerify(exactly = 0) { api.login(any()) }
    }

    @Test fun escribirLimpiaElErrorDelCampo() {
        vm.validarLogin()
        vm.actualizarUsuario("EST01")
        vm.actualizarClave("x")
        vm.actualizarRol(Rol.DOCENTE)
        assertEquals("", vm.errorUsuario.value)
        assertEquals("", vm.errorClave.value)
        assertEquals("", vm.errorRol.value)
        assertEquals(Rol.DOCENTE, vm.rolSeleccionado.value)
    }

    // ---------- Login correcto ----------

    @Test fun loginCorrectoGuardaTokenYUsuario() = runTest {
        val enviado = slot<LoginRequest>()
        coEvery { api.login(capture(enviado)) } returns LoginResponse("jwt-123", est01)
        ingresar()

        assertEquals("EST01", enviado.captured.codigoUsuario)
        assertEquals("jwt-123", SesionRemota.token)
        assertEquals(Usuario(3, "EST01", Rol.ESTUDIANTE), vm.usuarioAutenticado.value)
        assertEquals(false, vm.cargando.value)
    }

    @Test fun usaLaFichaLocalSiCoincideElId() = runTest {
        coEvery { api.login(any()) } returns LoginResponse("jwt", est01)
        coEvery { repositorio.buscarUsuario("EST01") } returns
            Usuario(3, "EST01", Rol.ESTUDIANTE, curso = "2° Básico A", docenteId = 2)
        ingresar()
        assertEquals("2° Básico A", vm.usuarioAutenticado.value?.curso)
        assertEquals(2, vm.usuarioAutenticado.value?.docenteId)
    }

    @Test fun sinUsuarioEnLaRespuestaConsultaMiPerfil() = runTest {
        coEvery { api.login(any()) } returns LoginResponse("jwt", null)
        coEvery { api.miPerfil() } returns json("""{"usuario":{"usuarioId":"3","alias":"EST01","rol":"ESTUDIANTE"}}""")
        ingresar()
        assertEquals(3, vm.usuarioAutenticado.value?.id)
    }

    // ---------- Errores del servidor ----------

    @Test fun credencialesIncorrectas() = runTest {
        coEvery { api.login(any()) } throws httpError(401)
        ingresar()
        assertEquals("Usuario o contraseña incorrectos", vm.mensaje.value)
        assertNull(vm.usuarioAutenticado.value)
        assertNull(SesionRemota.token)
    }

    @Test fun cuentaDeshabilitada() = runTest {
        coEvery { api.login(any()) } throws httpError(403)
        ingresar()
        assertEquals("Tu cuenta está deshabilitada. Contacta al administrador.", vm.mensaje.value)
    }

    @Test fun errorInternoYSinConexion() = runTest {
        coEvery { api.login(any()) } throws httpError(500)
        ingresar()
        assertEquals("Error del servidor: 500", vm.mensaje.value)

        coEvery { api.login(any()) } throws IOException("timeout")
        vm.validarLogin()
        advanceUntilIdle()
        assertEquals("Error de conexión: timeout", vm.mensaje.value)
    }

    @Test fun respuestasIncompletasDelServidor() = runTest {
        coEvery { api.login(any()) } returns LoginResponse("", est01)
        ingresar()
        assertEquals("El servidor no entregó un token", vm.mensaje.value)

        coEvery { api.login(any()) } returns LoginResponse("jwt", json("""{"id":3,"codigoUsuario":"EST01"}"""))
        vm.validarLogin()
        advanceUntilIdle()
        assertEquals("El servidor no entregó el rol", vm.mensaje.value)

        coEvery { api.login(any()) } returns LoginResponse("jwt", json("""{"codigoUsuario":"EST01","rol":"ESTUDIANTE"}"""))
        vm.validarLogin()
        advanceUntilIdle()
        assertEquals("El servidor no entregó el ID", vm.mensaje.value)
        assertNull(SesionRemota.token)
    }

    @Test fun rolElegidoNoCoincide() = runTest {
        coEvery { api.login(any()) } returns LoginResponse("jwt", est01)
        ingresar(rol = Rol.DOCENTE)
        assertEquals("El usuario no corresponde al rol seleccionado", vm.mensaje.value)
        assertNull(vm.usuarioAutenticado.value)
    }

    // ---------- Sesión ----------

    @Test fun cerrarSesionLimpiaTodo() = runTest {
        coEvery { api.login(any()) } returns LoginResponse("jwt", est01)
        ingresar()
        vm.cerrarSesion()
        assertNull(vm.usuarioAutenticado.value)
        assertNull(SesionRemota.token)
        assertEquals("", vm.usuario.value)
        assertEquals("", vm.clave.value)
        assertNull(vm.rolSeleccionado.value)
    }

    @Test fun prepararIngresoTrasRegistro() = runTest {
        vm.validarLogin()
        vm.prepararIngreso("EST02", Rol.ESTUDIANTE, "Cuenta creada")
        assertEquals("EST02", vm.usuario.value)
        assertEquals(Rol.ESTUDIANTE, vm.rolSeleccionado.value)
        assertEquals("Cuenta creada", vm.aviso.value)
        assertEquals("", vm.errorUsuario.value)

        // Al intentar ingresar, el aviso desaparece.
        coEvery { api.login(any()) } throws httpError(401)
        vm.actualizarClave("demo1234")
        vm.validarLogin()
        advanceUntilIdle()
        assertEquals("", vm.aviso.value)
    }
}
