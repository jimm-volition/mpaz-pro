package com.example.pruebaaplicacionesmoviles.viewmodel

import com.example.pruebaaplicacionesmoviles.core.network.ContenidoApi
import com.example.pruebaaplicacionesmoviles.core.network.ContenidoApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.SesionRemota
import com.example.pruebaaplicacionesmoviles.data.model.Asignatura
import com.example.pruebaaplicacionesmoviles.data.model.EstadoUnidad
import com.example.pruebaaplicacionesmoviles.data.repository.ContenidoRemotoRepository
import com.example.pruebaaplicacionesmoviles.data.repository.RecursoRemotoRepository
import com.google.gson.JsonParser
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** Flujo de contenidos del estudiante: repositorio remoto (JSON del backend) y ViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class ContenidoViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: ContenidoApi

    private fun json(texto: String) = JsonParser.parseString(texto)

    @Before fun configurar() {
        Dispatchers.setMain(dispatcher)
        api = mockk()
        mockkObject(ContenidoApiCliente)
        every { ContenidoApiCliente.servicio } returns api

        coEvery { api.listarAsignaturas() } returns json("""{"items":[{"id":1,"nombre":"Lenguaje"}]}""")
        coEvery { api.listarUnidades(1) } returns json(
            """[{"id":10,"titulo":"Idea principal","estado":"PUBLICADO"},
                {"id":11,"titulo":"Sin OA","estado":"BORRADOR"},
                {"id":12,"titulo":"Sin material","estado":"AUTORIZADO"}]"""
        )
        coEvery { api.listarObjetivos(10) } returns json(
            """{"value":[{"id":31,"codigo":"OA31","descripcion":"Identificar idea","ejeCurricular":"Lectura"}]}"""
        )
        coEvery { api.listarObjetivos(11) } throws IOException()
        coEvery { api.listarObjetivos(12) } returns json("""[{"id":32,"codigo":"OA32","descripcion":null}]""")
        coEvery { api.listarContenidos(31) } returns json(
            """[{"id":31,"titulo":"Material","explicacionEscrita":"Exp","ejemplosGuiados":"Ej",
                 "instrucciones":"Lee","imagenes":["/api/v1/recursos/a.png",null],"archivoAudio":null}]"""
        )
        coEvery { api.listarContenidos(32) } throws IOException()
        SesionRemota.cerrar()
    }

    @After fun terminar() {
        unmockkAll()
        SesionRemota.cerrar()
        Dispatchers.resetMain()
    }

    // ---------- Repositorio ----------

    @Test fun repositorioLeeAsignaturasPaginadas() = runTest {
        assertEquals(listOf(Asignatura(1, "Lenguaje")), ContenidoRemotoRepository().obtenerAsignaturas())
    }

    @Test fun repositorioArmaUnidadesConOaYContenido() = runTest {
        val unidades = ContenidoRemotoRepository().obtenerUnidades(listOf(Asignatura(1, "Lenguaje")))
        assertEquals(3, unidades.size)

        val conTodo = unidades[0]
        assertEquals("OA31", conTodo.codigoOA)
        assertEquals("Lectura", conTodo.ejeCurricular)
        assertEquals("Exp", conTodo.explicacion)
        assertEquals("Ej", conTodo.ejemploGuiado)
        assertEquals(EstadoUnidad.PUBLICADO, conTodo.estado)

        // Si falla el OA o el contenido, la unidad igual se muestra con campos vacíos.
        assertEquals("", unidades[1].codigoOA)
        assertEquals("OA32", unidades[2].codigoOA)
        assertEquals("", unidades[2].descripcionOA)
        assertEquals("", unidades[2].explicacion)
    }

    @Test fun repositorioArmaMaterialesConImagenesYSinAudio() = runTest {
        val materiales = ContenidoRemotoRepository().obtenerMateriales(10)
        val m = materiales.single()
        assertEquals("Material", m.titulo)
        assertEquals("Lee", m.instrucciones)
        assertEquals(listOf("/api/v1/recursos/a.png"), m.imagenes)
        assertNull(m.audio)
    }

    @Test fun recursoConRutaInvalidaOSinSesion() = runTest {
        val repo = RecursoRemotoRepository()
        val rutaMala = runCatching { repo.descargarRecurso("/otra/ruta") }.exceptionOrNull()
        assertTrue(rutaMala is IllegalArgumentException)
        val sinSesion = runCatching { repo.descargarRecurso("/api/v1/recursos/a.png") }.exceptionOrNull()
        assertEquals("La sesión ha expirado", sinSesion?.message)
    }

    // ---------- ViewModel ----------

    @Test fun cargarContenidosLlenaElEstado() = runTest {
        val vm = ContenidoViewModel()
        vm.cargarContenidos()
        advanceUntilIdle()
        val s = vm.estado.value
        assertEquals(1, s.asignaturas.size)
        assertEquals(3, s.unidades.size)
        assertFalse(s.cargando)
        assertNull(s.error)
    }

    @Test fun cargarContenidosConFormatoInesperado() = runTest {
        coEvery { api.listarAsignaturas() } returns json("\"texto\"")
        val vm = ContenidoViewModel()
        vm.cargarContenidos()
        advanceUntilIdle()
        assertEquals("Formato JSON inesperado", vm.estado.value.error)
    }

    @Test fun cargarContenidosSinMensajeDeError() = runTest {
        coEvery { api.listarAsignaturas() } throws RuntimeException()
        val vm = ContenidoViewModel()
        vm.cargarContenidos()
        advanceUntilIdle()
        assertEquals("Error al cargar contenidos", vm.estado.value.error)
    }

    @Test fun cargarMaterialesYError() = runTest {
        val vm = ContenidoViewModel()
        vm.cargarMateriales(10)
        advanceUntilIdle()
        assertEquals(1, vm.estadoMateriales.value.materiales.size)

        coEvery { api.listarObjetivos(10) } throws RuntimeException()
        vm.cargarMateriales(10)
        advanceUntilIdle()
        assertEquals("Error al cargar materiales", vm.estadoMateriales.value.error)
    }

    @Test fun descargarRecursoDelegaYLimpiar() = runTest {
        val vm = ContenidoViewModel()
        val error = runCatching { vm.descargarRecurso("/malo") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)

        vm.cargarContenidos()
        advanceUntilIdle()
        vm.limpiar()
        assertTrue(vm.estado.value.unidades.isEmpty())
        assertTrue(vm.estadoMateriales.value.materiales.isEmpty())
    }
}
