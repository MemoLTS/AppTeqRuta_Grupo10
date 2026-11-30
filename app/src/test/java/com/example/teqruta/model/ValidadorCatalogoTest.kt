package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorCatalogoTest {

    @Test
    fun `acepta patentes chilenas en formato nuevo y antiguo`() {
        assertNull(ValidadorCatalogo.validarPatente("BCDF12"))
        assertNull(ValidadorCatalogo.validarPatente("bc-df 12"))
        assertNull(ValidadorCatalogo.validarPatente("AB1234"))
    }

    @Test
    fun `rechaza patentes con formato invalido`() {
        assertNotNull(ValidadorCatalogo.validarPatente(""))
        assertNotNull(ValidadorCatalogo.validarPatente("ABC123"))
        // el formato nuevo no usa vocales
        assertNotNull(ValidadorCatalogo.validarPatente("ABCE12"))
        assertNotNull(ValidadorCatalogo.validarPatente("BCDF1"))
    }

    @Test
    fun `la descripcion es obligatoria y de al menos 3 caracteres`() {
        assertNull(ValidadorCatalogo.validarDescripcion("Camión liviano"))
        assertNotNull(ValidadorCatalogo.validarDescripcion(" "))
        assertNotNull(ValidadorCatalogo.validarDescripcion("ab"))
    }

    @Test
    fun `parsea decimales con coma o punto y rechaza texto`() {
        assertEquals(125.5, ValidadorCatalogo.parsearDecimal("125,5")!!, 0.0)
        assertEquals(125.5, ValidadorCatalogo.parsearDecimal(" 125.5 ")!!, 0.0)
        assertNull(ValidadorCatalogo.parsearDecimal("abc"))
    }

    @Test
    fun `el costo por km tiene un tope`() {
        assertNull(ValidadorCatalogo.validarCostoPorKm("10000"))
        assertNotNull(ValidadorCatalogo.validarCostoPorKm("10001"))
        assertNotNull(ValidadorCatalogo.validarCostoPorKm("-5"))
    }

    @Test
    fun `el combustible por km puede ser menor o igual al transporte`() {
        assertNull(ValidadorCatalogo.validarCombustibleVsTransporte("90", "150"))
        assertNull(ValidadorCatalogo.validarCombustibleVsTransporte("150", "150"))
        assertNull(ValidadorCatalogo.validarCombustibleVsTransporte("125,5", "125.5"))
    }

    @Test
    fun `el combustible por km no puede ser mayor al transporte`() {
        assertEquals(
            ValidadorCatalogo.MENSAJE_COMBUSTIBLE_MAYOR,
            ValidadorCatalogo.validarCombustibleVsTransporte("150,1", "150")
        )
        assertEquals(
            ValidadorCatalogo.MENSAJE_COMBUSTIBLE_MAYOR,
            ValidadorCatalogo.validarCombustibleVsTransporte("200", "100")
        )
    }

    @Test
    fun `la regla de costos no responde por valores que no son numeros`() {
        // esos errores los informa validarCostoPorKm en cada campo
        assertNull(ValidadorCatalogo.validarCombustibleVsTransporte("", "150"))
        assertNull(ValidadorCatalogo.validarCombustibleVsTransporte("90", "abc"))
    }

    @Test
    fun `la funcion pura de la regla incluye el caso igual`() {
        assertTrue(ValidadorCatalogo.combustibleNoSuperaTransporte(100.0, 100.0))
        assertTrue(ValidadorCatalogo.combustibleNoSuperaTransporte(99.99, 100.0))
        assertFalse(ValidadorCatalogo.combustibleNoSuperaTransporte(100.01, 100.0))
    }

    @Test
    fun `la distancia de un tramo va entre 0 y 1500 km`() {
        assertNull(ValidadorCatalogo.validarDistancia("112,5"))
        assertNotNull(ValidadorCatalogo.validarDistancia("0"))
        assertNotNull(ValidadorCatalogo.validarDistancia("1501"))
        assertNotNull(ValidadorCatalogo.validarDistancia("x"))
    }

    @Test
    fun `el peaje es un entero entre 0 y 200000`() {
        assertNull(ValidadorCatalogo.validarPeaje("0"))
        assertNull(ValidadorCatalogo.validarPeaje("3200"))
        assertNotNull(ValidadorCatalogo.validarPeaje("-1"))
        assertNotNull(ValidadorCatalogo.validarPeaje("200001"))
        assertNotNull(ValidadorCatalogo.validarPeaje("3,5"))
    }

    @Test
    fun `los datos de una ubicacion son obligatorios`() {
        assertNull(ValidadorCatalogo.validarNombreUbicacion("Bodega Sur"))
        assertNotNull(ValidadorCatalogo.validarNombreUbicacion(""))
        assertNotNull(ValidadorCatalogo.validarCiudad(" "))
        assertNull(ValidadorCatalogo.validarCiudad("Chillán"))
        assertNotNull(ValidadorCatalogo.validarDireccion("Av 1"))
        assertNull(ValidadorCatalogo.validarDireccion("Avenida 123"))
    }
}
