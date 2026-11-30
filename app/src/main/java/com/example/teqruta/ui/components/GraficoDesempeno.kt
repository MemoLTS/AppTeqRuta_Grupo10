package com.example.teqruta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.teqruta.model.PanelDesempeno

// Gráfico de la página principal (jefes, gerencia y administrador):
//  1) barras con los traslados por estado (desempeño) y el % de aprobación
//  2) barra apilada con los vehículos disponibles, en uso e inactivos
// Se dibuja con Canvas para no depender de librerías externas.
@Composable
fun GraficoDesempeno(panel: PanelDesempeno, modifier: Modifier = Modifier) {
    val colorEnCurso = MaterialTheme.colorScheme.secondary
    val colorPorValidar = MaterialTheme.colorScheme.outline
    val colorValidado = MaterialTheme.colorScheme.primary
    val colorRechazado = MaterialTheme.colorScheme.error
    val colorDisponible = MaterialTheme.colorScheme.primary
    val colorEnUso = MaterialTheme.colorScheme.tertiary
    val colorInactivo = MaterialTheme.colorScheme.outline

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Desempeño de traslados", style = MaterialTheme.typography.titleMedium)
            val barras = listOf(
                Triple("En curso", panel.enCurso, colorEnCurso),
                Triple("Por validar", panel.porValidar, colorPorValidar),
                Triple("Validados", panel.validados, colorValidado),
                Triple("Rechazados", panel.rechazados, colorRechazado)
            )
            BarrasVerticales(barras)
            Text(
                text = panel.aprobacionPorcentaje?.let { "Aprobación de traslados resueltos: $it %" }
                    ?: "Aún no hay traslados resueltos",
                style = MaterialTheme.typography.bodyMedium
            )

            Text("Vehículos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            val segmentos = listOf(
                Triple("Disponibles", panel.vehiculosDisponibles, colorDisponible),
                Triple("En uso", panel.vehiculosEnUso, colorEnUso),
                Triple("Inactivos", panel.vehiculosInactivos, colorInactivo)
            )
            BarraApilada(segmentos)
            Text(
                "${panel.vehiculosDisponibles} de ${panel.totalVehiculos} vehículos disponibles",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun BarrasVerticales(barras: List<Triple<String, Int, Color>>) {
    val maximo = (barras.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        barras.forEach { (nombre, valor, color) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(valor.toString(), style = MaterialTheme.typography.labelLarge)
                Canvas(modifier = Modifier.fillMaxWidth(0.5f).height(100.dp)) {
                    val alto = size.height * valor / maximo
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, size.height - alto),
                        size = Size(size.width, alto.coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                Text(nombre, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BarraApilada(segmentos: List<Triple<String, Int, Color>>) {
    val total = segmentos.sumOf { it.second }
    Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
        if (total == 0) {
            drawRoundRect(Color.LightGray, size = size, cornerRadius = CornerRadius(8f, 8f))
        } else {
            var x = 0f
            segmentos.forEach { (_, valor, color) ->
                val ancho = size.width * valor / total
                if (ancho > 0f) drawRect(color, topLeft = Offset(x, 0f), size = Size(ancho, size.height))
                x += ancho
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        segmentos.forEach { (nombre, valor, _) ->
            Text("$nombre: $valor", style = MaterialTheme.typography.labelMedium)
        }
    }
}
