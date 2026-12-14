
package com.example.pruebaaplicacionesmoviles

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.example.pruebaaplicacionesmoviles.ui.screens.PerfilScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.RecuperarClaveScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.RegistroScreen
import com.example.pruebaaplicacionesmoviles.viewmodel.CuentaViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.PerfilViewModel
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import com.example.pruebaaplicacionesmoviles.ui.screens.ActividadScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.DocenteScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.EstudianteDashboard
import com.example.pruebaaplicacionesmoviles.ui.screens.LoginScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.UnidadDetalleScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.UnidadesContenido
import com.example.pruebaaplicacionesmoviles.ui.screens.UtpScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.UtpContenidoRemotoScreen
import com.example.pruebaaplicacionesmoviles.ui.screens.UtpActividadesScreen
import com.example.pruebaaplicacionesmoviles.ui.theme.PruebaAplicacionesMovilesTheme
import com.example.pruebaaplicacionesmoviles.ui.screens.AdminScreen
import com.example.pruebaaplicacionesmoviles.viewmodel.ActividadViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminCursosViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.ContenidoViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.DocenteViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.LoginViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.UtpViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.UtpContenidosViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.UtpActividadesViewModel
import com.example.pruebaaplicacionesmoviles.core.network.ApiCliente

/** Pantallas accesibles sin iniciar sesión. */
enum class PantallaPublica { LOGIN, REGISTRO, RECUPERAR }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val repositorio = (application as MpazApp).repositorio

        val loginViewModel =
            ViewModelProvider(this)[LoginViewModel::class.java]

        val docenteViewModel =
            ViewModelProvider(this)[DocenteViewModel::class.java]

        val utpViewModel =
            ViewModelProvider(this)[UtpViewModel::class.java]

        val actividadViewModel =
            ViewModelProvider(this)[ActividadViewModel::class.java]

        val contenidoViewModel =
            ViewModelProvider(this)[ContenidoViewModel::class.java]

        val utpContenidosViewModel =
            ViewModelProvider(this)[UtpContenidosViewModel::class.java]

        val utpActividadesViewModel =
            ViewModelProvider(this)[UtpActividadesViewModel::class.java]

        val adminViewModel =
            ViewModelProvider(this)[AdminViewModel::class.java]

        val adminCursosViewModel =
            ViewModelProvider(this)[AdminCursosViewModel::class.java]

        val cuentaViewModel =
            ViewModelProvider(this)[CuentaViewModel::class.java]

        val perfilViewModel =
            ViewModelProvider(this)[PerfilViewModel::class.java]

        setContent {
            PruebaAplicacionesMovilesTheme {

                val usuarioActual by
                loginViewModel.usuarioAutenticado.collectAsState()

                // Navegación sin sesión: login, registro o recuperación.
                var pantallaPublica by remember {
                    mutableStateOf(PantallaPublica.LOGIN)
                }

                // Con sesión: la pantalla de perfil se abre sobre la del rol.
                var verPerfil by remember { mutableStateOf(false) }
                val abrirPerfil = { verPerfil = true }

                LaunchedEffect(usuarioActual) {
                    if (usuarioActual == null) {
                        verPerfil = false
                        perfilViewModel.limpiar()
                    }
                }

                BackHandler(
                    enabled = verPerfil ||
                        (usuarioActual == null && pantallaPublica != PantallaPublica.LOGIN)
                ) {
                    if (verPerfil) verPerfil = false
                    else pantallaPublica = PantallaPublica.LOGIN
                }

                if (usuarioActual != null && verPerfil) {
                    PerfilScreen(
                        viewModel = perfilViewModel,
                        onVolver = { verPerfil = false }
                    )
                } else when (usuarioActual?.rol) {

                    null -> {
                        AnimatedContent(
                            targetState = pantallaPublica,
                            transitionSpec = {
                                val haciaAdelante = targetState != PantallaPublica.LOGIN
                                (slideInHorizontally { if (haciaAdelante) it else -it } + fadeIn()) togetherWith
                                    (slideOutHorizontally { if (haciaAdelante) -it else it } + fadeOut())
                            },
                            label = "pantallaPublica"
                        ) { pantalla ->
                            when (pantalla) {
                                PantallaPublica.LOGIN -> LoginScreen(
                                    loginViewModel = loginViewModel,
                                    onRegistrarse = {
                                        pantallaPublica = PantallaPublica.REGISTRO
                                    },
                                    onOlvideClave = {
                                        pantallaPublica = PantallaPublica.RECUPERAR
                                    }
                                )

                                PantallaPublica.REGISTRO -> RegistroScreen(
                                    viewModel = cuentaViewModel,
                                    onVolver = {
                                        pantallaPublica = PantallaPublica.LOGIN
                                    },
                                    onRegistrado = { codigo ->
                                        loginViewModel.prepararIngreso(
                                            codigo,
                                            Rol.ESTUDIANTE,
                                            "Cuenta $codigo creada. Ingresa con tu contraseña."
                                        )
                                        pantallaPublica = PantallaPublica.LOGIN
                                    }
                                )

                                PantallaPublica.RECUPERAR -> RecuperarClaveScreen(
                                    viewModel = cuentaViewModel,
                                    onVolver = {
                                        pantallaPublica = PantallaPublica.LOGIN
                                    },
                                    onRecuperada = { codigo ->
                                        loginViewModel.prepararIngreso(
                                            codigo,
                                            null,
                                            "Contraseña actualizada. Ingresa con la nueva."
                                        )
                                        pantallaPublica = PantallaPublica.LOGIN
                                    }
                                )
                            }
                        }
                    }

                    Rol.ESTUDIANTE -> {
                        usuarioActual?.let { estudiante ->

                            val contenidoEstado by
                            contenidoViewModel.estado.collectAsState()

                            val asignaturas = contenidoEstado.asignaturas
                            val unidades = contenidoEstado.unidades

                            LaunchedEffect(estudiante.id) {
                                contenidoViewModel.cargarContenidos()
                            }

                            val flujoProgresos = remember(estudiante.id) {
                                repositorio.observarProgreso(estudiante.id)
                            }

                            val progresos by flujoProgresos.collectAsState(
                                initial = emptyList()
                            )

                            var asignaturaSeleccionada by
                            remember(estudiante.id) {
                                mutableStateOf<Int?>(null)
                            }

                            var unidadSeleccionada by
                            remember(estudiante.id) {
                                mutableStateOf<Int?>(null)
                            }

                            var actividadAbierta by
                            remember(estudiante.id) {
                                mutableStateOf(false)
                            }

                            when {

                                unidadSeleccionada != null -> {

                                    val unidad = unidades.find {
                                        it.id == unidadSeleccionada
                                    }

                                    if (unidad != null) {

                                        if (actividadAbierta) {

                                            ActividadScreen(
                                                estudianteId = estudiante.id,
                                                unidadId = unidad.id,
                                                viewModel = actividadViewModel,
                                                onVolver = {
                                                    actividadAbierta = false
                                                }
                                            )

                                        } else {

                                            LaunchedEffect(
                                                estudiante.id,
                                                unidad.id
                                            ) {
                                                repositorio.marcarContenidoVisto(
                                                    estudiante.id,
                                                    unidad.id
                                                )
                                            }

                                            UnidadDetalleScreen(
                                                unidad = unidad,
                                                viewModel = contenidoViewModel,
                                                onVolver = {
                                                    unidadSeleccionada = null
                                                },
                                                onAbrirActividades = {
                                                    actividadAbierta = true
                                                }
                                            )
                                        }

                                    } else {
                                        LaunchedEffect(unidadSeleccionada) {
                                            unidadSeleccionada = null
                                        }
                                    }
                                }

                                asignaturaSeleccionada != null -> {

                                    val idAsignatura = asignaturaSeleccionada

                                    if (idAsignatura != null) {
                                        UnidadesContenido(
                                            asignaturaId = idAsignatura,
                                            asignaturas = asignaturas,
                                            unidades = unidades,
                                            progresos = progresos,
                                            onVolver = {
                                                asignaturaSeleccionada = null
                                            },
                                            onAbrirUnidad = { unidadId ->
                                                unidadSeleccionada = unidadId
                                            }
                                        )
                                    }
                                }

                                else -> {

                                    var porcentajeServidor by remember {
                                        mutableStateOf<Int?>(null)
                                    }

                                    LaunchedEffect(estudiante.id) {
                                        porcentajeServidor = try {
                                            val objetivos = ApiCliente.progreso.inicio().objetivos
                                            if (objetivos.isEmpty()) {
                                                0
                                            } else {
                                                objetivos.sumOf { it.porcentajeAvance } / objetivos.size
                                            }
                                        } catch (e: Exception) {
                                            null
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .statusBarsPadding()
                                    ) {

                                        Row(modifier = Modifier.padding(8.dp)) {
                                            Button(
                                                onClick = {
                                                    contenidoViewModel.limpiar()
                                                    loginViewModel.cerrarSesion()
                                                }
                                            ) {
                                                Text("Cerrar sesión")
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            OutlinedButton(onClick = abrirPerfil) {
                                                Text("Mi perfil")
                                            }
                                        }

                                        if (contenidoEstado.cargando) {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        contenidoEstado.error?.let { mensaje ->

                                            Text(
                                                text = "Error: $mensaje",
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(12.dp)
                                            )

                                            Button(
                                                onClick = {
                                                    contenidoViewModel.cargarContenidos()
                                                },
                                                modifier = Modifier.padding(
                                                    horizontal = 12.dp
                                                )
                                            ) {
                                                Text("Reintentar")
                                            }
                                        }

                                        EstudianteDashboard(
                                            usuario = estudiante,
                                            asignaturas = asignaturas,
                                            unidades = unidades,
                                            progresos = progresos,
                                            onAbrirAsignatura = {
                                                asignaturaSeleccionada = it
                                            },
                                            modifier = Modifier.weight(1f),
                                            porcentajeServidor = porcentajeServidor
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Rol.DOCENTE -> {

                        DocenteScreen(
                            viewModel = docenteViewModel,
                            onCerrarSesion = {
                                contenidoViewModel.limpiar()
                                loginViewModel.cerrarSesion()
                            },
                            onPerfil = abrirPerfil
                        )
                    }

                    Rol.ADMIN -> {
                        AdminScreen(
                            viewModel = adminViewModel,
                            cursosViewModel = adminCursosViewModel,
                            onCerrarSesion = {
                                adminViewModel.limpiar()
                                adminCursosViewModel.limpiar()
                                loginViewModel.cerrarSesion()
                            },
                            onPerfil = abrirPerfil
                        )
                    }

                    Rol.UTP -> {
                        UtpContenidoRemotoScreen(
                            viewModel = utpContenidosViewModel,
                            onVolver = {
                                utpContenidosViewModel.limpiar()
                                utpActividadesViewModel.limpiar()
                                loginViewModel.cerrarSesion()
                            },
                            onPerfil = abrirPerfil,
                            actividadesDelObjetivo = { objetivoId, codigo, volver ->
                                UtpActividadesScreen(
                                    objetivoId = objetivoId,
                                    codigoObjetivo = codigo,
                                    viewModel = utpActividadesViewModel,
                                    onVolver = volver
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
