package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HashContrasenaTest {

    @Test
    fun `una clave correcta se verifica`() {
        val salt = HashContrasena.generarSalt()
        val hash = HashContrasena.hash("Tecnico123", salt)
        assertTrue(HashContrasena.verificar("Tecnico123", salt, hash))
    }

    @Test
    fun `una clave incorrecta no se verifica`() {
        val salt = HashContrasena.generarSalt()
        val hash = HashContrasena.hash("Tecnico123", salt)
        assertFalse(HashContrasena.verificar("tecnico123", salt, hash))
    }

    @Test
    fun `un usuario sin clave guardada nunca se verifica y no lanza excepcion`() {
        assertFalse(HashContrasena.verificar("Tecnico123", "", ""))
        assertFalse(HashContrasena.verificar("", "", ""))
        assertFalse(HashContrasena.verificar("Tecnico123", HashContrasena.generarSalt(), ""))
        assertFalse(HashContrasena.verificar("Tecnico123", "", "abc"))
    }

    @Test
    fun `el hash no contiene la clave`() {
        val hash = HashContrasena.hash("Tecnico123", HashContrasena.generarSalt())
        assertFalse(hash.contains("Tecnico123"))
        // SHA-256 = 32 bytes = 64 caracteres hexadecimales
        assertEquals(64, hash.length)
    }

    @Test
    fun `la misma clave con sales distintas da hashes distintos`() {
        val a = HashContrasena.hash("Tecnico123", HashContrasena.generarSalt())
        val b = HashContrasena.hash("Tecnico123", HashContrasena.generarSalt())
        assertNotEquals(a, b)
    }

    @Test
    fun `con la misma sal el hash es siempre el mismo`() {
        assertEquals(HashContrasena.hash("Clave1234", "abc"), HashContrasena.hash("Clave1234", "abc"))
    }

    @Test
    fun `las sales son aleatorias y de 32 caracteres`() {
        val a = HashContrasena.generarSalt()
        assertEquals(32, a.length)
        assertNotEquals(a, HashContrasena.generarSalt())
    }
}
