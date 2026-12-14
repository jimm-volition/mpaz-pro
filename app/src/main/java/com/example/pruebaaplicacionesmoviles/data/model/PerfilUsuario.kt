package com.example.pruebaaplicacionesmoviles.data.model

/** Acciones que la app permite según el rol (espejo de las reglas del backend). */
enum class Permiso(val descripcion: String) {
    EDITAR_PERFIL("Editar tu perfil y tu contraseña"),
    VER_CONTENIDO_PUBLICADO("Ver unidades y materiales publicados"),
    RENDIR_ACTIVIDADES("Responder prácticas y la prueba final"),
    VER_CURSOS("Ver cursos y estudiantes"),
    ASIGNAR_OBJETIVOS("Asignar objetivos de aprendizaje a estudiantes"),
    GENERAR_INFORMES("Ver resultados y generar informes PDF"),
    GESTIONAR_CONTENIDO("Crear unidades, objetivos, materiales y actividades"),
    PUBLICAR_CONTENIDO("Revisar, autorizar y publicar contenido"),
    GESTIONAR_USUARIOS("Crear, editar y desactivar cuentas"),
    GESTIONAR_CURSOS("Administrar cursos y matrículas")
}

/**
 * Raíz de la jerarquía de roles (POO: abstracción, herencia y polimorfismo).
 *
 * Cada subclase define sus propios permisos y textos; el resto de la app trabaja
 * con [PerfilUsuario] sin preguntar de qué rol se trata (polimorfismo).
 */
abstract class PerfilUsuario(val rol: Rol) {

    /** Nombre del rol para mostrar en la interfaz. */
    abstract val nombre: String

    /** Permisos exclusivos del rol; los comunes se suman en [permisos]. */
    protected abstract val permisosPropios: Set<Permiso>

    /** Todos los permisos: los comunes a cualquier usuario más los propios del rol. */
    val permisos: Set<Permiso>
        get() = PERMISOS_COMUNES + permisosPropios

    fun puede(permiso: Permiso): Boolean = permiso in permisos

    /** Descripción breve de lo que hace el rol en la plataforma. */
    abstract fun descripcion(): String

    /** Saludo por defecto; las subclases pueden especializarlo. */
    open fun saludo(alias: String): String = "Hola, $alias"

    override fun toString(): String = nombre

    companion object {
        private val PERMISOS_COMUNES = setOf(Permiso.EDITAR_PERFIL)

        /** Fábrica: entrega la subclase que corresponde al rol. */
        fun para(rol: Rol): PerfilUsuario = when (rol) {
            Rol.ESTUDIANTE -> PerfilEstudiante()
            Rol.DOCENTE -> PerfilDocente()
            Rol.UTP -> PerfilUtp()
            Rol.ADMIN -> PerfilAdmin()
        }

        /** Igual que [para], pero desde el texto que envía el backend ("DOCENTE"). */
        fun desdeTexto(rol: String): PerfilUsuario? =
            Rol.entries.firstOrNull { it.name == rol }?.let(::para)
    }
}

class PerfilEstudiante : PerfilUsuario(Rol.ESTUDIANTE) {
    override val nombre = "Estudiante"
    override val permisosPropios = setOf(
        Permiso.VER_CONTENIDO_PUBLICADO,
        Permiso.RENDIR_ACTIVIDADES
    )

    override fun descripcion() = "Aprende con los materiales y actividades de tu curso."

    override fun saludo(alias: String) = "¡Hola, $alias! Sigamos aprendiendo"
}

/**
 * Nivel intermedio: personal del colegio. Comparte permisos y saludo
 * entre Docente, UTP y Administrador (herencia de varios niveles).
 */
abstract class PerfilFuncionario(rol: Rol) : PerfilUsuario(rol) {

    /** Permisos del personal + los de cada cargo. */
    protected abstract val permisosDelCargo: Set<Permiso>

    final override val permisosPropios: Set<Permiso>
        get() = setOf(Permiso.VER_CURSOS) + permisosDelCargo

    override fun saludo(alias: String) = "${super.saludo(alias)} · $nombre"
}

class PerfilDocente : PerfilFuncionario(Rol.DOCENTE) {
    override val nombre = "Docente"
    override val permisosDelCargo = setOf(
        Permiso.ASIGNAR_OBJETIVOS,
        Permiso.GENERAR_INFORMES
    )

    override fun descripcion() = "Asigna objetivos a tus estudiantes y sigue su avance."
}

class PerfilUtp : PerfilFuncionario(Rol.UTP) {
    override val nombre = "UTP"
    override val permisosDelCargo = setOf(
        Permiso.GESTIONAR_CONTENIDO,
        Permiso.PUBLICAR_CONTENIDO
    )

    override fun descripcion() = "Diseña y publica el contenido pedagógico."
}

class PerfilAdmin : PerfilFuncionario(Rol.ADMIN) {
    override val nombre = "Administrador"
    override val permisosDelCargo = setOf(
        Permiso.GESTIONAR_USUARIOS,
        Permiso.GESTIONAR_CURSOS
    )

    override fun descripcion() = "Administra las cuentas, cursos y matrículas."
}
