package com.example.pruebaaplicacionesmoviles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente
import com.example.pruebaaplicacionesmoviles.core.network.CuentaApi
import com.example.pruebaaplicacionesmoviles.core.network.RecuperacionSolicitud
import com.example.pruebaaplicacionesmoviles.core.network.RegistroSolicitud
import com.example.pruebaaplicacionesmoviles.core.network.SolicitudPregunta
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class RegistroUiState(
    val codigo: String = "",
    val nombre: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val pregunta: String? = null,
    val respuesta: String = "",
    val errores: Map<String, String> = emptyMap(),
    val enviando: Boolean = false,
    val error: String? = null,
    /** Código de la cuenta creada; la UI vuelve al login al recibirlo. */
    val registrado: String? = null
)

data class RecuperacionUiState(
    /** 1 = pedir código, 2 = responder pregunta y nueva clave. */
    val paso: Int = 1,
    val codigo: String = "",
    val pregunta: String = "",
    val respuesta: String = "",
    val nuevaClave: String = "",
    val confirmacion: String = "",
    val errores: Map<String, String> = emptyMap(),
    val enviando: Boolean = false,
    val error: String? = null,
    val completado: Boolean = false
)

/** Flujos públicos (sin sesión): registro de estudiante y recuperación de contraseña. */
class CuentaViewModel(
    private val api: CuentaApi = ApiCliente.cuenta
) : ViewModel() {

    private val _registro = MutableStateFlow(RegistroUiState())
    val registro: StateFlow<RegistroUiState> = _registro.asStateFlow()

    private val _recuperacion = MutableStateFlow(RecuperacionUiState())
    val recuperacion: StateFlow<RecuperacionUiState> = _recuperacion.asStateFlow()

    // ---------- Registro ----------

    fun registroCampo(campo: String, valor: String) = _registro.update {
        when (campo) {
            "codigo" -> it.copy(codigo = valor)
            "nombre" -> it.copy(nombre = valor)
            "clave" -> it.copy(clave = valor)
            "confirmacion" -> it.copy(confirmacion = valor)
            "pregunta" -> it.copy(pregunta = valor)
            "respuesta" -> it.copy(respuesta = valor)
            else -> it
        }.copy(errores = it.errores - campo, error = null)
    }

    fun registrar() {
        val s = _registro.value
        if (s.enviando) return

        val errores = mapOf(
            "codigo" to ValidadorCuenta.codigo(s.codigo),
            "nombre" to ValidadorCuenta.nombre(s.nombre),
            "clave" to ValidadorCuenta.clave(s.clave),
            "confirmacion" to ValidadorCuenta.confirmacion(s.clave, s.confirmacion),
            "pregunta" to ValidadorCuenta.pregunta(s.pregunta),
            "respuesta" to ValidadorCuenta.respuesta(s.respuesta)
        ).filterValues { it.isNotEmpty() }

        if (errores.isNotEmpty()) {
            _registro.update { it.copy(errores = errores) }
            return
        }

        viewModelScope.launch {
            _registro.update { it.copy(enviando = true, error = null) }
            try {
                val creado = api.registrar(
                    RegistroSolicitud(
                        codigoUsuario = s.codigo.trim().uppercase(),
                        nombreCompleto = s.nombre.trim(),
                        clave = s.clave,
                        preguntaSeguridad = s.pregunta!!,
                        respuestaSeguridad = s.respuesta.trim()
                    )
                )
                _registro.update { it.copy(registrado = creado.codigoUsuario) }
            } catch (e: Exception) {
                _registro.update {
                    it.copy(error = mensajeErrorCuenta(e, conflicto = "Ese código de usuario ya está en uso"))
                }
            } finally {
                _registro.update { it.copy(enviando = false) }
            }
        }
    }

    fun reiniciarRegistro() {
        _registro.value = RegistroUiState()
    }

    // ---------- Recuperación ----------

    fun recuperacionCampo(campo: String, valor: String) = _recuperacion.update {
        when (campo) {
            "codigo" -> it.copy(codigo = valor)
            "respuesta" -> it.copy(respuesta = valor)
            "nuevaClave" -> it.copy(nuevaClave = valor)
            "confirmacion" -> it.copy(confirmacion = valor)
            else -> it
        }.copy(errores = it.errores - campo, error = null)
    }

    /** Paso 1: busca la pregunta de seguridad del usuario. */
    fun buscarPregunta() {
        val s = _recuperacion.value
        if (s.enviando) return

        val errorCodigo = ValidadorCuenta.codigo(s.codigo)
        if (errorCodigo.isNotEmpty()) {
            _recuperacion.update { it.copy(errores = mapOf("codigo" to errorCodigo)) }
            return
        }

        viewModelScope.launch {
            _recuperacion.update { it.copy(enviando = true, error = null) }
            try {
                val respuesta = api.obtenerPregunta(
                    SolicitudPregunta(s.codigo.trim().uppercase())
                )
                _recuperacion.update {
                    it.copy(paso = 2, codigo = respuesta.codigoUsuario, pregunta = respuesta.preguntaSeguridad)
                }
            } catch (e: Exception) {
                _recuperacion.update { it.copy(error = mensajeErrorCuenta(e)) }
            } finally {
                _recuperacion.update { it.copy(enviando = false) }
            }
        }
    }

    /** Paso 2: valida la respuesta y fija la nueva contraseña. */
    fun cambiarClave() {
        val s = _recuperacion.value
        if (s.enviando) return

        val errores = mapOf(
            "respuesta" to ValidadorCuenta.respuesta(s.respuesta),
            "nuevaClave" to ValidadorCuenta.clave(s.nuevaClave),
            "confirmacion" to ValidadorCuenta.confirmacion(s.nuevaClave, s.confirmacion)
        ).filterValues { it.isNotEmpty() }

        if (errores.isNotEmpty()) {
            _recuperacion.update { it.copy(errores = errores) }
            return
        }

        viewModelScope.launch {
            _recuperacion.update { it.copy(enviando = true, error = null) }
            try {
                val r = api.recuperar(
                    RecuperacionSolicitud(s.codigo, s.respuesta.trim(), s.nuevaClave)
                )
                if (!r.isSuccessful) throw HttpException(r)
                _recuperacion.update { it.copy(completado = true) }
            } catch (e: Exception) {
                _recuperacion.update {
                    it.copy(error = mensajeErrorCuenta(e, solicitudInvalida = "La respuesta no es correcta"))
                }
            } finally {
                _recuperacion.update { it.copy(enviando = false) }
            }
        }
    }

    fun volverAlPasoUno() = _recuperacion.update {
        RecuperacionUiState(codigo = it.codigo)
    }

    fun reiniciarRecuperacion() {
        _recuperacion.value = RecuperacionUiState()
    }
}

/** Traduce errores HTTP/red a mensajes para el usuario. */
internal fun mensajeErrorCuenta(
    e: Exception,
    solicitudInvalida: String = "Revisa los datos ingresados",
    conflicto: String = "La cuenta no tiene pregunta de seguridad. Contacta al administrador."
): String = when (e) {
    is HttpException -> when (e.code()) {
        400 -> solicitudInvalida
        401 -> "Sesión expirada, vuelve a iniciar sesión"
        403 -> "Tu cuenta está deshabilitada. Contacta al administrador."
        404 -> "No existe un usuario con ese código"
        409 -> conflicto
        else -> "Error del servidor (${e.code()})"
    }
    is IOException -> "Sin conexión con el servidor"
    else -> e.message ?: "Error inesperado"
}
