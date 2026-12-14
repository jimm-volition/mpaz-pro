package com.example.pruebaaplicacionesmoviles.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminCursosViewModel
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pruebaaplicacionesmoviles.core.network.UsuarioRemoto
import com.example.pruebaaplicacionesmoviles.data.model.PerfilUsuario
import com.example.pruebaaplicacionesmoviles.data.model.Rol
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzul
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzulClaro
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazBorde
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazFondo
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazTexto
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminViewModel
import kotlinx.coroutines.delay

fun nombreRol(rol: Rol): String = PerfilUsuario.para(rol).nombre

private fun nombreRol(rol: String): String =
    PerfilUsuario.desdeTexto(rol)?.nombre ?: rol

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    viewModel: AdminViewModel,
    cursosViewModel: AdminCursosViewModel,
    onCerrarSesion: () -> Unit,
    onPerfil: () -> Unit = {}
) {
    val estado by viewModel.estado.collectAsState()
    var pestana by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { viewModel.cargarUsuarios() }

    LaunchedEffect(estado.mensaje) {
        if (estado.mensaje != null) {
            delay(3000)
            viewModel.descartarMensajes()
        }
    }

    Scaffold(
        containerColor = MpazFondo,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Administración",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Cuentas, cursos y matrículas",
                            color = MpazAzulClaro,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onPerfil) {
                        Icon(
                            Icons.Filled.AccountCircle,
                            contentDescription = "Mi perfil",
                            tint = Color.White
                        )
                    }
                    Button(
                        onClick = onCerrarSesion,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = MpazAzul
                        ),
                        modifier = Modifier.padding(end = 8.dp)
                    ) { Text("Salir") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MpazAzul)
            )
        },
        floatingActionButton = {
            if (pestana == 0 && !estado.formularioVisible) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::nuevoUsuario,
                    icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                    text = { Text("Nuevo usuario") },
                    containerColor = MpazAzul,
                    contentColor = Color.White
                )
            }
        }
    ) { padding ->
      Column(Modifier.fillMaxSize().padding(padding)) {
        TabRow(selectedTabIndex = pestana) {
            Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text("Usuarios") })
            Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text("Cursos") })
        }
        AnimatedContent(
            targetState = pestana,
            transitionSpec = {
                val avanza = targetState > initialState
                (slideInHorizontally { if (avanza) it else -it } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (avanza) -it else it } + fadeOut())
            },
            label = "pestanaAdmin"
        ) { actual ->
        if (actual == 1) {
            AdminCursosContenido(cursosViewModel)
        } else
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                if (estado.cargando) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            }

            item {
                AnimatedVisibility(
                    visible = estado.mensaje != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()
                ) {
                    Aviso(estado.mensaje.orEmpty(), MpazAzulClaro, MpazTexto)
                }
                AnimatedVisibility(
                    visible = estado.error != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()
                ) {
                    Aviso(
                        estado.error.orEmpty(),
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            item {
                AnimatedVisibility(
                    visible = estado.formularioVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    FormularioUsuario(viewModel)
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = estado.filtroRol == null,
                        onClick = { viewModel.filtrarPorRol(null) },
                        label = { Text("Todos (${estado.usuarios.size})") }
                    )
                    Rol.entries.forEach { rol ->
                        val cantidad = estado.usuarios.count { it.rol == rol.name }
                        FilterChip(
                            selected = estado.filtroRol == rol,
                            onClick = { viewModel.filtrarPorRol(rol) },
                            label = { Text("${nombreRol(rol)} ($cantidad)") }
                        )
                    }
                }
            }

            if (!estado.cargando && estado.usuariosFiltrados.isEmpty()) {
                item {
                    Text(
                        "No hay usuarios para mostrar.",
                        color = MpazTexto,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }

            items(estado.usuariosFiltrados, key = { it.id }) { usuario ->
                TarjetaUsuario(
                    usuario = usuario,
                    onEditar = { viewModel.editarUsuario(usuario) },
                    onCambiarActivo = { viewModel.cambiarActivo(usuario) },
                    modifier = Modifier.animateItem()
                )
            }

            item { Spacer(Modifier.padding(40.dp)) }
        }
        }
      }
    }
}

@Composable
private fun Aviso(texto: String, fondo: Color, color: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = fondo),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Text(texto, color = color, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun FormularioUsuario(viewModel: AdminViewModel) {
    val estado by viewModel.estado.collectAsState()
    val esEdicion = estado.editandoId != null

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                if (esEdicion) "Editar usuario" else "Nuevo usuario",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MpazTexto
            )

            CampoValidado(
                valor = estado.codigo,
                etiqueta = "Código de usuario (ej. EST02)",
                error = estado.errores.codigo,
                icono = Icons.Filled.Badge,
                onChange = viewModel::actualizarCodigo,
                capitalizacion = KeyboardCapitalization.Characters
            )
            CampoValidado(
                valor = estado.nombre,
                etiqueta = "Nombre completo",
                error = estado.errores.nombre,
                icono = Icons.Filled.Person,
                onChange = viewModel::actualizarNombre,
                capitalizacion = KeyboardCapitalization.Words
            )
            CampoValidado(
                valor = estado.clave,
                etiqueta = if (esEdicion) "Nueva contraseña (opcional)" else "Contraseña",
                error = estado.errores.clave,
                icono = Icons.Filled.Lock,
                onChange = viewModel::actualizarClave,
                esClave = true
            )

            Text("Rol", fontWeight = FontWeight.SemiBold, color = MpazTexto)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Rol.entries.forEach { rol ->
                    FilterChip(
                        selected = estado.rol == rol,
                        onClick = { viewModel.actualizarRol(rol) },
                        label = { Text(nombreRol(rol)) }
                    )
                }
            }
            // Polimorfismo: cada subclase de PerfilUsuario informa sus propios permisos.
            estado.rol?.let { rol ->
                val perfil = PerfilUsuario.para(rol)
                Text(
                    "Podrá: " + perfil.permisos.joinToString(" · ") { it.descripcion.lowercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MpazAzul
                )
            }
            if (estado.errores.rol.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(estado.errores.rol, color = MaterialTheme.colorScheme.error)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                OutlinedButton(
                    onClick = viewModel::cerrarFormulario,
                    enabled = !estado.guardando
                ) { Text("Cancelar") }
                Button(
                    onClick = viewModel::guardar,
                    enabled = !estado.guardando,
                    colors = ButtonDefaults.buttonColors(containerColor = MpazAzul)
                ) { Text(if (estado.guardando) "Guardando…" else "Guardar") }
            }
        }
    }
}

@Composable
private fun CampoValidado(
    valor: String,
    etiqueta: String,
    error: String,
    icono: ImageVector,
    onChange: (String) -> Unit,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    esClave: Boolean = false
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onChange,
        label = { Text(etiqueta) },
        singleLine = true,
        leadingIcon = { Icon(icono, contentDescription = null) },
        isError = error.isNotEmpty(),
        supportingText = { if (error.isNotEmpty()) Text(error) },
        trailingIcon = {
            if (error.isNotEmpty()) {
                Icon(
                    Icons.Filled.Error,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        visualTransformation = if (esClave) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalizacion,
            keyboardType = if (esClave) KeyboardType.Password else KeyboardType.Text
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TarjetaUsuario(
    usuario: UsuarioRemoto,
    onEditar: () -> Unit,
    onCambiarActivo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondo by animateColorAsState(
        targetValue = if (usuario.activo) Color.White else MpazBorde,
        label = "fondoUsuario"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = fondo),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().animateContentSize()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (usuario.rol == Rol.ADMIN.name) Icons.Filled.AdminPanelSettings
                else Icons.Filled.Person,
                contentDescription = null,
                tint = MpazAzul
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    usuario.codigoUsuario,
                    fontWeight = FontWeight.Bold,
                    color = MpazTexto
                )
                Text(usuario.nombreCompleto, color = MpazTexto)
                Text(
                    nombreRol(usuario.rol) + if (usuario.activo) "" else " · inactivo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MpazAzul
                )
            }
            IconButton(onClick = onEditar) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar ${usuario.codigoUsuario}")
            }
            Switch(checked = usuario.activo, onCheckedChange = { onCambiarActivo() })
        }
    }
}
