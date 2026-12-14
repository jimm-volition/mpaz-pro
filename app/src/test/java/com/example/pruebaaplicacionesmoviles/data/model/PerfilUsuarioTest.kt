package com.example.pruebaaplicacionesmoviles.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilUsuarioTest {

    @Test fun laFabricaEntregaLaSubclaseDeCadaRol() {
        assertTrue(PerfilUsuario.para(Rol.ESTUDIANTE) is PerfilEstudiante)
        assertTrue(PerfilUsuario.para(Rol.DOCENTE) is PerfilDocente)
        assertTrue(PerfilUsuario.para(Rol.UTP) is PerfilUtp)
        assertTrue(PerfilUsuario.para(Rol.ADMIN) is PerfilAdmin)
        Rol.entries.forEach { assertEquals(it, PerfilUsuario.para(it).rol) }
    }

    @Test fun docenteUtpYAdminHeredanDeFuncionario() {
        assertTrue(PerfilUsuario.para(Rol.DOCENTE) is PerfilFuncionario)
        assertTrue(PerfilUsuario.para(Rol.UTP) is PerfilFuncionario)
        assertTrue(PerfilUsuario.para(Rol.ADMIN) is PerfilFuncionario)
        assertFalse(PerfilUsuario.para(Rol.ESTUDIANTE) is PerfilFuncionario)
    }

    @Test fun desdeTextoDelBackend() {
        assertEquals("Docente", PerfilUsuario.desdeTexto("DOCENTE")?.nombre)
        assertNull(PerfilUsuario.desdeTexto("APODERADO"))
        assertEquals("Administrador", PerfilUsuario.para(Rol.ADMIN).toString())
    }

    @Test fun todosPuedenEditarSuPerfil() {
        Rol.entries.forEach {
            assertTrue(PerfilUsuario.para(it).puede(Permiso.EDITAR_PERFIL))
        }
    }

    @Test fun cadaRolTienePrivilegiosDiferenciados() {
        val permisos = Rol.entries.map { PerfilUsuario.para(it).permisos }
        assertEquals("Los 4 roles deben tener permisos distintos", 4, permisos.toSet().size)

        val estudiante = PerfilUsuario.para(Rol.ESTUDIANTE)
        assertTrue(estudiante.puede(Permiso.RENDIR_ACTIVIDADES))
        assertFalse(estudiante.puede(Permiso.VER_CURSOS))

        val docente = PerfilUsuario.para(Rol.DOCENTE)
        assertTrue(docente.puede(Permiso.ASIGNAR_OBJETIVOS))
        assertTrue(docente.puede(Permiso.VER_CURSOS))
        assertFalse(docente.puede(Permiso.PUBLICAR_CONTENIDO))

        val utp = PerfilUsuario.para(Rol.UTP)
        assertTrue(utp.puede(Permiso.PUBLICAR_CONTENIDO))
        assertFalse(utp.puede(Permiso.GESTIONAR_USUARIOS))

        val admin = PerfilUsuario.para(Rol.ADMIN)
        assertTrue(admin.puede(Permiso.GESTIONAR_USUARIOS))
        assertFalse(admin.puede(Permiso.RENDIR_ACTIVIDADES))
    }

    @Test fun saludoPolimorfico() {
        assertEquals("¡Hola, EST01! Sigamos aprendiendo", PerfilUsuario.para(Rol.ESTUDIANTE).saludo("EST01"))
        // Los funcionarios reutilizan el saludo base (super) y le agregan su cargo.
        assertEquals("Hola, DOC01 · Docente", PerfilUsuario.para(Rol.DOCENTE).saludo("DOC01"))
        assertEquals("Hola, ADM01 · Administrador", PerfilUsuario.para(Rol.ADMIN).saludo("ADM01"))
    }

    @Test fun descripcionesDistintasPorRol() {
        val descripciones = Rol.entries.map { PerfilUsuario.para(it).descripcion() }
        assertEquals(4, descripciones.toSet().size)
        assertTrue(descripciones.all { it.isNotBlank() })
    }

    @Test fun usuarioExponeSuPerfil() {
        val usuario = Usuario(3, "EST01", Rol.ESTUDIANTE)
        assertTrue(usuario.perfil is PerfilEstudiante)
    }
}
