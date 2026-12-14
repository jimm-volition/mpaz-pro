package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.MpazApp
import com.example.pruebaaplicacionesmoviles.core.network.ActividadApi
import com.example.pruebaaplicacionesmoviles.core.network.ActividadRemota
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.ContenidoApi
import com.example.pruebaaplicacionesmoviles.core.network.ContenidoApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.EntregaIntentoRequest
import com.example.pruebaaplicacionesmoviles.core.network.EnvioActividadRequest
import com.example.pruebaaplicacionesmoviles.core.network.FeedbackRemoto
import com.example.pruebaaplicacionesmoviles.core.network.IntentoRemoto
import com.example.pruebaaplicacionesmoviles.core.network.OpcionRemota
import com.example.pruebaaplicacionesmoviles.core.network.PreguntaRemota
import com.example.pruebaaplicacionesmoviles.core.network.PruebaApi
import com.example.pruebaaplicacionesmoviles.core.network.PruebaRemota
import com.example.pruebaaplicacionesmoviles.core.network.ResultadoEnvioRemoto
import com.example.pruebaaplicacionesmoviles.core.network.ResultadoIntentoRemoto
import com.example.pruebaaplicacionesmoviles.data.model.Actividad
import com.example.pruebaaplicacionesmoviles.data.model.TipoActividad
import com.google.gson.JsonParser
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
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
class ActividadViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var contenidos: ContenidoApi
    private lateinit var actividades: ActividadApi
    private lateinit var pruebas: PruebaApi
    private lateinit var vm: ActividadViewModel

    private val pregunta1 = PreguntaRemota(
        101, "¿Idea principal?", "SELECCION",
        listOf(OpcionRemota(1001, "A"), OpcionRemota(1002, "B"))
    )
    private val pregunta2 = PreguntaRemota(
        102, "¿Personaje?", "SELECCION",
        listOf(OpcionRemota(2001, "X"), OpcionRemota(2002, "Y"), OpcionRemota(2003, "Z"))
    )
    private fun prueba(puede: Boolean = true, restantes: Int = 2) =
        PruebaRemota(70, 31, "PUBLICADO", null, null, 2, 2 - restantes, restantes, puede)

    private val practica = Actividad(50, 10, "Práctica 1", TipoActividad.PRACTICA, 0)
    private val pruebaFinal = Actividad(70, 10, "Prueba final", TipoActividad.PRUEBA_FINAL, 1)

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        contenidos = mockk()
        actividades = mockk()
        pruebas = mockk()
        mockkObject(ApiCliente, ContenidoApiCliente)
        every { ContenidoApiCliente.servicio } returns contenidos
        every { ApiCliente.actividades } returns actividades
        every { ApiCliente.pruebas } returns pruebas

        coEvery { contenidos.listarObjetivos(10) } returns
            JsonParser.parseString("""{"items":[{"id":31},{"id":31}]}""")
        coEvery { actividades.listar(31) } returns
            listOf(ActividadRemota(50, 31, "PRACTICA", "Práctica 1"))
        coEvery { pruebas.obtener(31) } returns prueba()
        coEvery { actividades.obtener(50) } returns
            ActividadRemota(50, 31, "PRACTICA", "Práctica 1", listOf(pregunta1, pregunta2))
        coEvery { pruebas.iniciar(70, any()) } returns IntentoRemoto(900, 70, 1, "EN_CURSO", "2026-12-01")
        coEvery { pruebas.preguntas(900) } returns listOf(pregunta1)

        vm = ActividadViewModel(mockk<MpazApp>(relaxed = true))
    }

    @After fun terminar() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.cargada() {
        vm.cargarUnidad(estudianteId = 3, unidadId = 10)
        advanceUntilIdle()
    }

    // ---------- Funciones puras ----------

    @Test fun idsDeObjetivosAceptaListaPaginaYOtros() {
        assertEquals(listOf(1L, 2L), idsDeObjetivos(JsonParser.parseString("""[{"id":1},{"id":2},{"id":null},5]""")))
        assertEquals(listOf(3L), idsDeObjetivos(JsonParser.parseString("""{"items":[{"id":3}]}""")))
        assertTrue(idsDeObjetivos(JsonParser.parseString("""{"otro":1}""")).isEmpty())
    }

    // ---------- Carga de la unidad ----------

    @Test fun cargarUnidadListaPracticasYPrueba() = runTest {
        cargada()
        val s = vm.estado.value
        assertEquals(listOf(practica, pruebaFinal), s.actividades)
        assertEquals("", s.mensaje)
        assertFalse(s.cargando)
    }

    @Test fun variosObjetivosRotulanLaPrueba() = runTest {
        coEvery { contenidos.listarObjetivos(10) } returns JsonParser.parseString("""[{"id":31},{"id":32}]""")
        coEvery { actividades.listar(32) } returns emptyList()
        coEvery { pruebas.obtener(32) } throws IOException()
        cargada()
        assertEquals("Prueba final (OA 31)", vm.estado.value.actividades.last().titulo)
    }

    @Test fun unidadSinActividades() = runTest {
        coEvery { contenidos.listarObjetivos(10) } returns JsonParser.parseString("[]")
        cargada()
        assertTrue(vm.estado.value.actividades.isEmpty())
        assertEquals("Aún no hay actividades publicadas para esta unidad", vm.estado.value.mensaje)
    }

    @Test fun errorAlCargarUnidad() = runTest {
        coEvery { contenidos.listarObjetivos(10) } throws RuntimeException()
        cargada()
        assertEquals("No se pudieron cargar las actividades", vm.estado.value.mensaje)
    }

    // ---------- Práctica ----------

    @Test fun abrirPracticaCargaPreguntasYOpciones() = runTest {
        cargada()
        vm.abrirActividad(practica)
        advanceUntilIdle()
        val s = vm.estado.value
        assertEquals(listOf("¿Idea principal?", "¿Personaje?"), s.preguntas.map { it.enunciado })
        assertEquals("Z", s.preguntas[1].opcionC)
        assertEquals("", s.preguntas[0].opcionC)
        assertEquals(listOf(2001L, 2002L, 2003L), s.opcionesPorPregunta[102])
    }

    @Test fun abrirPracticaConError() = runTest {
        coEvery { actividades.obtener(50) } throws IOException()
        vm.abrirActividad(practica)
        advanceUntilIdle()
        assertEquals("No se pudieron cargar las preguntas", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.cargando)
    }

    @Test fun finalizarSinResponderTodoAvisa() = runTest {
        vm.abrirActividad(practica)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 0)
        vm.finalizarActividad()
        assertEquals("Debes responder todas las preguntas", vm.estado.value.mensaje)
        coVerify(exactly = 0) { actividades.enviar(any(), any()) }
    }

    @Test fun finalizarSinActividadNoHaceNada() {
        vm.finalizarActividad()
        assertEquals("", vm.estado.value.mensaje)
    }

    @Test fun alternativaFueraDeRango() = runTest {
        vm.abrirActividad(practica)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 0)
        vm.seleccionarRespuesta(102, 9)
        vm.finalizarActividad()
        assertEquals("La alternativa elegida no es valida", vm.estado.value.mensaje)
    }

    @Test fun enviarPracticaGuardaResultadoYBloqueaCambios() = runTest {
        val envio = slot<EnvioActividadRequest>()
        coEvery { actividades.enviar(50, capture(envio)) } returns ResultadoEnvioRemoto(
            50, 50, 40, listOf(FeedbackRemoto(101, true, null), FeedbackRemoto(102, false, "Era Y")), "2026-12-01"
        )
        vm.abrirActividad(practica)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 1)
        vm.seleccionarRespuesta(102, 0)
        vm.finalizarActividad()
        advanceUntilIdle()

        assertEquals(listOf(1002L, 2001L), envio.captured.respuestas.map { it.respuesta.alternativaId })
        val s = vm.estado.value
        assertEquals(50, s.resultadoPorcentaje)
        assertEquals(2, s.feedback.size)
        assertEquals("Resultado guardado correctamente", s.mensaje)

        // Tras el resultado no se pueden cambiar respuestas ni reenviar.
        vm.seleccionarRespuesta(101, 0)
        assertEquals(1, vm.estado.value.respuestas[101])
        vm.finalizarActividad()
        coVerify(exactly = 1) { actividades.enviar(any(), any()) }
    }

    @Test fun errorAlEnviarPractica() = runTest {
        coEvery { actividades.enviar(any(), any()) } throws IOException()
        vm.abrirActividad(practica)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 0)
        vm.seleccionarRespuesta(102, 0)
        vm.finalizarActividad()
        advanceUntilIdle()
        assertEquals("No se pudo guardar el resultado", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.guardando)
        assertNull(vm.estado.value.resultadoPorcentaje)
    }

    @Test fun volverAListaLimpiaLaActividad() = runTest {
        vm.abrirActividad(practica)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 0)
        vm.volverALista()
        val s = vm.estado.value
        assertNull(s.actividad)
        assertTrue(s.preguntas.isEmpty())
        assertTrue(s.respuestas.isEmpty())
    }

    // ---------- Prueba final ----------

    @Test fun abrirPruebaIniciaIntento() = runTest {
        cargada()
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        val s = vm.estado.value
        assertEquals(900L, s.intentoId)
        assertEquals(1, s.intentosUsados)
        assertEquals(2, s.maxIntentos)
        assertEquals(1, s.preguntas.size)
    }

    @Test fun pruebaSinIntentosOFueraDePlazo() = runTest {
        cargada()
        coEvery { pruebas.obtener(31) } returns prueba(puede = false, restantes = 0)
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        assertEquals("Ya utilizaste todos los intentos de esta prueba", vm.estado.value.mensaje)

        coEvery { pruebas.obtener(31) } returns prueba(puede = false, restantes = 1)
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        assertEquals("La prueba esta fuera de plazo", vm.estado.value.mensaje)
        coVerify(exactly = 0) { pruebas.iniciar(any(), any()) }
    }

    @Test fun pruebaNoListadaNoSeAbre() = runTest {
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        assertEquals("No se pudieron cargar las preguntas", vm.estado.value.mensaje)
    }

    @Test fun entregarPrueba() = runTest {
        val entrega = slot<EntregaIntentoRequest>()
        coEvery { pruebas.entregar(900, capture(entrega)) } returns
            ResultadoIntentoRemoto(900, 70, 100, listOf(FeedbackRemoto(101, true, null)), "2026-12-01")
        cargada()
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        vm.seleccionarRespuesta(101, 0)
        vm.finalizarActividad()
        advanceUntilIdle()
        assertEquals(1001L, entrega.captured.respuestas.single().respuesta.alternativaId)
        assertEquals(100, vm.estado.value.resultadoPorcentaje)
    }

    @Test fun pruebaSinPreguntasAvisa() = runTest {
        coEvery { pruebas.preguntas(900) } returns emptyList()
        cargada()
        vm.abrirActividad(pruebaFinal)
        advanceUntilIdle()
        vm.finalizarActividad()
        assertEquals("Esta actividad no tiene preguntas", vm.estado.value.mensaje)
    }
}
