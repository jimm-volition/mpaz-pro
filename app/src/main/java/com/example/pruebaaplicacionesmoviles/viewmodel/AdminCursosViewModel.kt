package com.example.pruebaaplicacionesmoviles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pruebaaplicacionesmoviles.core.network.AdminApi
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.CursoAdminRemoto
import com.example.pruebaaplicacionesmoviles.core.network.MatriculaRemota
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

/** Reglas del formulario de curso (sin Android, se prueban con JUnit). */
object ValidadorCurso {

    fun nombre(valor: String): String = when {
        valor.isBlank() -> "Ingresa el nombre del curso"
        valor.trim().length > 100 -> "Máximo 100 caracteres"
        else -> ""
    }

    fun anio(valor: String): String {
        val anio = valor.trim().toIntOrNull()
        return when {
            valor.isBlank() -> "Ingresa el año escolar"
            anio == null -> "Debe ser un número (ej. 2026)"
            anio < 2020 || anio > 2100 -> "Año fuera de rango (2020 a 2100)"
            else -> ""
        }
    }

    fun docente(id: Long?): String = if (id == null) "Elige el docente a cargo" else ""
}

data class AdminCursosUiState(
    val usuarios: List<UsuarioRemoto> = emptyList(),
    val cursos: List<CursoAdminRemoto> = emptyList(),
    val cursoAbierto: Long? = null,
    val matriculas: List<MatriculaRemota> = emptyList(),
    val estudianteElegido: Long? = null,
    val formularioVisible: Boolean = false,
    val nombre: String = "",
    val anio: String = "2026",
    val docenteId: Long? = null,
    val errores: Map<String, String> = emptyMap(),
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val mensaje: String? = null,
    val error: String? = null
) {
    val docentes: List<UsuarioRemoto>
        get() = usuarios.filter { it.rol == Rol.DOCENTE.name && it.activo }

    /** Estudiantes activos que aún no tienen matrícula activa en el curso abierto. */
    val estudiantesDisponibles: List<UsuarioRemoto>
        get() {
            val matriculados = matriculas.filter { it.activo }.map { it.estudianteId }.toSet()
            return usuarios.filter {
                it.rol == Rol.ESTUDIANTE.name && it.activo && it.id !in matriculados
            }
        }

    fun nombreDe(id: Long): String =
        usuarios.firstOrNull { it.id == id }?.let { "${it.codigoUsuario} · ${it.nombreCompleto}" }
            ?: "Usuario $id"
}

/** Panel ADMIN: cursos y matrículas (CRUD contra ms-admin). */
class AdminCursosViewModel(
    private val api: AdminApi = ApiCliente.admin
) : ViewModel() {

    private val _estado = MutableStateFlow(AdminCursosUiState())
    val estado: StateFlow<AdminCursosUiState> = _estado.asStateFlow()

    fun cargar() {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            try {
                val usuarios = api.listarUsuarios()
                val cursos = api.listarCursos().sortedWith(
                    compareByDescending<CursoAdminRemoto> { it.anioEscolar }.thenBy { it.nombre }
                )
                _estado.update { it.copy(usuarios = usuarios, cursos = cursos) }
                _estado.value.cursoAbierto?.let { recargarMatriculas(it) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensaje(e)) }
            } finally {
                _estado.update { it.copy(cargando = false) }
            }
        }
    }

    // ---------- Cursos ----------

    fun nuevoCurso() = _estado.update {
        it.copy(
            formularioVisible = true, nombre = "", anio = "2026", docenteId = null,
            errores = emptyMap(), mensaje = null, error = null
        )
    }

    fun cerrarFormulario() = _estado.update { it.copy(formularioVisible = false, errores = emptyMap()) }

    fun actualizarNombre(valor: String) = _estado.update {
        it.copy(nombre = valor, errores = it.errores - "nombre")
    }

    fun actualizarAnio(valor: String) = _estado.update {
        it.copy(anio = valor.filter(Char::isDigit).take(4), errores = it.errores - "anio")
    }

    fun elegirDocente(id: Long) = _estado.update {
        it.copy(docenteId = id, errores = it.errores - "docente")
    }

    fun crearCurso() {
        val s = _estado.value
        if (s.guardando) return
        val errores = mapOf(
            "nombre" to ValidadorCurso.nombre(s.nombre),
            "anio" to ValidadorCurso.anio(s.anio),
            "docente" to ValidadorCurso.docente(s.docenteId)
        ).filterValues { it.isNotEmpty() }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        guardar(exito = "Curso ${s.nombre.trim()} creado") {
            api.crearCurso(CursoAdminRemoto(nombre = s.nombre.trim(), anioEscolar = s.anio.toInt(), docenteId = s.docenteId!!))
            _estado.update { it.copy(formularioVisible = false) }
            cargar()
        }
    }

    // ---------- Matrículas ----------

    /** Abre o cierra el detalle de un curso. */
    fun alternarCurso(cursoId: Long) {
        if (_estado.value.cursoAbierto == cursoId) {
            _estado.update { it.copy(cursoAbierto = null, matriculas = emptyList(), estudianteElegido = null) }
            return
        }
        _estado.update {
            it.copy(cursoAbierto = cursoId, matriculas = emptyList(), estudianteElegido = null, error = null)
        }
        viewModelScope.launch {
            try {
                recargarMatriculas(cursoId)
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensaje(e)) }
            }
        }
    }

    fun elegirEstudiante(id: Long) = _estado.update { it.copy(estudianteElegido = id) }

    /** Matricula al estudiante elegido; si tenía una matrícula desactivada, la reactiva. */
    fun matricular() {
        val s = _estado.value
        val cursoId = s.cursoAbierto ?: return
        val estudianteId = s.estudianteElegido
        if (estudianteId == null) {
            _estado.update { it.copy(error = "Elige un estudiante para matricular") }
            return
        }
        val anterior = s.matriculas.firstOrNull { it.estudianteId == estudianteId }
        guardar(exito = "Matriculado: ${s.nombreDe(estudianteId)}") {
            if (anterior?.id != null) {
                api.actualizarMatricula(anterior.id, anterior.copy(activo = true))
            } else {
                api.matricular(MatriculaRemota(cursoId = cursoId, estudianteId = estudianteId))
            }
            _estado.update { it.copy(estudianteElegido = null) }
            recargarMatriculas(cursoId)
        }
    }

    /** Activa o desactiva una matrícula existente. */
    fun cambiarMatricula(matricula: MatriculaRemota) {
        val id = matricula.id ?: return
        guardar(exito = if (matricula.activo) "Matrícula desactivada" else "Matrícula reactivada") {
            if (matricula.activo) {
                val r = api.desactivarMatricula(id)
                if (!r.isSuccessful) throw HttpException(r)
            } else {
                api.actualizarMatricula(id, matricula.copy(activo = true))
            }
            recargarMatriculas(matricula.cursoId)
        }
    }

    fun descartarMensajes() = _estado.update { it.copy(mensaje = null, error = null) }

    fun limpiar() {
        _estado.value = AdminCursosUiState()
    }

    // ---------- Apoyo ----------

    private suspend fun recargarMatriculas(cursoId: Long) {
        val lista = api.matriculasDelCurso(cursoId).sortedByDescending { it.activo }
        _estado.update { if (it.cursoAbierto == cursoId) it.copy(matriculas = lista) else it }
    }

    private fun guardar(exito: String, accion: suspend () -> Unit) {
        if (_estado.value.guardando) return
        _estado.update { it.copy(guardando = true, mensaje = null, error = null) }
        viewModelScope.launch {
            try {
                accion()
                _estado.update { it.copy(mensaje = exito) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensaje(e)) }
            } finally {
                _estado.update { it.copy(guardando = false) }
            }
        }
    }

    private fun mensaje(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            400 -> "El curso debe estar activo y el usuario debe ser un estudiante/docente activo"
            401 -> "Sesión expirada, vuelve a iniciar sesión"
            403 -> "Tu perfil no tiene permiso para esta acción"
            404 -> "Curso o usuario no encontrado"
            409 -> "Ya existe (curso con ese nombre y año, o matrícula repetida)"
            else -> "Error del servidor (${e.code()})"
        }
        is IOException -> "Sin conexión con el servidor"
        else -> e.message ?: "Error inesperado"
    }
}
