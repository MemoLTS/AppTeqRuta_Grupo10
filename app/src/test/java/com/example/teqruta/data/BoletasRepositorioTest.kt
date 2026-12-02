package com.example.teqruta.data

import com.example.teqruta.model.Boleta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoletasRepositorioTest {
    private val base = Boleta(
        id = 0, numero = "", emitidaMs = 1L, emisorId = 2, emisorNombre = "Jefa", patente = "BCDF12",
        vehiculoDescripcion = "Camión", conductorNombre = null, kilometros = 10.0, pesoKg = 0.0,
        costoCombustibleClp = 1300, costoPesoClp = 0, subtotalClp = 1300, pagoConductorClp = 0, totalClp = 1300
    )

    @Test
    fun `emitir asigna id y numero correlativos y guarda en la base`() {
        val bd = persistenciaDePrueba()
        val repo = RepositorioDatos(bd)
        val a = repo.emitirBoleta(base)
        val b = repo.emitirBoleta(base)
        assertEquals(listOf("B-000001", "B-000002"), listOf(a.numero, b.numero))
        assertEquals(2, repo.boletas.value.size)
        assertEquals(2, bd.leerBoletas().size)
    }

    @Test
    fun `las boletas guardadas se leen al crear de nuevo el repositorio`() {
        val bd = persistenciaDePrueba()
        RepositorioDatos(bd).emitirBoleta(base)
        val repo2 = RepositorioDatos(bd)
        assertEquals(1, repo2.boletas.value.size)
        assertTrue(repo2.emitirBoleta(base).id == 2)
    }

    @Test(expected = IllegalStateException::class)
    fun `si la base rechaza la boleta no queda en memoria`() {
        val bd = persistenciaDePrueba().also { it.rechazar = { x -> x is Boleta } }
        val repo = RepositorioDatos(bd)
        try { repo.emitirBoleta(base) } finally { assertTrue(repo.boletas.value.isEmpty()) }
    }
}
