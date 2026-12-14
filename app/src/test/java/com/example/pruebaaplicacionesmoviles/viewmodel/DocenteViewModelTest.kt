package com.example.pruebaaplicacionesmoviles.viewmodel

import android.app.Application
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.pruebaaplicacionesmoviles.core.network.ActividadApi
import com.example.pruebaaplicacionesmoviles.core.network.ActividadRemota
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.AsignacionRemota
import com.example.pruebaaplicacionesmoviles.core.network.CursoRemoto
import com.example.pruebaaplicacionesmoviles.core.network.DocenteApi
import com.example.pruebaaplicacionesmoviles.core.network.EnvioDocenteRemoto
import com.example.pruebaaplicacionesmoviles.core.network.EstudianteRemoto
import com.example.pruebaaplicacionesmoviles.core.network.GuardarAsignacionRequest
import com.example.pruebaaplicacionesmoviles.core.network.InformeRemoto
import com.example.pruebaaplicacionesmoviles.core.network.IntentoDocenteRemoto
import com.example.pruebaaplicacionesmoviles.core.network.ObjetivoDisponibleRemoto
import com.example.pruebaaplicacionesmoviles.core.network.PaginaAsignaciones
import com.example.pruebaaplicacionesmoviles.core.network.PaginaDocente
import com.example.pruebaaplicacionesmoviles.core.network.ProgresoEstudianteRemoto
import com.example.pruebaaplicacionesmoviles.core.network.ResultadoDocenteRemoto
import com.example.pruebaaplicacionesmoviles.core.network.SeguimientoRemoto
import com.example.pruebaaplicacionesmoviles.core.network.ValidarInformeRequest
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import java.io.File
import java.io.IOException
import java.nio.file.Files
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

@OptIn(ExperimentalCoroutinesApi::class)
class DocenteViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var docente: DocenteApi
    private lateinit var actividades: ActividadApi
    private lateinit var app: Application
    private lateinit var vm: DocenteViewModel
    private lateinit var cache: File

    private val curso = CursoRemoto(1, "2° Básico A")
    private val oa31 = ObjetivoDisponibleRemoto(31, 10, "OA31", "Idea principal", "PUBLICADO")
    private val oa32 = ObjetivoDisponibleRemoto(32, 10, "OA32", "Inferencias", "AUTORIZADO")
    private val est3 = EstudianteRemoto(3, "EST01")
    private val est4 = EstudianteRemoto(4, null)
    private fun asignacion(id: Long, activa: Boolean = true) =
        AsignacionRemota(id, 1, 3, 31, 2, "2026-10-01T00:00:00Z", "2026-12-15T23:59:59Z", 2, activa)
    private val informe = InformeRemoto(7, 1, 3, 31, 2, "BORRADOR", "Bien", "Inferencias", "2026-12-01")

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        docente = mockk()
        actividades = mockk()
        app = mockk(relaxed = true)
        cache = Files.createTempDirectory("docente").toFile()
        every { app.cacheDir } returns cache

        mockkObject(ApiCliente)
        every { ApiCliente.docente } returns docente
        every { ApiCliente.actividades } returns actividades

        coEvery { docente.cursos(any(), any()) } returns PaginaDocente(listOf(curso))
        coEvery { docente.objetivos(1) } returns listOf(oa31, oa32)
        coEvery { docente.estudiantes(1, any(), any()) } returns PaginaDocente(listOf(est3, est4))
        coEvery { docente.asignaciones(1, any(), any()) } returns
            PaginaAsignaciones(listOf(asignacion(1), asignacion(5)), 2, 0, 100)
        coEvery { docente.resultados(any()) } returns ResultadoDocenteRemoto(
            3,
            listOf(EnvioDocenteRemoto(1, 50, 31, 80, "2026-11-01")),
            listOf(IntentoDocenteRemoto(1, 9, 1, "ENTREGADO", 70, "2026-11-02", "2026-11-02"))
        )
        coEvery { docente.progreso(1, any()) } returns
            SeguimientoRemoto(1, 31, listOf(ProgresoEstudianteRemoto(3, 60, null)))
        coEvery { actividades.listar(any()) } returns listOf(
            ActividadRemota(50, 31, "PRACTICA", "Resumen 1"),
            ActividadRemota(51, 31, "PRACTICA", "Resumen 2")
        )
        coEvery { actividades.obtener(50) } returns
            ActividadRemota(50, 31, "PRACTICA", "Detalle 1", emptyList())
        coEvery { actividades.obtener(51) } throws IOException()

        vm = DocenteViewModel(app)
    }

    @After fun terminar() {
        unmockkAll()
        Dispatchers.resetMain()
        cache.deleteRecursively()
    }

    private fun TestScope.observado() {
        vm.observar()
        advanceUntilIdle()
    }

    // ---------- Carga inicial ----------

    @Test fun observarCargaCursoEstudiantesYObjetivos() = runTest {
        observado()
        val s = vm.estado.value
        assertFalse(s.cargando)
        assertEquals("2° Básico A", s.nombreCurso)
        assertEquals(listOf("EST01", "EST4"), s.estudiantes.map { it.alias })
        assertEquals(listOf(oa31, oa32), s.objetivos)
        assertEquals(3L, s.estudianteSeleccionado)
        assertEquals(31L, s.objetivoSeleccionado)
        assertEquals(listOf(5L, 1L), s.asignaciones.map { it.id })
    }

    @Test fun observarCargaResultadosYDetalleDelObjetivo() = runTest {
        observado()
        val s = vm.estado.value
        assertEquals(1, s.enviosServidor.size)
        assertEquals(1, s.intentosServidor.size)
        assertEquals(60, s.seguimiento.single().porcentajeAvance)
        // La actividad 51 falla al pedir el detalle: se conserva el resumen.
        assertEquals(listOf("Detalle 1", "Resumen 2"), s.actividadesObjetivo.map { it.titulo })
        assertFalse(s.cargandoDetalle)
    }

    @Test fun observarSinCursoUsaElCursoPorDefecto() = runTest {
        coEvery { docente.cursos(any(), any()) } throws IOException()
        observado()
        assertEquals(1L, vm.estado.value.cursoId)
        assertEquals("", vm.estado.value.nombreCurso)
        assertEquals("Curso 1", vm.estado.value.estudiantes.first().curso)
    }

    @Test fun observarInformaErroresDeObjetivosYEstudiantes() = runTest {
        coEvery { docente.objetivos(1) } throws RuntimeException()
        observado()
        assertTrue(vm.estado.value.objetivos.isEmpty())
        assertNull(vm.estado.value.objetivoSeleccionado)

        coEvery { docente.objetivos(1) } returns listOf(oa31)
        coEvery { docente.estudiantes(1, any(), any()) } throws IOException()
        observado()
        assertTrue(vm.estado.value.estudiantes.isEmpty())
        assertEquals(
            "Sin conexión con el servidor (revisa Docker y adb reverse)",
            vm.estado.value.mensaje
        )
    }

    @Test fun observarFallasDeDetalleDejanListasVacias() = runTest {
        coEvery { docente.resultados(any()) } throws RuntimeException()
        coEvery { docente.progreso(any(), any()) } throws RuntimeException()
        coEvery { actividades.listar(any()) } throws RuntimeException()
        coEvery { docente.asignaciones(any(), any(), any()) } throws RuntimeException()
        observado()
        val s = vm.estado.value
        assertTrue(s.enviosServidor.isEmpty())
        assertTrue(s.seguimiento.isEmpty())
        assertTrue(s.actividadesObjetivo.isEmpty())
        assertTrue(s.asignaciones.isEmpty())
    }

    @Test fun reobservarConservaLaSeleccionPrevia() = runTest {
        observado()
        vm.seleccionarEstudiante(4)
        vm.seleccionarObjetivo(32)
        advanceUntilIdle()
        observado()
        assertEquals(4L, vm.estado.value.estudianteSeleccionado)
        assertEquals(32L, vm.estado.value.objetivoSeleccionado)
    }

    // ---------- Selección y ayudantes ----------

    @Test fun seleccionarActualizaFormularioYRecarga() = runTest {
        observado()
        vm.seleccionarEstudiante(4)
        vm.seleccionarObjetivo(32)
        advanceUntilIdle()
        assertEquals("4", vm.estado.value.estudianteIdTexto)
        assertEquals("32", vm.estado.value.unidadIdTexto)
        coVerify { docente.resultados(4) }
        coVerify { docente.progreso(1, 32) }
    }

    @Test fun aliasYCodigoDeObjetivo() = runTest {
        observado()
        val s = vm.estado.value
        assertEquals("EST01", s.aliasEstudiante(3))
        assertEquals("Estudiante 99", s.aliasEstudiante(99))
        assertEquals("Todo el curso", s.aliasEstudiante(null))
        assertEquals("OA31", s.codigoObjetivo(31))
        assertEquals("OA 99", s.codigoObjetivo(99))
        assertEquals("-", s.codigoObjetivo(null))
    }

    @Test fun camposDelFormulario() {
        vm.actualizarEstudianteId("3")
        vm.actualizarUnidadId("31")
        vm.actualizarFechaInicio("2026-11-01")
        vm.actualizarFechaFin("2026-11-30")
        vm.actualizarMaxIntentos("3")
        vm.actualizarConfirmacion(true)
        vm.actualizarAsignacionActiva(false)
        vm.actualizarObservacion("x".repeat(2500))
        val s = vm.estado.value
        assertEquals("3", s.estudianteIdTexto)
        assertEquals("31", s.unidadIdTexto)
        assertEquals("2026-11-01", s.fechaInicio)
        assertEquals("2026-11-30", s.fechaFin)
        assertEquals("3", s.maxIntentosTexto)
        assertTrue(s.datosConfirmados)
        assertFalse(s.asignacionActiva)
        assertEquals(2000, s.observacionInforme.length)
        vm.limpiarMensaje()
        assertEquals("", vm.estado.value.mensaje)
    }

    // ---------- Asignaciones ----------

    @Test fun crearAsignacionInvalidaMuestraErrores() = runTest {
        observado()
        vm.crearAsignacion()
        advanceUntilIdle()
        assertEquals("Ingresa el ID del estudiante", vm.estado.value.errorEstudiante)
        assertEquals("Debes confirmar que los datos son correctos", vm.estado.value.errorConfirmacion)
        coVerify(exactly = 0) { docente.crear(any()) }
    }

    private fun llenarAsignacionValida() {
        vm.actualizarEstudianteId("3")
        vm.actualizarUnidadId("31")
        vm.actualizarConfirmacion(true)
    }

    @Test fun crearAsignacionEnviaFechasCompletas() = runTest {
        observado()
        val enviada = slot<GuardarAsignacionRequest>()
        coEvery { docente.crear(capture(enviada)) } returns asignacion(9)
        llenarAsignacionValida()
        vm.crearAsignacion()
        advanceUntilIdle()

        assertEquals(3L, enviada.captured.estudianteId)
        assertEquals("2026-10-01T00:00:00Z", enviada.captured.disponibleDesde)
        assertEquals("2026-12-15T23:59:59Z", enviada.captured.disponibleHasta)
        assertEquals(2, enviada.captured.limiteIntentosPrueba)
        assertEquals("Asignación creada en el servidor", vm.estado.value.mensaje)
        assertEquals("", vm.estado.value.estudianteIdTexto)
        assertFalse(vm.estado.value.datosConfirmados)
    }

    @Test fun crearAsignacionConErrorDelServidor() = runTest {
        observado()
        coEvery { docente.crear(any()) } throws RuntimeException()
        llenarAsignacionValida()
        vm.crearAsignacion()
        advanceUntilIdle()
        assertEquals("No se pudo crear la asignación", vm.estado.value.mensaje)
    }

    @Test fun alternarAsignacionPausaYActiva() = runTest {
        observado()
        val enviada = slot<GuardarAsignacionRequest>()
        coEvery { docente.actualizar(1, capture(enviada)) } returns asignacion(1, false)
        vm.alternarAsignacion(asignacion(1, activa = true))
        advanceUntilIdle()
        assertFalse(enviada.captured.activa)
        assertEquals("Asignación pausada", vm.estado.value.mensaje)

        coEvery { docente.actualizar(1, capture(enviada)) } returns asignacion(1, true)
        vm.alternarAsignacion(asignacion(1, activa = false))
        advanceUntilIdle()
        assertTrue(enviada.captured.activa)
        assertEquals("Asignación activada", vm.estado.value.mensaje)
    }

    @Test fun alternarAsignacionConError() = runTest {
        coEvery { docente.actualizar(any(), any()) } throws RuntimeException()
        vm.alternarAsignacion(asignacion(1))
        advanceUntilIdle()
        assertEquals("No se pudo actualizar la asignación", vm.estado.value.mensaje)
    }

    // ---------- Informe ----------

    @Test fun informeSinSeleccionPideElegir() = runTest {
        vm.generarInforme()
        assertEquals("Elige un estudiante y un objetivo para el informe", vm.estado.value.mensaje)
    }

    @Test fun generarYValidarInforme() = runTest {
        observado()
        coEvery { docente.crearInforme(any()) } returns informe
        vm.generarInforme()
        advanceUntilIdle()
        assertEquals(informe, vm.estado.value.informe)
        assertEquals("Informe generado", vm.estado.value.mensaje)

        val validacion = slot<ValidarInformeRequest>()
        coEvery { docente.validarInforme(7, capture(validacion)) } returns informe.copy(estado = "VALIDADO")
        vm.actualizarObservacion("  Reforzar inferencias  ")
        vm.validarInforme()
        advanceUntilIdle()
        assertEquals("Reforzar inferencias", validacion.captured.observacion)
        assertEquals("VALIDADO", vm.estado.value.informe?.estado)
        assertEquals("Informe validado", vm.estado.value.mensaje)
    }

    @Test fun erroresDeInforme() = runTest {
        observado()
        coEvery { docente.crearInforme(any()) } throws RuntimeException()
        vm.generarInforme()
        advanceUntilIdle()
        assertEquals("No se pudo generar el informe", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.generandoInforme)

        coEvery { docente.crearInforme(any()) } returns informe
        vm.generarInforme()
        advanceUntilIdle()
        coEvery { docente.validarInforme(any(), any()) } throws RuntimeException()
        vm.validarInforme()
        advanceUntilIdle()
        assertEquals("No se pudo validar el informe", vm.estado.value.mensaje)
    }

    @Test fun validarYDescargarSinInformeNoHacenNada() = runTest {
        vm.validarInforme()
        vm.descargarPdf()
        advanceUntilIdle()
        coVerify(exactly = 0) { docente.validarInforme(any(), any()) }
        coVerify(exactly = 0) { docente.descargarInforme(any()) }
    }

    private fun TestScope.conInforme() {
        observado()
        coEvery { docente.crearInforme(any()) } returns informe
        vm.generarInforme()
        advanceUntilIdle()
        mockkStatic(FileProvider::class)
        every { FileProvider.getUriForFile(any(), any(), any<File>()) } returns mockk<Uri>()
        coEvery { docente.descargarInforme(7) } returns "%PDF-1.4".toResponseBody(null)
    }

    @Test fun descargarPdfGuardaYAbre() = runTest {
        conInforme()
        vm.descargarPdf()
        advanceUntilIdle()
        assertEquals("PDF listo", vm.estado.value.mensaje)
        assertEquals("%PDF-1.4", File(cache, "informes/informe-7.pdf").readText())
    }

    @Test fun descargarPdfSinAppParaAbrir() = runTest {
        conInforme()
        every { app.startActivity(any()) } throws ActivityNotFoundException()
        vm.descargarPdf()
        advanceUntilIdle()
        assertEquals("PDF guardado, pero no hay una app para abrirlo", vm.estado.value.mensaje)
    }

    @Test fun descargarPdfConError() = runTest {
        conInforme()
        coEvery { docente.descargarInforme(7) } throws RuntimeException()
        vm.descargarPdf()
        advanceUntilIdle()
        assertEquals("No se pudo abrir el PDF", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.generandoInforme)
    }
}
