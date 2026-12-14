package com.example.pruebaaplicacionesmoviles.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.pruebaaplicacionesmoviles.ui.components.AvisoFormulario
import com.example.pruebaaplicacionesmoviles.ui.components.CampoFormulario
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzul
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzulClaro
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazFondo
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazTexto
import com.example.pruebaaplicacionesmoviles.viewmodel.CuentaViewModel

/** Recuperación en 2 pasos: código de usuario → pregunta de seguridad + nueva clave. */
@Composable
fun RecuperarClaveScreen(
    viewModel: CuentaViewModel,
    onVolver: () -> Unit,
    onRecuperada: (codigo: String) -> Unit
) {
    val estado by viewModel.recuperacion.collectAsState()

    LaunchedEffect(estado.completado) {
        if (estado.completado) {
            onRecuperada(estado.codigo)
            viewModel.reiniciarRecuperacion()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MpazFondo)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = {
            if (estado.paso == 2) {
                viewModel.volverAlPasoUno()
            } else {
                viewModel.reiniciarRecuperacion()
                onVolver()
            }
        }) {
            Text(if (estado.paso == 2) "← Cambiar usuario" else "← Volver al inicio de sesión")
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MpazAzul),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "Recuperar contraseña",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text("Paso ${estado.paso} de 2", color = MpazAzulClaro)
                LinearProgressIndicator(
                    progress = { estado.paso / 2f },
                    color = Color.White,
                    trackColor = MpazAzulClaro.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = estado.paso,
                transitionSpec = {
                    val avanza = targetState > initialState
                    (slideInHorizontally { if (avanza) it else -it } + fadeIn()) togetherWith
                        (slideOutHorizontally { if (avanza) -it else it } + fadeOut())
                },
                label = "pasoRecuperacion"
            ) { paso ->
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (paso == 1) {
                        Text(
                            "Ingresa tu código de usuario para ver tu pregunta de seguridad.",
                            color = MpazTexto
                        )
                        CampoFormulario(
                            valor = estado.codigo,
                            etiqueta = "Código de usuario",
                            error = estado.errores["codigo"],
                            icono = Icons.Filled.Badge,
                            onChange = { viewModel.recuperacionCampo("codigo", it) },
                            capitalizacion = KeyboardCapitalization.Characters
                        )
                    } else {
                        Text("Usuario: ${estado.codigo}", color = MpazTexto)
                        Text(
                            estado.pregunta,
                            fontWeight = FontWeight.Bold,
                            color = MpazTexto,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        CampoFormulario(
                            valor = estado.respuesta,
                            etiqueta = "Tu respuesta",
                            error = estado.errores["respuesta"],
                            icono = Icons.Filled.QuestionAnswer,
                            onChange = { viewModel.recuperacionCampo("respuesta", it) }
                        )
                        CampoFormulario(
                            valor = estado.nuevaClave,
                            etiqueta = "Nueva contraseña (mínimo 8)",
                            error = estado.errores["nuevaClave"],
                            icono = Icons.Filled.Lock,
                            onChange = { viewModel.recuperacionCampo("nuevaClave", it) },
                            esClave = true
                        )
                        CampoFormulario(
                            valor = estado.confirmacion,
                            etiqueta = "Repite la nueva contraseña",
                            error = estado.errores["confirmacion"],
                            icono = Icons.Filled.Lock,
                            onChange = { viewModel.recuperacionCampo("confirmacion", it) },
                            esClave = true
                        )
                    }

                    AnimatedVisibility(
                        visible = estado.error != null,
                        enter = fadeIn() + slideInVertically(),
                        exit = fadeOut()
                    ) {
                        AvisoFormulario(estado.error.orEmpty(), esError = true)
                    }

                    Button(
                        onClick = if (paso == 1) viewModel::buscarPregunta else viewModel::cambiarClave,
                        enabled = !estado.enviando,
                        colors = ButtonDefaults.buttonColors(containerColor = MpazAzul),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Text(
                            when {
                                estado.enviando -> "Verificando…"
                                paso == 1 -> "Continuar"
                                else -> "Cambiar contraseña"
                            }
                        )
                    }
                }
            }
        }
    }
}
