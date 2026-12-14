package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.AdminApi
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioSolicitud
import com.example.pruebaaplicacionesmoviles.data.model.Rol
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
class AdminViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: AdminApi
    private lateinit var vm: AdminViewModel

    private val estudiante = UsuarioRemoto(3, "EST01", "Estudiante Demo", "ESTUDIANTE", true)
    private val docente = UsuarioRemoto(2, "DOC01", "Docente Demo", "DOCENTE", true)
    private val inactivo = UsuarioRemoto(9, "EST09", "Ex Estudiante", "ESTUDIANTE", false)

    private fun httpError(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        coEvery { api.listarUsuarios() } returns listOf(estudiante, docente, inactivo)
        vm = AdminViewModel(api)
    }

    @After fun terminar() { Dispatchers.resetMain() }

    // --- Validador ---

    @Test fun validadorExigeTodosLosCamposAlCrear() {
        val e = ValidadorUsuario.validar("", "", "", null, esEdicion = false)
        assertTrue(e.hayErrores)
        assertEquals("Ingresa el código de usuario", e.codigo)
        assertEquals("Ingresa el nombre completo", e.nombre)
        assertEquals("Ingresa una contraseña", e.clave)
        assertEquals("Selecciona un rol", e.rol)
    }

    @Test fun validadorRechazaFormatosInvalidos() {
        val e = ValidadorUsuario.validar("e-1", "Al", "corta", Rol.DOCENTE, esEdicion = false)
        assertEquals("Solo letras y números (3 a 30 caracteres)", e.codigo)
        assertEquals("El nombre es demasiado corto", e.nombre)
        assertEquals("Mínimo 8 caracteres", e.clave)
        assertEquals("", e.rol)
    }

    @Test fun validadorLimitaLargos() {
        val e = ValidadorUsuario.validar("EST02", "a".repeat(151), "x".repeat(73), Rol.ESTUDIANTE, false)
        assertEquals("Máximo 150 caracteres", e.nombre)
        assertEquals("Máximo 72 caracteres", e.clave)
    }

    @Test fun validadorPermiteClaveVaciaAlEditar() {
        val e = ValidadorUsuario.validar("est02", "Ana Pérez", "", Rol.ESTUDIANTE, esEdicion = true)
        assertFalse(e.hayErrores)
    }

    // --- Carga y filtro ---

    @Test fun cargaUsuariosOrdenadosPorRol() = runTest {
        vm.cargarUsuarios()
        advanceUntilIdle()
        val codigos = vm.estado.value.usuarios.map { it.codigoUsuario }
        assertEquals(listOf("DOC01", "EST01", "EST09"), codigos)
        assertFalse(vm.estado.value.cargando)
    }

    @Test fun filtraPorRol() = runTest {
        vm.cargarUsuarios()
        advanceUntilIdle()
        vm.filtrarPorRol(Rol.DOCENTE)
        assertEquals(listOf(docente), vm.estado.value.usuariosFiltrados)
        vm.filtrarPorRol(null)
        assertEquals(3, vm.estado.value.usuariosFiltrados.size)
    }

    @Test fun errorDeConexionAlCargar() = runTest {
        coEvery { api.listarUsuarios() } throws IOException("sin red")
        vm.cargarUsuarios()
        advanceUntilIdle()
        assertEquals("Sin conexión con el servidor", vm.estado.value.error)
    }

    @Test fun sinPermisoAlCargar() = runTest {
        coEvery { api.listarUsuarios() } throws httpError(403)
        vm.cargarUsuarios()
        advanceUntilIdle()
        assertEquals("Tu perfil no tiene permiso para esta acción", vm.estado.value.error)
    }

    // --- Crear / editar ---

    @Test fun formularioInvalidoNoLlamaAlServidor() = runTest {
        vm.nuevoUsuario()
        vm.guardar()
        advanceUntilIdle()
        assertTrue(vm.estado.value.errores.hayErrores)
        coVerify(exactly = 0) { api.crearUsuario(any()) }
    }

    @Test fun editarCampoLimpiaSuError() {
        vm.nuevoUsuario()
        vm.guardar()
        vm.actualizarCodigo("EST02")
        vm.actualizarNombre("Ana")
        vm.actualizarClave("12345678")
        vm.actualizarRol(Rol.ESTUDIANTE)
        assertFalse(vm.estado.value.errores.hayErrores)
    }

    @Test fun creaUsuarioNormalizandoCodigo() = runTest {
        val enviado = slot<UsuarioSolicitud>()
        coEvery { api.crearUsuario(capture(enviado)) } returns estudiante
        vm.nuevoUsuario()
        vm.actualizarCodigo(" est02 ")
        vm.actualizarNombre(" Ana Pérez ")
        vm.actualizarClave("demo12345")
        vm.actualizarRol(Rol.ESTUDIANTE)
        vm.guardar()
        advanceUntilIdle()

        assertEquals("EST02", enviado.captured.codigoUsuario)
        assertEquals("Ana Pérez", enviado.captured.nombreCompleto)
        assertEquals("ESTUDIANTE", enviado.captured.rol)
        assertEquals("Usuario EST02 creado", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.formularioVisible)
        assertFalse(vm.estado.value.guardando)
    }

    @Test fun codigoDuplicadoMuestraConflicto() = runTest {
        coEvery { api.crearUsuario(any()) } throws httpError(409)
        vm.nuevoUsuario()
        vm.actualizarCodigo("EST01")
        vm.actualizarNombre("Otro")
        vm.actualizarClave("demo12345")
        vm.actualizarRol(Rol.ESTUDIANTE)
        vm.guardar()
        advanceUntilIdle()
        assertEquals("El código de usuario ya existe", vm.estado.value.error)
        assertTrue(vm.estado.value.formularioVisible)
    }

    @Test fun editarCargaDatosYNoEnviaClaveVacia() = runTest {
        vm.cargarUsuarios()
        advanceUntilIdle()
        val enviado = slot<UsuarioSolicitud>()
        coEvery { api.actualizarUsuario(2, capture(enviado)) } returns docente

        vm.editarUsuario(docente)
        assertEquals("DOC01", vm.estado.value.codigo)
        assertEquals(Rol.DOCENTE, vm.estado.value.rol)

        vm.actualizarNombre("Docente Editado")
        vm.guardar()
        advanceUntilIdle()

        assertNull(enviado.captured.clave)
        assertEquals("Docente Editado", enviado.captured.nombreCompleto)
        assertEquals("Usuario actualizado", vm.estado.value.mensaje)
    }

    @Test fun cerrarFormularioOcultaYLimpiaEdicion() {
        vm.editarUsuario(docente)
        vm.cerrarFormulario()
        assertFalse(vm.estado.value.formularioVisible)
        assertNull(vm.estado.value.editandoId)
    }

    // --- Activar / desactivar ---

    @Test fun desactivaUsuarioActivo() = runTest {
        coEvery { api.desactivarUsuario(3) } returns Response.success(Unit)
        vm.cambiarActivo(estudiante)
        advanceUntilIdle()
        assertEquals("EST01 desactivado", vm.estado.value.mensaje)
        coVerify { api.desactivarUsuario(3) }
    }

    @Test fun reactivaUsuarioInactivo() = runTest {
        val enviado = slot<UsuarioSolicitud>()
        coEvery { api.actualizarUsuario(9, capture(enviado)) } returns inactivo.copy(activo = true)
        vm.cambiarActivo(inactivo)
        advanceUntilIdle()
        assertTrue(enviado.captured.activo)
        assertEquals("EST09 reactivado", vm.estado.value.mensaje)
    }

    @Test fun noPuedeDesactivarseASiMismo() = runTest {
        coEvery { api.desactivarUsuario(3) } returns
            Response.error(400, "".toResponseBody(null))
        vm.cambiarActivo(estudiante)
        advanceUntilIdle()
        assertEquals(
            "Datos inválidos o acción no permitida sobre tu propia cuenta",
            vm.estado.value.error
        )
    }

    @Test fun limpiarReiniciaEstado() = runTest {
        vm.cargarUsuarios()
        advanceUntilIdle()
        vm.limpiar()
        assertTrue(vm.estado.value.usuarios.isEmpty())
    }
}
