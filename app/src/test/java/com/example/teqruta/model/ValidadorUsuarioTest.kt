package com.example.teqruta.model

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidadorUsuarioTest {

    @Test
    fun `el nombre es obligatorio solo letras y de al menos 3 caracteres`() {
        assertNull(ValidadorUsuario.validarNombre("Ana Pérez"))
        assertNotNull(ValidadorUsuario.validarNombre(""))
        assertNotNull(ValidadorUsuario.validarNombre("  "))
        assertNotNull(ValidadorUsuario.validarNombre("Al"))
        assertNotNull(ValidadorUsuario.validarNombre("Ana123"))
    }

    @Test
    fun `el correo debe tener formato valido`() {
        assertNull(ValidadorUsuario.validarCorreo("tecnico1@teqruta.cl"))
        assertNull(ValidadorUsuario.validarCorreo("  jefe.uno+x@teqruta.cl "))
        assertNotNull(ValidadorUsuario.validarCorreo(""))
        assertNotNull(ValidadorUsuario.validarCorreo("sin-arroba.cl"))
        assertNotNull(ValidadorUsuario.validarCorreo("a@b"))
        assertNotNull(ValidadorUsuario.validarCorreo("a@@b.cl"))
    }

    @Test
    fun `la clave exige 8 caracteres con letras y numeros`() {
        assertNull(ValidadorUsuario.validarClave("Tecnico123", obligatoria = true))
        assertNotNull(ValidadorUsuario.validarClave("Ab1", obligatoria = true))
        assertNotNull(ValidadorUsuario.validarClave("sololetras", obligatoria = true))
        assertNotNull(ValidadorUsuario.validarClave("12345678", obligatoria = true))
    }

    @Test
    fun `al editar un usuario la clave vacia significa no cambiarla`() {
        assertNull(ValidadorUsuario.validarClave("", obligatoria = false))
        assertNotNull(ValidadorUsuario.validarClave("", obligatoria = true))
        assertNotNull(ValidadorUsuario.validarClave("corta1", obligatoria = false))
    }

    @Test
    fun `el rol es obligatorio`() {
        assertNotNull(ValidadorUsuario.validarRol(null))
        assertNull(ValidadorUsuario.validarRol(Rol.TECNICO))
    }
}
