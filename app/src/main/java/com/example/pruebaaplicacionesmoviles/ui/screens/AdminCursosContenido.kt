package com.example.pruebaaplicacionesmoviles.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.pruebaaplicacionesmoviles.core.network.CursoAdminRemoto
import com.example.pruebaaplicacionesmoviles.ui.components.AvisoFormulario
import com.example.pruebaaplicacionesmoviles.ui.components.CampoFormulario
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazAzul
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazBorde
import com.example.pruebaaplicacionesmoviles.ui.theme.MpazTexto
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminCursosUiState
import com.example.pruebaaplicacionesmoviles.viewmodel.AdminCursosViewModel
import kotlinx.coroutines.delay

/** Pestaña "Cursos" del panel administrador: cursos y matrículas. */
@Composable
fun AdminCursosContenido(viewModel: AdminCursosViewModel) {
    val estado by viewModel.estado.collectAsState()

    LaunchedEffect(Unit) { viewModel.cargar() }

    LaunchedEffect(estado.mensaje) {
        if (estado.mensaje != null) {
            delay(3000)
            viewModel.descartarMensajes()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (estado.cargando || estado.guardando) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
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
        }

        item {
            AnimatedVisibility(
                visible = estado.formularioVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) { FormularioCurso(estado, viewModel) }

            if (!estado.formularioVisible) {
                Button(
                    onClick = viewModel::nuevoCurso,
                    colors = ButtonDefaults.buttonColors(containerColor = MpazAzul),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) { Text("＋ Nuevo curso") }
            }
        }

        if (!estado.cargando && estado.cursos.isEmpty()) {
            item { Text("No hay cursos registrados.", color = MpazTexto) }
        }

        items(estado.cursos, key = { it.id ?: 0L }) { curso ->
            TarjetaCurso(
                curso = curso,
                estado = estado,
                viewModel = viewModel,
                modifier = Modifier.animateItem()
            )
        }

        item { Spacer(Modifier.padding(24.dp)) }
    }
}

@Composable
private fun FormularioCurso(estado: AdminCursosUiState, viewModel: AdminCursosViewModel) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Nuevo curso", fontWeight = FontWeight.Bold, color = MpazTexto)
            CampoFormulario(
                valor = estado.nombre,
                etiqueta = "Nombre (ej. 2° Básico B)",
                error = estado.errores["nombre"],
                icono = Icons.Filled.School,
                onChange = viewModel::actualizarNombre,
                capitalizacion = KeyboardCapitalization.Sentences
            )
            CampoFormulario(
                valor = estado.anio,
                etiqueta = "Año escolar",
                error = estado.errores["anio"],
                icono = Icons.Filled.CalendarMonth,
                onChange = viewModel::actualizarAnio
            )
            Text("Docente a cargo", fontWeight = FontWeight.SemiBold, color = MpazTexto)
            if (estado.docentes.isEmpty()) {
                Text("No hay docentes activos. Créalos en la pestaña Usuarios.", color = MpazTexto)
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                estado.docentes.forEach { docente ->
                    FilterChip(
                        selected = estado.docenteId == docente.id,
                        onClick = { viewModel.elegirDocente(docente.id) },
                        label = { Text(docente.codigoUsuario) }
                    )
                }
            }
            estado.errores["docente"]?.let { ErrorEnLinea(it) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = viewModel::cerrarFormulario, enabled = !estado.guardando) {
                    Text("Cancelar")
                }
                Button(
                    onClick = viewModel::crearCurso,
                    enabled = !estado.guardando,
                    colors = ButtonDefaults.buttonColors(containerColor = MpazAzul)
                ) { Text("Crear curso") }
            }
        }
    }
}

@Composable
private fun TarjetaCurso(
    curso: CursoAdminRemoto,
    estado: AdminCursosUiState,
    viewModel: AdminCursosViewModel,
    modifier: Modifier = Modifier
) {
    val abierto = estado.cursoAbierto == curso.id
    val giro by animateFloatAsState(if (abierto) 180f else 0f, label = "flechaCurso")

    Card(
        colors = CardDefaults.cardColors(containerColor = if (curso.activo) Color.White else MpazBorde),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().animateContentSize()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { curso.id?.let(viewModel::alternarCurso) }
            ) {
                Icon(Icons.Filled.School, contentDescription = null, tint = MpazAzul)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${curso.nombre} · ${curso.anioEscolar}",
                        fontWeight = FontWeight.Bold,
                        color = MpazTexto
                    )
                    Text(
                        "Docente: ${estado.nombreDe(curso.docenteId)}" + if (curso.activo) "" else " · inactivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MpazTexto
                    )
                }
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = if (abierto) "Cerrar curso" else "Ver matrículas",
                    modifier = Modifier.rotate(giro)
                )
            }

            if (abierto) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                DetalleMatriculas(estado, viewModel)
            }
        }
    }
}

@Composable
private fun DetalleMatriculas(estado: AdminCursosUiState, viewModel: AdminCursosViewModel) {
    Text("Matriculados (${estado.matriculas.count { it.activo }})", fontWeight = FontWeight.SemiBold, color = MpazTexto)
    if (estado.matriculas.isEmpty()) {
        Text("Aún no hay estudiantes en este curso.", color = MpazTexto)
    }
    estado.matriculas.forEach { matricula ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                estado.nombreDe(matricula.estudianteId) + if (matricula.activo) "" else " · inactiva",
                color = MpazTexto,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = matricula.activo,
                onCheckedChange = { viewModel.cambiarMatricula(matricula) },
                enabled = !estado.guardando
            )
        }
    }

    Text(
        "Matricular estudiante",
        fontWeight = FontWeight.SemiBold,
        color = MpazTexto,
        modifier = Modifier.padding(top = 8.dp)
    )
    if (estado.estudiantesDisponibles.isEmpty()) {
        Text("Todos los estudiantes activos ya están en este curso.", color = MpazTexto)
    } else {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            estado.estudiantesDisponibles.forEach { estudiante ->
                FilterChip(
                    selected = estado.estudianteElegido == estudiante.id,
                    onClick = { viewModel.elegirEstudiante(estudiante.id) },
                    label = { Text(estudiante.codigoUsuario) }
                )
            }
        }
        Button(
            onClick = viewModel::matricular,
            enabled = !estado.guardando && estado.estudianteElegido != null,
            colors = ButtonDefaults.buttonColors(containerColor = MpazAzul)
        ) { Text("Matricular") }
    }
}

@Composable
private fun ErrorEnLinea(texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(4.dp))
        Text(texto, color = MaterialTheme.colorScheme.error)
    }
}
