package com.example.pruebaaplicacionesmoviles.viewmodel

/** Preguntas que la app ofrece al registrarse o editar el perfil. */
val PREGUNTAS_SEGURIDAD = listOf(
    "¿Cuál es el nombre de tu primera mascota?",
    "¿En qué ciudad naciste?",
    "¿Cuál es tu comida favorita?",
    "¿Cómo se llama tu mejor amigo de la infancia?"
)

/**
 * Reglas de cada campo de cuenta (registro, recuperación, perfil y panel admin).
 * Sin dependencias de Android: se prueban con JUnit puro.
 * Cada función devuelve "" si el valor es válido, o el mensaje de error.
 */
object ValidadorCuenta {

    private val patronCodigo = Regex("^[A-Z0-9]{3,30}$")

    fun codigo(valor: String): String = when {
        valor.isBlank() -> "Ingresa el código de usuario"
        !patronCodigo.matches(valor.trim().uppercase()) ->
            "Solo letras y números (3 a 30 caracteres)"
        else -> ""
    }

    fun nombre(valor: String): String = when {
        valor.isBlank() -> "Ingresa el nombre completo"
        valor.trim().length < 3 -> "El nombre es demasiado corto"
        valor.length > 150 -> "Máximo 150 caracteres"
        else -> ""
    }

    fun clave(valor: String): String = when {
        valor.isEmpty() -> "Ingresa una contraseña"
        valor.length < 8 -> "Mínimo 8 caracteres"
        valor.length > 72 -> "Máximo 72 caracteres"
        else -> ""
    }

    fun confirmacion(clave: String, confirmacion: String): String = when {
        confirmacion.isEmpty() -> "Repite la contraseña"
        clave != confirmacion -> "Las contraseñas no coinciden"
        else -> ""
    }

    fun pregunta(valor: String?): String =
        if (valor.isNullOrBlank()) "Elige una pregunta de seguridad" else ""

    fun respuesta(valor: String): String = when {
        valor.isBlank() -> "Ingresa la respuesta"
        valor.trim().length < 2 -> "La respuesta es demasiado corta"
        valor.length > 100 -> "Máximo 100 caracteres"
        else -> ""
    }
}
