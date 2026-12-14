package com.example.pruebaaplicacionesmoviles.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Usuario tal como lo expone ms-admin (`UsuarioDTO`). */
data class UsuarioRemoto(
    val id: Long,
    val codigoUsuario: String,
    val nombreCompleto: String,
    val rol: String,
    val activo: Boolean = true
)

/** Cuerpo para crear/editar. `clave` es opcional al editar (null = no cambia). */
data class UsuarioSolicitud(
    val codigoUsuario: String,
    val nombreCompleto: String,
    val rol: String,
    val activo: Boolean = true,
    val clave: String? = null
)

/** Endpoints exclusivos del rol ADMIN (gestión de cuentas). */
interface AdminApi {

    @GET("usuarios")
    suspend fun listarUsuarios(): List<UsuarioRemoto>

    @POST("usuarios")
    suspend fun crearUsuario(@Body datos: UsuarioSolicitud): UsuarioRemoto

    @PUT("usuarios/{id}")
    suspend fun actualizarUsuario(
        @Path("id") id: Long,
        @Body datos: UsuarioSolicitud
    ): UsuarioRemoto

    @DELETE("usuarios/{id}")
    suspend fun desactivarUsuario(@Path("id") id: Long): Response<Unit>
}
