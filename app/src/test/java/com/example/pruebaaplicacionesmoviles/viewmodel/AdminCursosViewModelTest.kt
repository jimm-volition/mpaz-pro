package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.AdminApi
import com.example.pruebaaplicacionesmoviles.core.network.CursoAdminRemoto
import com.example.pruebaaplicacionesmoviles.core.network.MatriculaRemota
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
class AdminCursosViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: AdminApi
    private lateinit var vm: AdminCursosViewModel

    private val doc01 = UsuarioRemoto(2, "DOC01", "Docente Demo", "DOCENTE")
    private val docInactivo = UsuarioRemoto(8, "DOC02", "Docente Baja", "DOCENTE", activo = false)
    private val est01 = UsuarioRemoto(3, "EST01", "Estudiante Demo", "ESTUDIANTE")
    private val est02 = UsuarioRemoto(5, "EST02", "Ana Pérez", "ESTUDIANTE")
    private val adm = UsuarioRemoto(4, "ADM01", "Admin", "ADMIN")
    private val curso2025 = CursoAdminRemoto(9, "2° Básico B", 2025, 2)
    private val curso2026 = CursoAdminRemoto(1, "2° Básico A", 2026, 2)
    private val matEst01 = MatriculaRemota(1, 1, 3, true)

    private fun httpError(codigo: Int) =
        HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        coEvery { api.listarUsuarios() } returns listOf(doc01, docInactivo, est01, est02, adm)
        coEvery { api.listarCursos() } returns listOf(curso2025, curso2026)
        coEvery { api.matriculasDelCurso(1) } returns listOf(matEst01)
        vm = AdminCursosViewModel(api)
    }

    @After fun terminar() { Dispatchers.resetMain() }

    private fun TestScope.cargado() {
        vm.cargar()
        advanceUntilIdle()
    }

    private fun TestScope.cursoAbierto() {
        cargado()
        vm.alternarCurso(1)
        advanceUntilIdle()
    }

    // ---------- Validador ----------

    @Test fun validadorDeCurso() {
        assertEquals("Ingresa el nombre del curso", ValidadorCurso.nombre(" "))
        assertEquals("Máximo 100 caracteres", ValidadorCurso.nombre("x".repeat(101)))
        assertEquals("", ValidadorCurso.nombre("2° Básico B"))
        assertEquals("Ingresa el año escolar", ValidadorCurso.anio(""))
        assertEquals("Debe ser un número (ej. 2026)", ValidadorCurso.anio("20x6"))
        assertEquals("Año fuera de rango (2020 a 2100)", ValidadorCurso.anio("1999"))
        assertEquals("", ValidadorCurso.anio("2026"))
        assertEquals("Elige el docente a cargo", ValidadorCurso.docente(null))
        assertEquals("", ValidadorCurso.docente(2))
    }

    // ---------- Carga ----------

    @Test fun cargaCursosOrdenadosYSoloDocentesActivos() = runTest {
        cargado()
        val s = vm.estado.value
        assertEquals(listOf(2026, 2025), s.cursos.map { it.anioEscolar })
        assertEquals(listOf(doc01), s.docentes)
        assertEquals("DOC01 · Docente Demo", s.nombreDe(2))
        assertEquals("Usuario 99", s.nombreDe(99))
        assertFalse(s.cargando)
    }

    @Test fun errorAlCargar() = runTest {
        coEvery { api.listarCursos() } throws IOException()
        cargado()
        assertEquals("Sin conexión con el servidor", vm.estado.value.error)
        vm.descartarMensajes()
        assertNull(vm.estado.value.error)
    }

    // ---------- Crear curso ----------

    @Test fun cursoInvalidoNoSeEnvia() = runTest {
        cargado()
        vm.nuevoCurso()
        vm.actualizarNombre("")
        vm.actualizarAnio("")
        vm.crearCurso()
        advanceUntilIdle()
        assertEquals(setOf("nombre", "anio", "docente"), vm.estado.value.errores.keys)
        coVerify(exactly = 0) { api.crearCurso(any()) }
    }

    @Test fun escribirLimpiaErrorYAnioSoloAceptaDigitos() = runTest {
        vm.crearCurso()
        vm.actualizarAnio("20a26x7")
        vm.actualizarNombre("Curso")
        vm.elegirDocente(2)
        assertEquals("2026", vm.estado.value.anio)
        assertTrue(vm.estado.value.errores.isEmpty())
    }

    @Test fun crearCursoEnviaYRecarga() = runTest {
        cargado()
        val enviado = slot<CursoAdminRemoto>()
        coEvery { api.crearCurso(capture(enviado)) } returns curso2025.copy(id = 10)
        vm.nuevoCurso()
        vm.actualizarNombre("  2° Básico C ")
        vm.elegirDocente(2)
        vm.crearCurso()
        advanceUntilIdle()

        assertEquals("2° Básico C", enviado.captured.nombre)
        assertEquals(2026, enviado.captured.anioEscolar)
        assertEquals(2L, enviado.captured.docenteId)
        assertEquals("Curso 2° Básico C creado", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.formularioVisible)
        coVerify(exactly = 2) { api.listarCursos() }
    }

    @Test fun cursoDuplicado() = runTest {
        cargado()
        coEvery { api.crearCurso(any()) } throws httpError(409)
        vm.nuevoCurso()
        vm.actualizarNombre("2° Básico A")
        vm.elegirDocente(2)
        vm.crearCurso()
        advanceUntilIdle()
        assertEquals("Ya existe (curso con ese nombre y año, o matrícula repetida)", vm.estado.value.error)
        assertTrue(vm.estado.value.formularioVisible)
        vm.cerrarFormulario()
        assertFalse(vm.estado.value.formularioVisible)
    }

    // ---------- Matrículas ----------

    @Test fun abrirCursoMuestraMatriculadosYDisponibles() = runTest {
        cursoAbierto()
        val s = vm.estado.value
        assertEquals(1L, s.cursoAbierto)
        assertEquals(listOf(matEst01), s.matriculas)
        assertEquals(listOf(est02), s.estudiantesDisponibles)

        vm.alternarCurso(1)
        assertNull(vm.estado.value.cursoAbierto)
        assertTrue(vm.estado.value.matriculas.isEmpty())
    }

    @Test fun errorAlAbrirCurso() = runTest {
        cargado()
        coEvery { api.matriculasDelCurso(9) } throws httpError(403)
        vm.alternarCurso(9)
        advanceUntilIdle()
        assertEquals("Tu perfil no tiene permiso para esta acción", vm.estado.value.error)
    }

    @Test fun matricularSinElegirAvisa() = runTest {
        cursoAbierto()
        vm.matricular()
        assertEquals("Elige un estudiante para matricular", vm.estado.value.error)
        coVerify(exactly = 0) { api.matricular(any()) }
    }

    @Test fun matricularSinCursoAbiertoNoHaceNada() = runTest {
        vm.elegirEstudiante(5)
        vm.matricular()
        advanceUntilIdle()
        coVerify(exactly = 0) { api.matricular(any()) }
    }

    @Test fun matricularEstudianteNuevo() = runTest {
        cursoAbierto()
        val enviada = slot<MatriculaRemota>()
        coEvery { api.matricular(capture(enviada)) } returns MatriculaRemota(2, 1, 5)
        coEvery { api.matriculasDelCurso(1) } returns listOf(matEst01, MatriculaRemota(2, 1, 5))
        vm.elegirEstudiante(5)
        vm.matricular()
        advanceUntilIdle()

        assertEquals(1L, enviada.captured.cursoId)
        assertEquals(5L, enviada.captured.estudianteId)
        assertEquals("Matriculado: EST02 · Ana Pérez", vm.estado.value.mensaje)
        assertTrue(vm.estado.value.estudiantesDisponibles.isEmpty())
        assertNull(vm.estado.value.estudianteElegido)
    }

    @Test fun matricularReactivaUnaMatriculaAnterior() = runTest {
        val inactiva = MatriculaRemota(7, 1, 5, activo = false)
        coEvery { api.matriculasDelCurso(1) } returns listOf(matEst01, inactiva)
        cursoAbierto()
        assertTrue(vm.estado.value.estudiantesDisponibles.any { it.id == 5L })

        val enviada = slot<MatriculaRemota>()
        coEvery { api.actualizarMatricula(7, capture(enviada)) } returns inactiva.copy(activo = true)
        vm.elegirEstudiante(5)
        vm.matricular()
        advanceUntilIdle()
        assertTrue(enviada.captured.activo)
        coVerify(exactly = 0) { api.matricular(any()) }
    }

    @Test fun desactivarYReactivarMatricula() = runTest {
        cursoAbierto()
        coEvery { api.desactivarMatricula(1) } returns Response.success(Unit)
        vm.cambiarMatricula(matEst01)
        advanceUntilIdle()
        assertEquals("Matrícula desactivada", vm.estado.value.mensaje)

        coEvery { api.actualizarMatricula(1, any()) } returns matEst01
        vm.cambiarMatricula(matEst01.copy(activo = false))
        advanceUntilIdle()
        assertEquals("Matrícula reactivada", vm.estado.value.mensaje)
    }

    @Test fun errorAlDesactivarMatricula() = runTest {
        cursoAbierto()
        coEvery { api.desactivarMatricula(1) } returns Response.error(400, "".toResponseBody(null))
        vm.cambiarMatricula(matEst01)
        advanceUntilIdle()
        assertEquals(
            "El curso debe estar activo y el usuario debe ser un estudiante/docente activo",
            vm.estado.value.error
        )
        assertFalse(vm.estado.value.guardando)
    }

    @Test fun matriculaSinIdSeIgnora() = runTest {
        vm.cambiarMatricula(MatriculaRemota(null, 1, 3))
        advanceUntilIdle()
        coVerify(exactly = 0) { api.desactivarMatricula(any()) }
    }

    @Test fun recargarConCursoAbiertoActualizaMatriculas() = runTest {
        cursoAbierto()
        coEvery { api.matriculasDelCurso(1) } returns emptyList()
        cargado()
        assertTrue(vm.estado.value.matriculas.isEmpty())
    }

    @Test fun otrosErroresHttp() = runTest {
        listOf(401 to "Sesión expirada, vuelve a iniciar sesión",
            404 to "Curso o usuario no encontrado",
            500 to "Error del servidor (500)").forEach { (codigo, texto) ->
            coEvery { api.listarUsuarios() } throws httpError(codigo)
            cargado()
            assertEquals(texto, vm.estado.value.error)
        }
        coEvery { api.listarUsuarios() } throws IllegalStateException()
        cargado()
        assertEquals("Error inesperado", vm.estado.value.error)
    }

    @Test fun limpiarReiniciaEstado() = runTest {
        cursoAbierto()
        vm.limpiar()
        assertTrue(vm.estado.value.cursos.isEmpty())
        assertNull(vm.estado.value.cursoAbierto)
    }
}
