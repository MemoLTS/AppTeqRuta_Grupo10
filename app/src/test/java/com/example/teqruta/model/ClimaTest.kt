package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimaTest {
    private fun clima(codigo: Int) = Clima("Chillán", 20.0, 10.0, codigo)

    @Test
    fun `traduce los codigos del clima a texto`() {
        assertEquals("Despejado", clima(0).descripcion)
        assertEquals("Nublado", clima(3).descripcion)
        assertEquals("Lluvia", clima(63).descripcion)
        assertEquals("Nieve", clima(73).descripcion)
        assertEquals("Tormenta", clima(95).descripcion)
        assertEquals("Sin información", clima(1234).descripcion)
    }

    @Test
    fun `avisa de posibles demoras solo con mal tiempo`() {
        assertFalse(clima(0).advertencia)
        assertFalse(clima(3).advertencia)
        assertTrue(clima(45).advertencia)
        assertTrue(clima(63).advertencia)
        assertTrue(clima(95).advertencia)
    }
}
