package com.example.pruebaaplicacionesmoviles.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

data class RegistroSolicitud(
    val codigoUsuario: String,
    val nombreCompleto: String,
    val clave: String,
    val preguntaSeguridad: String,
    val respuestaSeguridad: String
)

data class SolicitudPregunta(val codigoUsuario: String)

data class PreguntaSeguridad(
    val codigoUsuario: String,
    val preguntaSeguridad: String
)

data class RecuperacionSolicitud(
    val codigoUsuario: String,
    val respuestaSeguridad: String,
    val nuevaClave: String
)

/** Campos nulos = no se modifican (Gson no serializa nulls). */
data class PerfilSolicitud(
    val nombreCompleto: String? = null,
    val claveActual: String? = null,
    val nuevaClave: String? = null,
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null
)

/** Cuenta propia: registro y recuperación (públicos) y perfil (con sesión). */
interface CuentaApi {

    @POST("auth/registro")
    suspend fun registrar(@Body datos: RegistroSolicitud): UsuarioRemoto

    @POST("auth/recuperacion/pregunta")
    suspend fun obtenerPregunta(@Body datos: SolicitudPregunta): PreguntaSeguridad

    @POST("auth/recuperacion")
    suspend fun recuperar(@Body datos: RecuperacionSolicitud): Response<Unit>

    @GET("auth/me")
    suspend fun miPerfil(): UsuarioRemoto

    @PUT("auth/perfil")
    suspend fun actualizarPerfil(@Body datos: PerfilSolicitud): UsuarioRemoto
}
