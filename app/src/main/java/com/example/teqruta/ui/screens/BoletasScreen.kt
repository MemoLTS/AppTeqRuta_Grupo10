package com.example.teqruta.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.teqruta.model.Usuario
import com.example.teqruta.ui.components.MensajeCentrado
import com.example.teqruta.ui.utils.Formato
import com.example.teqruta.viewmodel.CotizadorViewModel

// Boletas guardadas en la base: jefes, gerencia y admin ven todas; los demás perfiles, solo las que emitieron.
@Composable
fun BoletasScreen(viewModel: CotizadorViewModel, usuario: Usuario, modifier: Modifier = Modifier) {
    val todas by viewModel.boletas.collectAsState()
    val visibles = viewModel.boletasVisibles(usuario).sortedByDescending { it.id }
    if (todas.isEmpty() || visibles.isEmpty()) {
        MensajeCentrado("Aún no hay boletas emitidas. Genera una desde el cotizador.", modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(visibles, key = { it.id }) { b ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${b.numero} · ${Formato.fechaHora(b.emitidaMs)}", style = MaterialTheme.typography.titleMedium)
                    Text("${b.patente} · ${b.vehiculoDescripcion}", style = MaterialTheme.typography.bodyMedium)
                    Text("Conductor: ${b.conductorNombre ?: "sin asignar"} · Emitida por ${b.emisorNombre}", style = MaterialTheme.typography.bodySmall)
                    Text("${Formato.km(b.kilometros)} · ${Formato.kg(b.pesoKg)}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Total ${Formato.clp(b.totalClp)} (pago conductor ${Formato.clp(b.pagoConductorClp)})",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
