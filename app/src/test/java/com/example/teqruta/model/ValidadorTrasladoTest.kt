package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidadorTrasladoTest {

    @Test
    fun `el motivo de rechazo es obligatorio y de al menos 5 caracteres`() {
        assertNotNull(ValidadorTraslado.validarMotivoRechazo(""))
        assertNotNull(ValidadorTraslado.validarMotivoRechazo("    "))
        assertNotNull(ValidadorTraslado.validarMotivoRechazo("no"))
        assertNull(ValidadorTraslado.validarMotivoRechazo("Km no coinciden"))
    }

    @Test
    fun `el limite de km por traslado es 2000`() {
        assertNull(ValidadorTraslado.validarDistancia("2000"))
        assertNotNull(ValidadorTraslado.validarDistancia("2000,1"))
    }

    @Test
    fun `el gasto admite hasta 5 millones`() {
        assertNull(ValidadorTraslado.validarGasto("5000000"))
        assertNotNull(ValidadorTraslado.validarGasto("5000001"))
    }

    @Test
    fun `parsea el gasto como entero`() {
        assertEquals(15_000, ValidadorTraslado.parsearGasto(" 15000 "))
        assertNull(ValidadorTraslado.parsearGasto("15.000"))
    }
}
