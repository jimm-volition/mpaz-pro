package com.example.pruebaaplicacionesmoviles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pruebaaplicacionesmoviles.core.network.AdminApi
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioSolicitud
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class ErroresUsuario(
    val codigo: String = "",
    val nombre: String = "",
    val clave: String = "",
    val rol: String = ""
) {
    val hayErrores: Boolean
        get() = listOf(codigo, nombre, clave, rol).any { it.isNotEmpty() }
}

/** Reglas del formulario de usuario, sin dependencias de Android (testeable). */
object ValidadorUsuario {

    private val patronCodigo = Regex("^[A-Z0-9]{3,30}$")

    fun validar(
        codigo: String,
        nombre: String,
        clave: String,
        rol: Rol?,
        esEdicion: Boolean
    ): ErroresUsuario = ErroresUsuario(
        codigo = when {
            codigo.isBlank() -> "Ingresa el código de usuario"
            !patronCodigo.matches(codigo.trim().uppercase()) ->
                "Solo letras y números (3 a 30 caracteres)"
            else -> ""
        },
        nombre = when {
            nombre.isBlank() -> "Ingresa el nombre completo"
            nombre.trim().length < 3 -> "El nombre es demasiado corto"
            nombre.length > 150 -> "Máximo 150 caracteres"
            else -> ""
        },
        clave = when {
            clave.isEmpty() && esEdicion -> ""
            clave.isEmpty() -> "Ingresa una contraseña"
            clave.length < 8 -> "Mínimo 8 caracteres"
            clave.length > 72 -> "Máximo 72 caracteres"
            else -> ""
        },
        rol = if (rol == null) "Selecciona un rol" else ""
    )
}

data class AdminUiState(
    val usuarios: List<UsuarioRemoto> = emptyList(),
    val filtroRol: Rol? = null,
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val formularioVisible: Boolean = false,
    val editandoId: Long? = null,
    val codigo: String = "",
    val nombre: String = "",
    val clave: String = "",
    val rol: Rol? = null,
    val errores: ErroresUsuario = ErroresUsuario(),
    val mensaje: String? = null,
    val error: String? = null
) {
    val usuariosFiltrados: List<UsuarioRemoto>
        get() = if (filtroRol == null) usuarios
        else usuarios.filter { it.rol == filtroRol.name }
}

class AdminViewModel(
    private val api: AdminApi = ApiCliente.admin
) : ViewModel() {

    private val _estado = MutableStateFlow(AdminUiState())
    val estado: StateFlow<AdminUiState> = _estado.asStateFlow()

    fun cargarUsuarios() {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true, error = null) }
            try {
                val lista = api.listarUsuarios()
                    .sortedWith(compareBy({ it.rol }, { it.codigoUsuario }))
                _estado.update { it.copy(usuarios = lista) }
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensajeDeError(e)) }
            } finally {
                _estado.update { it.copy(cargando = false) }
            }
        }
    }

    fun filtrarPorRol(rol: Rol?) = _estado.update { it.copy(filtroRol = rol) }

    fun nuevoUsuario() = _estado.update {
        it.copy(
            formularioVisible = true,
            editandoId = null,
            codigo = "",
            nombre = "",
            clave = "",
            rol = null,
            errores = ErroresUsuario(),
            mensaje = null,
            error = null
        )
    }

    fun editarUsuario(usuario: UsuarioRemoto) = _estado.update {
        it.copy(
            formularioVisible = true,
            editandoId = usuario.id,
            codigo = usuario.codigoUsuario,
            nombre = usuario.nombreCompleto,
            clave = "",
            rol = Rol.entries.firstOrNull { r -> r.name == usuario.rol },
            errores = ErroresUsuario(),
            mensaje = null,
            error = null
        )
    }

    fun cerrarFormulario() = _estado.update {
        it.copy(formularioVisible = false, editandoId = null, errores = ErroresUsuario())
    }

    fun actualizarCodigo(valor: String) = _estado.update {
        it.copy(codigo = valor, errores = it.errores.copy(codigo = ""))
    }

    fun actualizarNombre(valor: String) = _estado.update {
        it.copy(nombre = valor, errores = it.errores.copy(nombre = ""))
    }

    fun actualizarClave(valor: String) = _estado.update {
        it.copy(clave = valor, errores = it.errores.copy(clave = ""))
    }

    fun actualizarRol(valor: Rol) = _estado.update {
        it.copy(rol = valor, errores = it.errores.copy(rol = ""))
    }

    fun guardar() {
        val actual = _estado.value
        if (actual.guardando) return

        val esEdicion = actual.editandoId != null
        val errores = ValidadorUsuario.validar(
            actual.codigo, actual.nombre, actual.clave, actual.rol, esEdicion
        )
        if (errores.hayErrores) {
            _estado.update { it.copy(errores = errores) }
            return
        }

        val original = actual.usuarios.firstOrNull { it.id == actual.editandoId }
        val solicitud = UsuarioSolicitud(
            codigoUsuario = actual.codigo.trim().uppercase(),
            nombreCompleto = actual.nombre.trim(),
            rol = actual.rol!!.name,
            activo = original?.activo ?: true,
            clave = actual.clave.ifEmpty { null }
        )

        viewModelScope.launch {
            _estado.update { it.copy(guardando = true, error = null, mensaje = null) }
            try {
                if (esEdicion) {
                    api.actualizarUsuario(actual.editandoId!!, solicitud)
                } else {
                    api.crearUsuario(solicitud)
                }
                _estado.update {
                    it.copy(
                        formularioVisible = false,
                        editandoId = null,
                        mensaje = if (esEdicion) "Usuario actualizado"
                        else "Usuario ${solicitud.codigoUsuario} creado"
                    )
                }
                cargarUsuarios()
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensajeDeError(e)) }
            } finally {
                _estado.update { it.copy(guardando = false) }
            }
        }
    }

    /** Activa o desactiva la cuenta (DELETE = baja lógica, PUT = reactivar). */
    fun cambiarActivo(usuario: UsuarioRemoto) {
        viewModelScope.launch {
            _estado.update { it.copy(error = null, mensaje = null) }
            try {
                if (usuario.activo) {
                    val respuesta = api.desactivarUsuario(usuario.id)
                    if (!respuesta.isSuccessful) throw HttpException(respuesta)
                } else {
                    api.actualizarUsuario(
                        usuario.id,
                        UsuarioSolicitud(
                            codigoUsuario = usuario.codigoUsuario,
                            nombreCompleto = usuario.nombreCompleto,
                            rol = usuario.rol,
                            activo = true
                        )
                    )
                }
                _estado.update {
                    it.copy(
                        mensaje = if (usuario.activo)
                            "${usuario.codigoUsuario} desactivado"
                        else "${usuario.codigoUsuario} reactivado"
                    )
                }
                cargarUsuarios()
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensajeDeError(e)) }
            }
        }
    }

    fun descartarMensajes() = _estado.update { it.copy(mensaje = null, error = null) }

    fun limpiar() {
        _estado.value = AdminUiState()
    }

    private fun mensajeDeError(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            400 -> "Datos inválidos o acción no permitida sobre tu propia cuenta"
            401 -> "Sesión expirada, vuelve a iniciar sesión"
            403 -> "Tu perfil no tiene permiso para esta acción"
            404 -> "Usuario no encontrado"
            409 -> "El código de usuario ya existe"
            else -> "Error del servidor (${e.code()})"
        }
        is IOException -> "Sin conexión con el servidor"
        else -> e.message ?: "Error inesperado"
    }
}
