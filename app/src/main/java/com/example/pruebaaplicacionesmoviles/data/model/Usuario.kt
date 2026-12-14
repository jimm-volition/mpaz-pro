package com.example.pruebaaplicacionesmoviles.data.model

data class Usuario(
    val id: Int,
    val alias: String,
    val rol: Rol,
    val curso: String? = null,
    val docenteId: Int? = null
) {
    /** Comportamiento según el rol (subclase de [PerfilUsuario]). */
    val perfil: PerfilUsuario
        get() = PerfilUsuario.para(rol)
}
