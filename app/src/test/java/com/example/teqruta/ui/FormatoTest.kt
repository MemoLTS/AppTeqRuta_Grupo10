package com.example.teqruta.ui

import com.example.teqruta.ui.utils.Formato
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Formatos con la convención chilena: punto para miles, coma para decimales.
class FormatoTest {

    @Test fun `clp usa punto como separador de miles`() {
        assertEquals("$0", Formato.clp(0))
        assertEquals("$950", Formato.clp(950))
        assertEquals("$1.000", Formato.clp(1_000))
        assertEquals("$20.000", Formato.clp(20_000))
        assertEquals("$1.234.567", Formato.clp(1_234_567))
    }

    @Test fun `km usa coma decimal con al menos un decimal`() {
        assertEquals("112,0 km", Formato.km(112.0))
        assertEquals("8,5 km", Formato.km(8.5))
        assertEquals("12,35 km", Formato.km(12.35))
    }

    @Test fun `kg usa coma decimal y agrupa los miles`() {
        assertEquals("100 kg", Formato.kg(100.0))
        assertEquals("12,5 kg", Formato.kg(12.5))
        assertEquals("1.500 kg", Formato.kg(1500.0))
    }

    @Test fun `km agrupa los miles`() {
        assertEquals("1.250,0 km", Formato.km(1250.0))
    }

    @Test fun `clpPorKm muestra un decimal`() {
        assertEquals("$130,0/km", Formato.clpPorKm(130.0))
        assertEquals("$99,5/km", Formato.clpPorKm(99.5))
    }

    @Test fun `porcentaje lleva signo y coma decimal`() {
        assertEquals("+12,3 %", Formato.porcentaje(12.34))
        assertEquals("+0,0 %", Formato.porcentaje(0.0))
        assertTrue(Formato.porcentaje(-5.0).let { it.endsWith("5,0 %") && it.startsWith("-") })
    }

    @Test fun `fechaHora y hora tienen el formato esperado`() {
        assertTrue(Formato.fechaHora(1_700_000_000_000).matches(Regex("""\d{2}/\d{2}/\d{4} \d{2}:\d{2}""")))
        assertTrue(Formato.hora(1_700_000_000_000).matches(Regex("""\d{2}:\d{2}""")))
    }

    @Test fun `la fecha completa termina con la hora`() {
        val ms = 1_700_000_000_000
        assertTrue(Formato.fechaHora(ms).endsWith(Formato.hora(ms)))
    }
}
