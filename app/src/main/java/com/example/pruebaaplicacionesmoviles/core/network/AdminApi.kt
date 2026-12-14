package com.example.pruebaaplicacionesmoviles.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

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

/** Curso tal como lo expone ms-admin (`CursoDTO`). */
data class CursoAdminRemoto(
    val id: Long? = null,
    val nombre: String,
    val anioEscolar: Int,
    val docenteId: Long,
    val activo: Boolean = true
)

/** Matrícula de un estudiante en un curso (`MatriculaDTO`). */
data class MatriculaRemota(
    val id: Long? = null,
    val cursoId: Long,
    val estudianteId: Long,
    val activo: Boolean = true
)

/** Endpoints exclusivos del rol ADMIN (cuentas, cursos y matrículas). */
interface AdminApi {

    @GET("admin/cursos")
    suspend fun listarCursos(): List<CursoAdminRemoto>

    @POST("admin/cursos")
    suspend fun crearCurso(@Body datos: CursoAdminRemoto): CursoAdminRemoto

    @GET("admin/matriculas")
    suspend fun matriculasDelCurso(@Query("cursoId") cursoId: Long): List<MatriculaRemota>

    @POST("admin/matriculas")
    suspend fun matricular(@Body datos: MatriculaRemota): MatriculaRemota

    @PUT("admin/matriculas/{id}")
    suspend fun actualizarMatricula(
        @Path("id") id: Long,
        @Body datos: MatriculaRemota
    ): MatriculaRemota

    @DELETE("admin/matriculas/{id}")
    suspend fun desactivarMatricula(@Path("id") id: Long): Response<Unit>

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
