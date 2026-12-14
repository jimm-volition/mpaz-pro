package com.example.pruebaaplicacionesmoviles.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.CheckCircle
import com.example.pruebaaplicacionesmoviles.data.model.PerfilUsuario
import com.example.pruebaaplicacionesmoviles.ui.components.AvisoFormulario
import com.example.pruebaaplicacionesmoviles.ui.components.CampoFormulario
import com.example.pruebaaplicacionesmoviles.ui.components.SelectorPregunta
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzul
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzulClaro
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazFondo
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazTexto
import com.example.pruebaaplicacionesmoviles.viewmodel.PREGUNTAS_SEGURIDAD
import com.example.pruebaaplicacionesmoviles.viewmodel.PerfilViewModel
import kotlinx.coroutines.delay

@Composable
fun PerfilScreen(
    viewModel: PerfilViewModel,
    onVolver: () -> Unit
) {
    val estado by viewModel.estado.collectAsState()
    val perfil = PerfilUsuario.desdeTexto(estado.rol)

    LaunchedEffect(Unit) { viewModel.cargar() }

    LaunchedEffect(estado.mensaje) {
        if (estado.mensaje != null) {
            delay(3000)
            viewModel.descartarMensaje()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MpazFondo)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onVolver) { Text("← Volver") }

        Card(
            colors = CardDefaults.cardColors(containerColor = MpazAzul),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = Color.White
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "Mi perfil",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        buildString {
                            append(estado.codigo)
                            perfil?.let { append(" · ").append(it.nombre) }
                        },
                        color = MpazAzulClaro
                    )
                }
            }
        }

        if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

        // Permisos del rol: cada subclase de PerfilUsuario define los suyos (polimorfismo).
        AnimatedVisibility(visible = perfil != null, enter = fadeIn() + expandVertically()) {
            perfil?.let { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Tu rol: ${p.nombre}", fontWeight = FontWeight.Bold, color = MpazTexto)
                        Text(p.descripcion(), color = MpazTexto)
                        p.permisos.forEach { permiso ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MpazAzul
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(permiso.descripcion, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = estado.mensaje != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut()
        ) { AvisoFormulario(estado.mensaje.orEmpty(), esError = false) }

        AnimatedVisibility(
            visible = estado.error != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut()
        ) { AvisoFormulario(estado.error.orEmpty(), esError = true) }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Datos personales", fontWeight = FontWeight.Bold, color = MpazTexto)
                CampoFormulario(
                    valor = estado.nombre,
                    etiqueta = "Nombre completo",
                    error = estado.errores["nombre"],
                    icono = Icons.Filled.Person,
                    onChange = { viewModel.campo("nombre", it) },
                    capitalizacion = KeyboardCapitalization.Words,
                    habilitado = !estado.cargando
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp))

                Interruptor(
                    texto = "Cambiar contraseña",
                    activo = estado.cambiarClave,
                    onCambio = viewModel::alternarCambioClave
                )
                AnimatedVisibility(
                    visible = estado.cambiarClave,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        CampoFormulario(
                            valor = estado.nuevaClave,
                            etiqueta = "Nueva contraseña (mínimo 8)",
                            error = estado.errores["nuevaClave"],
                            icono = Icons.Filled.Lock,
                            onChange = { viewModel.campo("nuevaClave", it) },
                            esClave = true
                        )
                        CampoFormulario(
                            valor = estado.confirmacion,
                            etiqueta = "Repite la nueva contraseña",
                            error = estado.errores["confirmacion"],
                            icono = Icons.Filled.Lock,
                            onChange = { viewModel.campo("confirmacion", it) },
                            esClave = true
                        )
                    }
                }

                Interruptor(
                    texto = "Cambiar pregunta de seguridad",
                    activo = estado.cambiarPregunta,
                    onCambio = viewModel::alternarCambioPregunta
                )
                AnimatedVisibility(
                    visible = estado.cambiarPregunta,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        SelectorPregunta(
                            preguntas = PREGUNTAS_SEGURIDAD,
                            seleccionada = estado.pregunta,
                            error = estado.errores["pregunta"],
                            onSeleccionar = { viewModel.campo("pregunta", it) }
                        )
                        CampoFormulario(
                            valor = estado.respuesta,
                            etiqueta = "Nueva respuesta",
                            error = estado.errores["respuesta"],
                            icono = Icons.Filled.QuestionAnswer,
                            onChange = { viewModel.campo("respuesta", it) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = estado.pideClaveActual,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(
                            "Confirma con tu contraseña actual",
                            style = MaterialTheme.typography.bodySmall,
                            color = MpazTexto
                        )
                        CampoFormulario(
                            valor = estado.claveActual,
                            etiqueta = "Contraseña actual",
                            error = estado.errores["claveActual"],
                            icono = Icons.Filled.Lock,
                            onChange = { viewModel.campo("claveActual", it) },
                            esClave = true
                        )
                    }
                }

                Button(
                    onClick = viewModel::guardar,
                    enabled = !estado.guardando && !estado.cargando,
                    colors = ButtonDefaults.buttonColors(containerColor = MpazAzul),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(if (estado.guardando) "Guardando…" else "Guardar cambios")
                }
            }
        }
    }
}

@Composable
private fun Interruptor(texto: String, activo: Boolean, onCambio: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(texto, color = MpazTexto, modifier = Modifier.weight(1f))
        Switch(checked = activo, onCheckedChange = onCambio)
    }
}
