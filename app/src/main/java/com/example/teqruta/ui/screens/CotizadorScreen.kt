package com.example.teqruta.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.teqruta.model.DocumentoBoleta
import com.example.teqruta.model.Usuario
import com.example.teqruta.ui.components.CampoFormulario
import com.example.teqruta.ui.components.SelectorDesplegable
import com.example.teqruta.ui.utils.Formato
import com.example.teqruta.viewmodel.CotizadorViewModel

// Cotiza un pedido: vehículo + kilometraje (+ peso). Los costos por km y por kg vienen del vehículo registrado.
@Composable
fun CotizadorScreen(
    viewModel: CotizadorViewModel,
    usuario: Usuario,
    onVerBoletas: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val estado by viewModel.estado.collectAsState()
    val vehiculos = viewModel.vehiculosDisponibles(usuario)
    val vehiculo = vehiculos.firstOrNull { it.id == estado.vehiculoId }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Cotizar pedido", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

        SelectorDesplegable(
            etiqueta = "Vehículo",
            opciones = vehiculos,
            seleccionada = vehiculo,
            textoDe = { "${it.patente} · ${it.descripcion}" },
            onSeleccion = { viewModel.onVehiculoChange(it.id) },
            error = estado.errores["vehiculo"]
        )
        if (vehiculo != null) {
            Text(
                "${vehiculo.tipo.etiqueta} · combustible ${Formato.clpPorKm(vehiculo.costoCombustiblePorKmClp)} · " +
                    "extra por peso ${Formato.clp(vehiculo.costoExtraPorKgClp.toInt())}/kg",
                style = MaterialTheme.typography.bodySmall
            )
        }
        CampoFormulario(
            valor = estado.kilometros,
            onValorChange = viewModel::onKilometrosChange,
            etiqueta = "Kilometraje del pedido (km)",
            iconoInicial = Icons.Default.Info,
            error = estado.errores["kilometros"],
            tipoTeclado = KeyboardType.Decimal
        )
        CampoFormulario(
            valor = estado.pesoKg,
            onValorChange = viewModel::onPesoChange,
            etiqueta = "Peso de la carga (kg, opcional)",
            iconoInicial = Icons.Default.Info,
            error = estado.errores["peso"],
            tipoTeclado = KeyboardType.Decimal
        )
        CampoFormulario(
            valor = estado.pagoConductor,
            onValorChange = viewModel::onPagoConductorChange,
            etiqueta = "Pago aparte al conductor (CLP, opcional)",
            iconoInicial = Icons.Default.Info,
            error = estado.errores["pagoConductor"],
            tipoTeclado = KeyboardType.Number
        )
        Button(onClick = { viewModel.cotizar(usuario) }, modifier = Modifier.fillMaxWidth()) {
            Text("Calcular costo")
        }

        estado.cotizacion?.let { c ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Costo del pedido", style = MaterialTheme.typography.labelLarge)
                    Text("Combustible: ${Formato.clp(c.costoCombustibleClp)}", style = MaterialTheme.typography.bodyLarge)
                    Text("Recargo por peso: ${Formato.clp(c.costoPesoClp)}", style = MaterialTheme.typography.bodyLarge)
                    Text("Subtotal del pedido: ${Formato.clp(c.subtotalClp)}", style = MaterialTheme.typography.bodyLarge)
                    Text("Pago aparte al conductor: ${Formato.clp(c.pagoConductorClp)}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Total: ${Formato.clp(c.totalClp)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (estado.boleta == null) {
                Button(onClick = { viewModel.generarBoleta(usuario) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Generar boleta de pago")
                }
            }
        }

        estado.boleta?.let { b ->
            val texto = DocumentoBoleta.texto(b)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Boleta ${b.numero} guardada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(texto, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(
                onClick = {
                    val envio = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Boleta ${b.numero}")
                        putExtra(Intent.EXTRA_TEXT, texto)
                    }
                    context.startActivity(Intent.createChooser(envio, "Compartir boleta"))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Compartir boleta") }
        }
        OutlinedButton(onClick = onVerBoletas, modifier = Modifier.fillMaxWidth()) { Text("Ver boletas emitidas") }
    }
}
