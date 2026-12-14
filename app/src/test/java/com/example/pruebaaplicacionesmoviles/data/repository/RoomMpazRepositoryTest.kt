package com.example.pruebaaplicacionesmoviles.data.repository

import com.example.pruebaaplicacionesmoviles.data.local.ActividadEntity
import com.example.pruebaaplicacionesmoviles.data.local.AsignacionEntity
import com.example.pruebaaplicacionesmoviles.data.local.AsignaturaEntity
import com.example.pruebaaplicacionesmoviles.data.local.DatosSemilla
import com.example.pruebaaplicacionesmoviles.data.local.IntentoEntity
import com.example.pruebaaplicacionesmoviles.data.local.MpazDao
import com.example.pruebaaplicacionesmoviles.data.local.PreguntaEntity
import com.example.pruebaaplicacionesmoviles.data.local.ProgresoEntity
import com.example.pruebaaplicacionesmoviles.data.local.RespuestaEstudianteEntity
import com.example.pruebaaplicacionesmoviles.data.local.UnidadEntity
import com.example.pruebaaplicacionesmoviles.data.local.UsuarioEntity
import com.example.pruebaaplicacionesmoviles.data.model.Asignacion
import com.example.pruebaaplicacionesmoviles.data.model.EstadoUnidad
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import com.example.pruebaaplicacionesmoviles.data.model.TipoActividad
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Persistencia local (Room): el DAO se simula y se prueba la lógica del repositorio. */
class RoomMpazRepositoryTest {

    private lateinit var dao: MpazDao
    private lateinit var repo: RoomMpazRepository

    private val unidad = UnidadEntity(10, 1, "Idea principal", "OA31", "Desc", "Lectura", "Exp", "Ej", estado = "BORRADOR")
    private val asignacion = AsignacionEntity(5, 2, 3, 10, "2026-10-01", "2026-12-15", 2)
    private fun pregunta(id: Int, correcta: Int) =
        PreguntaEntity(id, 50, "P$id", "a", "b", "c", "d", correcta, "", id)

    @Before fun configurar() {
        dao = mockk(relaxed = true)
        repo = RoomMpazRepository(dao)
    }

    @Test fun prepararInsertaSemillaSoloSiNoHayDatos() = runTest {
        coEvery { dao.contarUsuarios() } returns 0
        repo.preparar()
        coVerify { dao.insertarUsuarios(DatosSemilla.usuarios) }
        coVerify { dao.insertarAsignaciones(DatosSemilla.asignaciones) }

        coEvery { dao.contarUsuarios() } returns 4
        repo.preparar()
        coVerify(exactly = 1) { dao.insertarUsuarios(any()) }
    }

    @Test fun buscarUsuarioRecortaYConvierte() = runTest {
        coEvery { dao.buscarUsuario("EST01") } returns UsuarioEntity(3, "EST01", "ESTUDIANTE", "2° A", 2)
        coEvery { dao.buscarUsuario("NADIE") } returns null
        val usuario = repo.buscarUsuario("  EST01 ")
        assertEquals(Rol.ESTUDIANTE, usuario?.rol)
        assertEquals("2° A", usuario?.curso)
        assertNull(repo.buscarUsuario("NADIE"))
    }

    @Test fun observadoresConviertenEntidades() = runTest {
        every { dao.observarAsignaturas() } returns flowOf(listOf(AsignaturaEntity(1, "Lenguaje")))
        every { dao.observarUnidades() } returns flowOf(listOf(unidad))
        every { dao.observarUnidadesAsignadas(3) } returns flowOf(listOf(unidad.copy(estado = "PUBLICADO")))
        every { dao.observarProgreso(3) } returns flowOf(listOf(ProgresoEntity(1, 3, 10, true, false, 40)))
        every { dao.observarIntentosDocente(2) } returns flowOf(listOf(IntentoEntity(1, 5, 50, "hoy", 1, 2, 50)))

        assertEquals("Lenguaje", repo.observarAsignaturas().first().single().nombre)
        assertEquals(EstadoUnidad.BORRADOR, repo.observarUnidades().first().single().estado)
        assertEquals(EstadoUnidad.PUBLICADO, repo.observarUnidadesAsignadas(3).first().single().estado)
        assertEquals(40, repo.observarProgreso(3).first().single().porcentaje)
        assertEquals(50, repo.observarIntentosDocente(2).first().single().porcentaje)
    }

    @Test fun consultasDirectas() = runTest {
        coEvery { dao.obtenerActividades(10) } returns listOf(ActividadEntity(50, 10, "Práctica", "PRACTICA", 1))
        coEvery { dao.obtenerPreguntas(50) } returns listOf(pregunta(1, 2))
        coEvery { dao.obtenerAsignacion(3, 10) } returns asignacion
        coEvery { dao.obtenerAsignacion(9, 9) } returns null
        coEvery { dao.contarIntentos(5, 50) } returns 2

        assertEquals(TipoActividad.PRACTICA, repo.obtenerActividades(10).single().tipo)
        assertEquals(2, repo.obtenerPreguntas(50).single().indiceCorrecto)
        assertEquals(2, repo.obtenerAsignacion(3, 10)?.maxIntentos)
        assertNull(repo.obtenerAsignacion(9, 9))
        assertEquals(2, repo.contarIntentosFinales(5, 50))
    }

    @Test fun marcarContenidoVistoCreaOActualiza() = runTest {
        coEvery { dao.obtenerProgreso(3, 10) } returns null
        coEvery { dao.maxIdProgreso() } returns 7
        val nuevo = slot<ProgresoEntity>()
        coEvery { dao.insertarProgreso(capture(nuevo)) } returns Unit
        repo.marcarContenidoVisto(3, 10)
        assertEquals(8, nuevo.captured.id)
        assertTrue(nuevo.captured.contenidoVisto)

        val existente = ProgresoEntity(8, 3, 10, contenidoVisto = false)
        coEvery { dao.obtenerProgreso(3, 10) } returns existente
        repo.marcarContenidoVisto(3, 10)
        coVerify { dao.actualizarProgreso(existente.copy(contenidoVisto = true)) }

        // Si ya estaba visto no se vuelve a escribir.
        coEvery { dao.obtenerProgreso(3, 10) } returns existente.copy(contenidoVisto = true)
        repo.marcarContenidoVisto(3, 10)
        coVerify(exactly = 1) { dao.actualizarProgreso(any()) }
    }

    @Test fun crearAsignacionAsignaIdSiFalta() = runTest {
        coEvery { dao.maxIdAsignacion() } returns 5
        val guardada = slot<AsignacionEntity>()
        coEvery { dao.insertarAsignacion(capture(guardada)) } returns Unit

        repo.crearAsignacion(Asignacion(0, 2, 3, 10, "2026-10-01", "2026-12-15", 2, true))
        assertEquals(6, guardada.captured.id)

        repo.crearAsignacion(Asignacion(20, 2, 3, 10, "2026-10-01", "2026-12-15", 2, true))
        assertEquals(20, guardada.captured.id)
    }

    @Test fun cambiarEstadoEImagenDeUnidad() = runTest {
        coEvery { dao.obtenerUnidad(10) } returns unidad
        coEvery { dao.obtenerUnidad(99) } returns null

        repo.cambiarEstadoUnidad(10, EstadoUnidad.PUBLICADO)
        coVerify { dao.actualizarUnidad(unidad.copy(estado = "PUBLICADO")) }

        repo.actualizarImagen(10, "content://foto")
        coVerify { dao.actualizarUnidad(unidad.copy(imagenReferencia = "content://foto")) }

        repo.cambiarEstadoUnidad(99, EstadoUnidad.PUBLICADO)
        repo.actualizarImagen(99, "x")
        coVerify(exactly = 2) { dao.actualizarUnidad(any()) }
    }

    @Test fun guardarResultadoCorrigeYCreaProgreso() = runTest {
        coEvery { dao.obtenerPreguntas(50) } returns listOf(pregunta(1, 0), pregunta(2, 1), pregunta(3, 2))
        coEvery { dao.maxIdIntento() } returns 4
        coEvery { dao.maxIdRespuesta() } returns 10
        coEvery { dao.obtenerAsignacionPorId(5) } returns asignacion
        coEvery { dao.obtenerProgreso(3, 10) } returns null
        val intento = slot<IntentoEntity>()
        val respuestas = slot<List<RespuestaEstudianteEntity>>()
        val progreso = slot<ProgresoEntity>()
        coEvery { dao.insertarIntento(capture(intento)) } returns 5L
        coEvery { dao.insertarRespuestas(capture(respuestas)) } returns Unit
        coEvery { dao.insertarProgreso(capture(progreso)) } returns Unit

        // Pregunta 3 sin responder: cuenta como incorrecta (-1).
        val id = repo.guardarResultado(5, 50, mapOf(1 to 0, 2 to 3))

        assertEquals(5, id)
        assertEquals(1, intento.captured.correctas)
        assertEquals(3, intento.captured.totalPreguntas)
        assertEquals(33, intento.captured.porcentaje)
        assertEquals(listOf(11, 12, 13), respuestas.captured.map { it.id })
        assertEquals(-1, respuestas.captured.last().indiceSeleccionado)
        assertTrue(progreso.captured.actividadCompletada)
        assertEquals(33, progreso.captured.porcentaje)
    }

    @Test fun guardarResultadoConservaElMejorPorcentaje() = runTest {
        coEvery { dao.obtenerPreguntas(50) } returns listOf(pregunta(1, 0))
        coEvery { dao.obtenerAsignacionPorId(5) } returns asignacion
        val previo = ProgresoEntity(1, 3, 10, contenidoVisto = true, porcentaje = 80)
        coEvery { dao.obtenerProgreso(3, 10) } returns previo

        repo.guardarResultado(5, 50, mapOf(1 to 3))
        coVerify { dao.actualizarProgreso(previo.copy(actividadCompletada = true, porcentaje = 80)) }
    }

    @Test fun guardarResultadoSinPreguntasNiAsignacion() = runTest {
        coEvery { dao.obtenerPreguntas(50) } returns emptyList()
        coEvery { dao.obtenerAsignacionPorId(5) } returns null
        val intento = slot<IntentoEntity>()
        coEvery { dao.insertarIntento(capture(intento)) } returns 1L

        repo.guardarResultado(5, 50, emptyMap())
        assertEquals(0, intento.captured.porcentaje)
        coVerify(exactly = 0) { dao.insertarProgreso(any()) }
        assertFalse(intento.captured.totalPreguntas > 0)
    }
}
