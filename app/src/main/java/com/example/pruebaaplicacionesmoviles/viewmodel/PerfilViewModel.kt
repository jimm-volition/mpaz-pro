package com.example.pruebaaplicacionesmoviles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.CuentaApi
import com.example.pruebaaplicacionesmoviles.core.network.PerfilSolicitud
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerfilUiState(
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val codigo: String = "",
    val rol: String = "",
    val nombreOriginal: String = "",
    val nombre: String = "",
    val cambiarClave: Boolean = false,
    val claveActual: String = "",
    val nuevaClave: String = "",
    val confirmacion: String = "",
    val cambiarPregunta: Boolean = false,
    val pregunta: String? = null,
    val respuesta: String = "",
    val errores: Map<String, String> = emptyMap(),
    val mensaje: String? = null,
    val error: String? = null
) {
    /** La clave actual se pide solo para cambios sensibles. */
    val pideClaveActual: Boolean get() = cambiarClave || cambiarPregunta

    val hayCambios: Boolean
        get() = nombre.trim() != nombreOriginal || cambiarClave || cambiarPregunta
}

/** Edición del propio perfil, disponible para los 4 roles. */
class PerfilViewModel(
    private val api: CuentaApi = ApiCliente.cuenta
) : ViewModel() {

    private val _estado = MutableStateFlow(PerfilUiState())
    val estado: StateFlow<PerfilUiState> = _estado.asStateFlow()

    fun cargar() {
        viewModelScope.launch {
            _estado.update { PerfilUiState(cargando = true) }
            try {
                val yo = api.miPerfil()
                _estado.update {
                    it.copy(
                        codigo = yo.codigoUsuario,
                        rol = yo.rol,
                        nombreOriginal = yo.nombreCompleto,
                        nombre = yo.nombreCompleto
                    )
                }
            } catch (e: Exception) {
                _estado.update { it.copy(error = mensajeErrorCuenta(e)) }
            } finally {
                _estado.update { it.copy(cargando = false) }
            }
        }
    }

    fun campo(nombre: String, valor: String) = _estado.update {
        when (nombre) {
            "nombre" -> it.copy(nombre = valor)
            "claveActual" -> it.copy(claveActual = valor)
            "nuevaClave" -> it.copy(nuevaClave = valor)
            "confirmacion" -> it.copy(confirmacion = valor)
            "pregunta" -> it.copy(pregunta = valor)
            "respuesta" -> it.copy(respuesta = valor)
            else -> it
        }.copy(errores = it.errores - nombre, error = null, mensaje = null)
    }

    fun alternarCambioClave(activo: Boolean) = _estado.update {
        it.copy(
            cambiarClave = activo, nuevaClave = "", confirmacion = "",
            errores = it.errores - "nuevaClave" - "confirmacion" - "claveActual"
        )
    }

    fun alternarCambioPregunta(activo: Boolean) = _estado.update {
        it.copy(
            cambiarPregunta = activo, pregunta = null, respuesta = "",
            errores = it.errores - "pregunta" - "respuesta" - "claveActual"
        )
    }

    fun guardar() {
        val s = _estado.value
        if (s.guardando) return
        if (!s.hayCambios) {
            _estado.update { it.copy(mensaje = "No hay cambios que guardar") }
            return
        }

        val errores = buildMap {
            put("nombre", ValidadorCuenta.nombre(s.nombre))
            if (s.pideClaveActual && s.claveActual.isEmpty()) {
                put("claveActual", "Ingresa tu contraseña actual")
            }
            if (s.cambiarClave) {
                put("nuevaClave", ValidadorCuenta.clave(s.nuevaClave))
                put("confirmacion", ValidadorCuenta.confirmacion(s.nuevaClave, s.confirmacion))
                if (s.nuevaClave.isNotEmpty() && s.nuevaClave == s.claveActual) {
                    put("nuevaClave", "Debe ser distinta de la actual")
                }
            }
            if (s.cambiarPregunta) {
                put("pregunta", ValidadorCuenta.pregunta(s.pregunta))
                put("respuesta", ValidadorCuenta.respuesta(s.respuesta))
            }
        }.filterValues { it.isNotEmpty() }

        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }

        val solicitud = PerfilSolicitud(
            nombreCompleto = s.nombre.trim().takeIf { it != s.nombreOriginal },
            claveActual = s.claveActual.takeIf { s.pideClaveActual },
            nuevaClave = s.nuevaClave.takeIf { s.cambiarClave },
            preguntaSeguridad = s.pregunta.takeIf { s.cambiarPregunta },
            respuestaSeguridad = s.respuesta.trim().takeIf { s.cambiarPregunta }
        )

        viewModelScope.launch {
            _estado.update { it.copy(guardando = true, error = null, mensaje = null) }
            try {
                val actualizado = api.actualizarPerfil(solicitud)
                _estado.update {
                    it.copy(
                        nombreOriginal = actualizado.nombreCompleto,
                        nombre = actualizado.nombreCompleto,
                        cambiarClave = false, claveActual = "", nuevaClave = "", confirmacion = "",
                        cambiarPregunta = false, pregunta = null, respuesta = "",
                        mensaje = "Perfil actualizado"
                    )
                }
            } catch (e: Exception) {
                _estado.update {
                    it.copy(error = mensajeErrorCuenta(e, solicitudInvalida = "La contraseña actual no es correcta"))
                }
            } finally {
                _estado.update { it.copy(guardando = false) }
            }
        }
    }

    fun descartarMensaje() = _estado.update { it.copy(mensaje = null) }

    fun limpiar() {
        _estado.value = PerfilUiState()
    }
}
