package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.PaginaUtp
import com.example.pruebaaplicacionesmoviles.core.network.TransicionEstadoRequest
import com.example.pruebaaplicacionesmoviles.core.network.UtpActividadApi
import com.example.pruebaaplicacionesmoviles.core.network.UtpActividadRemota
import com.example.pruebaaplicacionesmoviles.core.network.UtpAlternativaRemota
import com.example.pruebaaplicacionesmoviles.core.network.UtpPreguntaRemota
import com.example.pruebaaplicacionesmoviles.core.network.UtpPruebaFinalRemota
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UtpActividadesViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: UtpActividadApi
    private lateinit var vm: UtpActividadesViewModel

    private val act1 = UtpActividadRemota(1, 31, titulo = "Segunda", orden = 2, estado = "BORRADOR")
    private val act2 = UtpActividadRemota(2, 31, titulo = "Primera", orden = 1, estado = "PUBLICADO")
    private val prueba = UtpPruebaFinalRemota(7, 31, "Prueba OA31", "BORRADOR")
    private fun pregunta(id: Long, orden: Int) = UtpPreguntaRemota(
        id = id, actividadId = 1, enunciado = "P$id", orden = orden,
        opciones = listOf(UtpAlternativaRemota(texto = "a", esCorrecta = true, orden = 1))
    )
    private val deActividad = ContenedorPreguntas.DeActividad(1, "Segunda", "BORRADOR")
    private val dePrueba = ContenedorPreguntas.DePrueba(7, "Prueba OA31", "PUBLICADO")

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        coEvery { api.listarActividades(31, any()) } returns PaginaUtp(listOf(act1, act2))
        coEvery { api.listarPruebas(31, any()) } returns PaginaUtp(listOf(prueba))
        coEvery { api.preguntasDeActividad(1) } returns listOf(pregunta(11, 2), pregunta(10, 1))
        coEvery { api.preguntasDePrueba(7) } returns listOf(pregunta(20, 1))
        vm = UtpActividadesViewModel(api)
    }

    @After fun terminar() { Dispatchers.resetMain() }

    private fun TestScope.abierto() {
        vm.abrir(31, "OA31")
        advanceUntilIdle()
    }

    // ---------- Carga ----------

    @Test fun abrirCargaActividadesOrdenadasYPruebas() = runTest {
        abierto()
        val s = vm.estado.value
        assertEquals("OA31", s.codigoObjetivo)
        assertEquals(listOf("Primera", "Segunda"), s.actividades.map { it.titulo })
        assertEquals(listOf(prueba), s.pruebas)
        assertFalse(s.ocupado)
    }

    @Test fun recargarSinObjetivoNoHaceNada() = runTest {
        vm.recargar()
        advanceUntilIdle()
        coVerify(exactly = 0) { api.listarActividades(any(), any()) }
    }

    @Test fun errorAlCargar() = runTest {
        coEvery { api.listarActividades(any(), any()) } throws IOException()
        abierto()
        assertEquals("Sin conexión con el servidor (revisa Docker y adb reverse)", vm.estado.value.error)
        vm.limpiarAvisos()
        assertNull(vm.estado.value.error)
    }

    // ---------- Actividades ----------

    @Test fun guardarActividadValidaAntesDeEnviar() = runTest {
        abierto()
        vm.guardarActividad(null, "", "1")
        assertEquals("Escribe el título de la actividad", vm.estado.value.error)
        vm.guardarActividad(null, "X", "uno")
        assertEquals("El orden debe ser un número entero", vm.estado.value.error)
        coVerify(exactly = 0) { api.crearActividad(any()) }
    }

    @Test fun guardarActividadSinObjetivoNoHaceNada() = runTest {
        vm.guardarActividad(null, "X", "1")
        advanceUntilIdle()
        coVerify(exactly = 0) { api.crearActividad(any()) }
    }

    @Test fun crearYEditarActividad() = runTest {
        abierto()
        val creada = slot<UtpActividadRemota>()
        coEvery { api.crearActividad(capture(creada)) } returns act1
        vm.guardarActividad(null, "  Nueva  ", " 3 ")
        advanceUntilIdle()
        assertEquals("Nueva", creada.captured.titulo)
        assertEquals(3, creada.captured.orden)
        assertEquals(31L, creada.captured.objetivoAprendizajeId)
        assertEquals("Actividad creada en BORRADOR", vm.estado.value.mensaje)
        assertEquals(1, vm.estado.value.guardadosOk)

        coEvery { api.editarActividad(1, any()) } returns act1
        vm.guardarActividad(1, "Editada", "2")
        advanceUntilIdle()
        assertEquals("Actividad actualizada", vm.estado.value.mensaje)
        assertEquals(2, vm.estado.value.guardadosOk)
    }

    @Test fun transicionarActividadNoCierraFormulario() = runTest {
        abierto()
        val transicion = slot<TransicionEstadoRequest>()
        coEvery { api.transicionarActividad(1, capture(transicion)) } returns act1
        vm.transicionarActividad(1, "EN_REVISION")
        advanceUntilIdle()
        assertEquals("EN_REVISION", transicion.captured.estadoNuevo)
        assertEquals("Actividad en EN REVISION", vm.estado.value.mensaje)
        assertEquals(0, vm.estado.value.guardadosOk)
    }

    @Test fun errorAlGuardarActividad() = runTest {
        abierto()
        coEvery { api.crearActividad(any()) } throws RuntimeException()
        vm.guardarActividad(null, "X", "1")
        advanceUntilIdle()
        assertEquals("No se pudo guardar la actividad", vm.estado.value.error)
        assertFalse(vm.estado.value.guardando)
    }

    // ---------- Pruebas finales ----------

    @Test fun guardarPruebaValidaFechas() = runTest {
        abierto()
        vm.guardarPrueba(null, "Prueba", "2026-12-10", "2026-12-01", "")
        assertEquals("La fecha fin no puede ser anterior al inicio", vm.estado.value.error)
        coVerify(exactly = 0) { api.crearPrueba(any()) }
    }

    @Test fun crearPruebaConFechasYLimite() = runTest {
        abierto()
        val creada = slot<UtpPruebaFinalRemota>()
        coEvery { api.crearPrueba(capture(creada)) } returns prueba
        vm.guardarPrueba(null, " Prueba ", "2026-12-01", "2026-12-10", "3")
        advanceUntilIdle()
        assertEquals("Prueba", creada.captured.titulo)
        assertEquals("2026-12-01T00:00:00Z", creada.captured.disponibleDesde)
        assertEquals("2026-12-10T23:59:59Z", creada.captured.disponibleHasta)
        assertEquals(3, creada.captured.limiteIntentos)
        assertEquals("Prueba final creada en BORRADOR", vm.estado.value.mensaje)
    }

    @Test fun editarPruebaSinFechasNiLimite() = runTest {
        abierto()
        val editada = slot<UtpPruebaFinalRemota>()
        coEvery { api.editarPrueba(7, capture(editada)) } returns prueba
        vm.guardarPrueba(7, "Prueba", "", "", "")
        advanceUntilIdle()
        assertNull(editada.captured.disponibleDesde)
        assertNull(editada.captured.limiteIntentos)
        assertEquals("Prueba final actualizada", vm.estado.value.mensaje)
    }

    @Test fun transicionarPruebaYError() = runTest {
        abierto()
        coEvery { api.transicionarPrueba(7, any()) } returns prueba
        vm.transicionarPrueba(7, "AUTORIZADO")
        advanceUntilIdle()
        assertEquals("Prueba final en AUTORIZADO", vm.estado.value.mensaje)

        coEvery { api.transicionarPrueba(7, any()) } throws RuntimeException()
        vm.transicionarPrueba(7, "PUBLICADO")
        advanceUntilIdle()
        assertEquals("No se pudo cambiar el estado de la prueba", vm.estado.value.error)
    }

    @Test fun guardarPruebaSinObjetivoNoHaceNada() = runTest {
        vm.guardarPrueba(null, "Prueba", "", "", "")
        advanceUntilIdle()
        coVerify(exactly = 0) { api.crearPrueba(any()) }
    }

    // ---------- Preguntas ----------

    @Test fun abrirPreguntasDeActividadYDePrueba() = runTest {
        abierto()
        vm.abrirPreguntas(deActividad)
        advanceUntilIdle()
        assertEquals(listOf(10L, 11L), vm.estado.value.preguntas.map { it.id })
        assertTrue(vm.estado.value.contenedor!!.editable)

        vm.abrirPreguntas(dePrueba)
        advanceUntilIdle()
        assertEquals(listOf(20L), vm.estado.value.preguntas.map { it.id })
        assertFalse(vm.estado.value.contenedor!!.editable)

        vm.cerrarPreguntas()
        assertNull(vm.estado.value.contenedor)
        assertTrue(vm.estado.value.preguntas.isEmpty())
    }

    @Test fun errorAlCargarPreguntas() = runTest {
        coEvery { api.preguntasDeActividad(1) } throws RuntimeException()
        vm.abrirPreguntas(deActividad)
        advanceUntilIdle()
        assertEquals("No se pudieron cargar las preguntas", vm.estado.value.error)
    }

    @Test fun guardarPreguntaSinContenedorNoHaceNada() = runTest {
        vm.guardarPregunta(null, "¿?", "", listOf("a", "b"), 0)
        advanceUntilIdle()
        coVerify(exactly = 0) { api.crearPregunta(any()) }
    }

    @Test fun guardarPreguntaInvalida() = runTest {
        vm.abrirPreguntas(deActividad)
        advanceUntilIdle()
        vm.guardarPregunta(null, "¿Cuál?", "", listOf("a", ""), 0)
        assertEquals("Escribe al menos dos alternativas", vm.estado.value.error)
    }

    @Test fun crearPreguntaEnActividadUsaSiguienteOrden() = runTest {
        vm.abrirPreguntas(deActividad)
        advanceUntilIdle()
        val creada = slot<UtpPreguntaRemota>()
        coEvery { api.crearPregunta(capture(creada)) } returns pregunta(12, 3)
        vm.guardarPregunta(null, " ¿Cuál? ", "  ", listOf("a", "", "c"), 2)
        advanceUntilIdle()

        val c = creada.captured
        assertEquals(1L, c.actividadId)
        assertNull(c.pruebaFinalId)
        assertEquals("¿Cuál?", c.enunciado)
        assertNull(c.explicacion)
        assertEquals(3, c.orden)
        assertEquals(listOf("a", "c"), c.opciones.map { it.texto })
        assertTrue(c.opciones[1].esCorrecta)
        assertEquals("Pregunta agregada", vm.estado.value.mensaje)
    }

    @Test fun editarPreguntaDePruebaConservaOrden() = runTest {
        vm.abrirPreguntas(dePrueba)
        advanceUntilIdle()
        val editada = slot<UtpPreguntaRemota>()
        coEvery { api.editarPregunta(20, capture(editada)) } returns pregunta(20, 1)
        vm.guardarPregunta(20, "¿Editada?", "Porque sí", listOf("a", "b"), 0)
        advanceUntilIdle()
        assertEquals(7L, editada.captured.pruebaFinalId)
        assertEquals(1, editada.captured.orden)
        assertEquals("Porque sí", editada.captured.explicacion)
        assertEquals("Pregunta actualizada", vm.estado.value.mensaje)
    }

    @Test fun noSeGuardaDosVecesAlMismoTiempo() = runTest {
        abierto()
        coEvery { api.crearActividad(any()) } returns act1
        vm.guardarActividad(null, "A", "1")
        vm.guardarActividad(null, "B", "2")
        advanceUntilIdle()
        coVerify(exactly = 1) { api.crearActividad(any()) }
    }

    @Test fun limpiarReiniciaEstado() = runTest {
        abierto()
        vm.limpiar()
        assertNull(vm.estado.value.objetivoId)
        assertTrue(vm.estado.value.actividades.isEmpty())
    }

    @Test fun nombresDeAcciones() {
        assertEquals("Enviar a revisión", nombreAccionEvaluacion("EN_REVISION"))
        assertEquals("Autorizar", nombreAccionEvaluacion("AUTORIZADO"))
        assertEquals("Publicar", nombreAccionEvaluacion("PUBLICADO"))
        assertEquals("Deshabilitar", nombreAccionEvaluacion("DESHABILITADO"))
        assertEquals("OTRO", nombreAccionEvaluacion("OTRO"))
    }
}
