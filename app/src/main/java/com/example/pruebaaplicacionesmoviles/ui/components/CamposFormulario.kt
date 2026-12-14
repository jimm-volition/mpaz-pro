package com.example.pruebaaplicacionesmoviles.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Campo de texto con ícono, error visual (borde rojo, ícono y mensaje)
 * y, si es contraseña, botón para mostrar u ocultar.
 */
@Composable
fun CampoFormulario(
    valor: String,
    etiqueta: String,
    error: String?,
    icono: ImageVector,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    esClave: Boolean = false,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    habilitado: Boolean = true
) {
    var claveVisible by remember { mutableStateOf(false) }
    val hayError = !error.isNullOrEmpty()

    OutlinedTextField(
        value = valor,
        onValueChange = onChange,
        label = { Text(etiqueta) },
        singleLine = true,
        enabled = habilitado,
        leadingIcon = { Icon(icono, contentDescription = null) },
        isError = hayError,
        supportingText = { if (hayError) Text(error!!) },
        trailingIcon = {
            when {
                esClave -> IconButton(onClick = { claveVisible = !claveVisible }) {
                    Icon(
                        if (claveVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (claveVisible) "Ocultar contraseña" else "Mostrar contraseña",
                        tint = if (hayError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                hayError -> Icon(
                    Icons.Filled.Error,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        visualTransformation = if (esClave && !claveVisible) PasswordVisualTransformation()
        else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalizacion,
            keyboardType = if (esClave) KeyboardType.Password else KeyboardType.Text
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** Lista de preguntas de seguridad con selección única y error visual. */
@Composable
fun SelectorPregunta(
    preguntas: List<String>,
    seleccionada: String?,
    error: String?,
    onSeleccionar: (String) -> Unit
) {
    Column {
        preguntas.forEach { pregunta ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeleccionar(pregunta) }
            ) {
                RadioButton(
                    selected = seleccionada == pregunta,
                    onClick = { onSeleccionar(pregunta) }
                )
                Text(pregunta, style = MaterialTheme.typography.bodyMedium)
            }
        }
        AnimatedVisibility(visible = !error.isNullOrEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(4.dp))
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Tarjeta de aviso (éxito o error) para mostrar con AnimatedVisibility. */
@Composable
fun AvisoFormulario(texto: String, esError: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (esError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            texto,
            color = if (esError) MaterialTheme.colorScheme.onErrorContainer
            else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}
