package com.example.pruebaaplicacionesmoviles.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.pruebaaplicacionesmoviles.ui.components.SelectorPregunta
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzul
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzulClaro
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazFondo
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazTexto
import com.example.pruebaaplicacionesmoviles.viewmodel.CuentaViewModel
import com.example.pruebaaplicacionesmoviles.viewmodel.PREGUNTAS_SEGURIDAD

/** Registro público de estudiantes. Al terminar entrega el código creado. */
@Composable
fun RegistroScreen(
    viewModel: CuentaViewModel,
    onVolver: () -> Unit,
    onRegistrado: (codigo: String) -> Unit
) {
    val estado by viewModel.registro.collectAsState()

    LaunchedEffect(estado.registrado) {
        estado.registrado?.let {
            onRegistrado(it)
            viewModel.reiniciarRegistro()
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
            viewModel.reiniciarRegistro()
            onVolver()
        }) { Text("← Volver al inicio de sesión") }

        Card(
            colors = CardDefaults.cardColors(containerColor = MpazAzul),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "Crear cuenta de estudiante",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    "Las cuentas de docente, UTP y administrador las crea el administrador.",
                    color = MpazAzulClaro
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CampoFormulario(
                    valor = estado.codigo,
                    etiqueta = "Código de usuario (ej. EST02)",
                    error = estado.errores["codigo"],
                    icono = Icons.Filled.Badge,
                    onChange = { viewModel.registroCampo("codigo", it) },
                    capitalizacion = KeyboardCapitalization.Characters
                )
                CampoFormulario(
                    valor = estado.nombre,
                    etiqueta = "Nombre completo",
                    error = estado.errores["nombre"],
                    icono = Icons.Filled.Person,
                    onChange = { viewModel.registroCampo("nombre", it) },
                    capitalizacion = KeyboardCapitalization.Words
                )
                CampoFormulario(
                    valor = estado.clave,
                    etiqueta = "Contraseña (mínimo 8)",
                    error = estado.errores["clave"],
                    icono = Icons.Filled.Lock,
                    onChange = { viewModel.registroCampo("clave", it) },
                    esClave = true
                )
                CampoFormulario(
                    valor = estado.confirmacion,
                    etiqueta = "Repite la contraseña",
                    error = estado.errores["confirmacion"],
                    icono = Icons.Filled.Lock,
                    onChange = { viewModel.registroCampo("confirmacion", it) },
                    esClave = true
                )

                Text(
                    "Pregunta de seguridad (para recuperar tu contraseña)",
                    fontWeight = FontWeight.SemiBold,
                    color = MpazTexto,
                    modifier = Modifier.padding(top = 8.dp)
                )
                SelectorPregunta(
                    preguntas = PREGUNTAS_SEGURIDAD,
                    seleccionada = estado.pregunta,
                    error = estado.errores["pregunta"],
                    onSeleccionar = { viewModel.registroCampo("pregunta", it) }
                )
                CampoFormulario(
                    valor = estado.respuesta,
                    etiqueta = "Respuesta",
                    error = estado.errores["respuesta"],
                    icono = Icons.Filled.QuestionAnswer,
                    onChange = { viewModel.registroCampo("respuesta", it) }
                )

                AnimatedVisibility(
                    visible = estado.error != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()
                ) {
                    AvisoFormulario(estado.error.orEmpty(), esError = true)
                }

                Button(
                    onClick = viewModel::registrar,
                    enabled = !estado.enviando,
                    colors = ButtonDefaults.buttonColors(containerColor = MpazAzul),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(if (estado.enviando) "Creando cuenta…" else "Crear cuenta")
                }
            }
        }
    }
}
