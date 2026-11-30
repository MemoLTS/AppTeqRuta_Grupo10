package com.example.teqruta.viewmodel

import com.example.teqruta.data.DatosIniciales
import com.example.teqruta.data.PersistenciaEnMemoria
import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.HashContrasena
import com.example.teqruta.model.Rol
import com.example.teqruta.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Sesión (login/cierre) y gestión de usuarios, con los 7 usuarios de ejemplo de la app.
class UsuarioViewModelTest {

    @get:Rule val principal = ReglaDispatcherPrincipal()

    private val persistencia = PersistenciaEnMemoria(usuarios = DatosIniciales.usuarios())
    private val repo = RepositorioDatos(persistencia)
    private val vm = UsuarioViewModel(repo)

    private fun usuario(id: Int) = repo.usuarios.value.first { it.id == id }
    private val admin get() = usuario(1)
    private val jefe1 get() = usuario(2)
    private val tecnico1 get() = usuario(4)

    private fun login(correo: String, clave: String): Boolean {
        vm.onLoginCorreoChange(correo)
        vm.onLoginClaveChange(clave)
        return vm.iniciarSesion()
    }

    // ---------- Login ----------

    @Test fun `sin sesion al comenzar`() = assertNull(vm.usuarioActual.value)

    @Test fun `login correcto inicia la sesion`() {
        assertTrue(login("admin@teqruta.cl", "Admin123"))
        assertEquals(1, vm.usuarioActual.value?.id)
    }

    @Test fun `el correo no distingue mayusculas ni espacios en los bordes`() {
        assertTrue(login("  ADMIN@TeqRuta.cl ", "Admin123"))
    }

    @Test fun `la contrasena si distingue mayusculas`() {
        assertFalse(login("admin@teqruta.cl", "admin123"))
        assertNull(vm.usuarioActual.value)
    }

    @Test fun `clave incorrecta da el mensaje generico`() {
        assertFalse(login("admin@teqruta.cl", "mala"))
        assertEquals("Correo o contraseña incorrectos", vm.login.value.errorGeneral)
    }

    @Test fun `correo inexistente da el mismo mensaje que clave incorrecta`() {
        assertFalse(login("nadie@teqruta.cl", "Admin123"))
        assertEquals("Correo o contraseña incorrectos", vm.login.value.errorGeneral)
    }

    @Test fun `correo vacio o invalido marca el error del campo`() {
        assertFalse(login("", "Admin123"))
        assertNotNull(vm.login.value.errorCorreo)
        assertFalse(login("sin-arroba", "Admin123"))
        assertNotNull(vm.login.value.errorCorreo)
    }

    @Test fun `clave vacia marca el error de la clave`() {
        assertFalse(login("admin@teqruta.cl", ""))
        assertEquals("La contraseña es obligatoria", vm.login.value.errorClave)
    }

    @Test fun `una cuenta desactivada no puede entrar`() {
        repo.guardarUsuario(tecnico1.copy(activo = false))
        assertFalse(login("tecnico1@teqruta.cl", "Tecnico123"))
        assertTrue(vm.login.value.errorGeneral!!.contains("desactivada"))
        assertNull(vm.usuarioActual.value)
    }

    @Test fun `un usuario sin credenciales (llegado del servidor) no puede entrar ni rompe el login`() {
        repo.guardarUsuario(Usuario(20, "Remoto", "remoto@teqruta.cl", Rol.JEFE_SERVICIO, true, salt = "", hashClave = ""))
        assertFalse(login("remoto@teqruta.cl", "cualquiera"))
        assertEquals("Correo o contraseña incorrectos", vm.login.value.errorGeneral)
    }

    @Test fun `escribir en el formulario limpia los errores`() {
        login("admin@teqruta.cl", "mala")
        vm.onLoginClaveChange("otra")
        assertNull(vm.login.value.errorGeneral)
        vm.onLoginCorreoChange("x@y.cl")
        assertNull(vm.login.value.errorCorreo)
    }

    @Test fun `un login exitoso limpia el formulario`() {
        login("admin@teqruta.cl", "Admin123")
        assertEquals("", vm.login.value.clave)
        assertEquals("", vm.login.value.correo)
    }

    @Test fun `cerrar sesion deja todo vacio`() {
        login("admin@teqruta.cl", "Admin123")
        vm.nuevoUsuario(admin)
        vm.onNombreChange("Algo")
        vm.cerrarSesion()
        assertNull(vm.usuarioActual.value)
        assertEquals("", vm.form.value.nombre)
    }

    @Test fun `si se desactiva al usuario con sesion la sesion se cierra sola`() {
        login("tecnico1@teqruta.cl", "Tecnico123")
        repo.guardarUsuario(tecnico1.copy(activo = false))
        assertNull(vm.usuarioActual.value)
    }

    @Test fun `si cambia el rol del usuario con sesion la sesion lo refleja`() {
        login("jefe1@teqruta.cl", "Jefe1234")
        repo.guardarUsuario(jefe1.copy(rol = Rol.GERENCIA_FINANZAS))
        assertEquals(Rol.GERENCIA_FINANZAS, vm.usuarioActual.value?.rol)
    }

    // ---------- Permisos de gestión ----------

    @Test fun `administrador jefe y gerencia abren el formulario de usuario pero no tecnicos ni conductores`() {
        val gerencia = usuario(7)
        val conductor = usuario(8)
        assertTrue(vm.nuevoUsuario(admin))
        assertTrue(vm.nuevoUsuario(jefe1))
        assertTrue(vm.nuevoUsuario(gerencia))
        assertFalse(vm.nuevoUsuario(tecnico1))
        assertFalse(vm.nuevoUsuario(conductor))
        assertFalse(vm.editarUsuario(tecnico1, 5))
    }

    @Test fun `un jefe registra un conductor`() {
        vm.nuevoUsuario(jefe1)
        llenar("Conductor Tres", "conductor3@teqruta.cl", "Clave1234", Rol.CONDUCTOR, jefe = 2)
        assertTrue(vm.validarFormulario())
        assertTrue(vm.guardarUsuario(jefe1))
        assertEquals(Rol.CONDUCTOR, repo.usuarios.value.first { it.correo == "conductor3@teqruta.cl" }.rol)
    }

    @Test fun `solo un administrador registra o edita administradores`() {
        vm.nuevoUsuario(jefe1)
        llenar("Otro Admin", "admin2@teqruta.cl", "Clave1234", Rol.ADMINISTRADOR)
        assertFalse(vm.guardarUsuario(jefe1))
        assertNotNull(vm.form.value.errores["rol"])
        assertNull(repo.usuarios.value.firstOrNull { it.correo == "admin2@teqruta.cl" })
        assertFalse(vm.editarUsuario(jefe1, 1))
        assertTrue(vm.editarUsuario(admin, 1))
    }

    @Test fun `editar un usuario inexistente falla`() = assertFalse(vm.editarUsuario(admin, 999))

    @Test fun `editar carga los datos del usuario sin su clave`() {
        assertTrue(vm.editarUsuario(admin, 4))
        val f = vm.form.value
        assertEquals(4, f.editandoId)
        assertEquals("Tecnico Uno", f.nombre)
        assertEquals(Rol.TECNICO, f.rol)
        assertEquals(2, f.jefeId)
        assertEquals("", f.clave)
    }

    @Test fun `guardar sin permiso no cambia nada`() {
        vm.nuevoUsuario(admin)
        llenar("Nuevo", "nuevo@teqruta.cl", "Clave1234", Rol.JEFE_SERVICIO)
        assertFalse(vm.guardarUsuario(tecnico1))
        assertEquals(9, repo.usuarios.value.size)
    }

    // ---------- Validación del formulario ----------

    private fun llenar(nombre: String, correo: String, clave: String, rol: Rol?, jefe: Int? = null) {
        vm.onNombreChange(nombre); vm.onCorreoChange(correo); vm.onClaveChange(clave)
        rol?.let { vm.onRolChange(it) }
        jefe?.let { vm.onJefeChange(it) }
    }

    @Test fun `formulario vacio tiene errores en nombre, correo, clave y rol`() {
        vm.nuevoUsuario(admin)
        assertFalse(vm.validarFormulario())
        assertEquals(setOf("nombre", "correo", "clave", "rol"), vm.form.value.errores.keys)
    }

    @Test fun `formulario correcto de jefe valida`() {
        vm.nuevoUsuario(admin)
        llenar("Jefe Tres", "jefe3@teqruta.cl", "Jefe12345", Rol.JEFE_SERVICIO)
        assertTrue(vm.validarFormulario())
    }

    @Test fun `correo repetido se rechaza sin distinguir mayusculas`() {
        vm.nuevoUsuario(admin)
        llenar("Otro", "ADMIN@teqruta.cl", "Clave1234", Rol.JEFE_SERVICIO)
        assertFalse(vm.validarFormulario())
        assertTrue(vm.form.value.errores["correo"]!!.contains("Ya existe"))
    }

    @Test fun `al editar, conservar el propio correo no cuenta como repetido`() {
        vm.editarUsuario(admin, 4)
        assertTrue(vm.validarFormulario())
    }

    @Test fun `un tecnico exige un jefe de servicio`() {
        vm.nuevoUsuario(admin)
        llenar("Tec Nuevo", "tec9@teqruta.cl", "Clave1234", Rol.TECNICO)
        assertFalse(vm.validarFormulario())
        assertNotNull(vm.form.value.errores["jefe"])
    }

    @Test fun `el jefe de un tecnico no puede ser un tecnico ni un administrador`() {
        vm.nuevoUsuario(admin)
        llenar("Tec Nuevo", "tec9@teqruta.cl", "Clave1234", Rol.TECNICO, jefe = 5)
        assertFalse(vm.validarFormulario())
        vm.onJefeChange(1)
        assertFalse(vm.validarFormulario())
        vm.onJefeChange(3)
        assertTrue(vm.validarFormulario())
    }

    @Test fun `el jefe de un tecnico no puede estar desactivado`() {
        repo.guardarUsuario(usuario(3).copy(activo = false))
        vm.nuevoUsuario(admin)
        llenar("Tec Nuevo", "tec9@teqruta.cl", "Clave1234", Rol.TECNICO, jefe = 3)
        assertFalse(vm.validarFormulario())
    }

    @Test fun `un jefe con tecnicos a cargo no puede cambiar de rol`() {
        vm.editarUsuario(admin, 2)
        vm.onRolChange(Rol.GERENCIA_FINANZAS)
        assertFalse(vm.validarFormulario())
        assertTrue(vm.form.value.errores["rol"]!!.contains("Reasigna"))
    }

    @Test fun `un jefe con tecnicos a cargo no puede desactivarse`() {
        vm.editarUsuario(admin, 2)
        vm.onActivoChange(false)
        assertFalse(vm.validarFormulario())
    }

    @Test fun `un jefe sin tecnicos a cargo si puede desactivarse`() {
        repo.guardarUsuario(usuario(4).copy(jefeId = 3))
        repo.guardarUsuario(usuario(5).copy(jefeId = 3))
        vm.editarUsuario(admin, 2)
        vm.onActivoChange(false)
        assertTrue(vm.validarFormulario())
    }

    @Test fun `la clave es obligatoria al crear y opcional al editar`() {
        vm.nuevoUsuario(admin)
        llenar("Jefe Tres", "jefe3@teqruta.cl", "", Rol.JEFE_SERVICIO)
        assertFalse(vm.validarFormulario())
        vm.editarUsuario(admin, 3)
        assertTrue(vm.validarFormulario())
    }

    @Test fun `una clave debil se rechaza`() {
        vm.nuevoUsuario(admin)
        llenar("Jefe Tres", "jefe3@teqruta.cl", "123", Rol.JEFE_SERVICIO)
        assertFalse(vm.validarFormulario())
        assertNotNull(vm.form.value.errores["clave"])
    }

    @Test fun `cambiar un campo borra solo su error`() {
        vm.nuevoUsuario(admin)
        vm.validarFormulario()
        vm.onNombreChange("Ana")
        assertFalse("nombre" in vm.form.value.errores)
        assertTrue("correo" in vm.form.value.errores)
    }

    // ---------- Guardar ----------

    @Test fun `crear un usuario lo guarda con la clave hasheada y el correo en minusculas`() {
        vm.nuevoUsuario(admin)
        llenar("  Jefe Tres ", " JEFE3@TeqRuta.cl ", "Jefe12345", Rol.JEFE_SERVICIO)
        assertTrue(vm.validarFormulario())
        assertTrue(vm.guardarUsuario(admin))
        val nuevo = repo.usuarios.value.first { it.correo == "jefe3@teqruta.cl" }
        assertEquals("Jefe Tres", nuevo.nombre)
        assertTrue(nuevo.activo)
        assertTrue(HashContrasena.verificar("Jefe12345", nuevo.salt, nuevo.hashClave))
        assertNull(nuevo.jefeId)
        assertEquals(10, repo.usuarios.value.size)
    }

    @Test fun `el nuevo usuario puede iniciar sesion`() {
        vm.nuevoUsuario(admin)
        llenar("Jefe Tres", "jefe3@teqruta.cl", "Jefe12345", Rol.JEFE_SERVICIO)
        vm.guardarUsuario(admin)
        assertTrue(login("jefe3@teqruta.cl", "Jefe12345"))
    }

    @Test fun `un tecnico nuevo queda con su jefe`() {
        vm.nuevoUsuario(admin)
        llenar("Tec Nuevo", "tec9@teqruta.cl", "Clave1234", Rol.TECNICO, jefe = 3)
        vm.guardarUsuario(admin)
        assertEquals(3, repo.usuarios.value.first { it.correo == "tec9@teqruta.cl" }.jefeId)
    }

    @Test fun `guardar deja el formulario vacio`() {
        vm.nuevoUsuario(admin)
        llenar("Jefe Tres", "jefe3@teqruta.cl", "Jefe12345", Rol.JEFE_SERVICIO)
        vm.guardarUsuario(admin)
        assertNull(vm.form.value.editandoId)
        assertEquals("", vm.form.value.nombre)
    }

    @Test fun `editar sin escribir clave conserva la anterior`() {
        val antes = usuario(5)
        vm.editarUsuario(admin, 5)
        vm.onNombreChange("Tecnico Dos Renombrado")
        vm.guardarUsuario(admin)
        val despues = usuario(5)
        assertEquals("Tecnico Dos Renombrado", despues.nombre)
        assertEquals(antes.salt, despues.salt)
        assertEquals(antes.hashClave, despues.hashClave)
    }

    @Test fun `editar escribiendo una clave nueva la reemplaza`() {
        vm.editarUsuario(admin, 5)
        vm.onClaveChange("NuevaClave99")
        vm.guardarUsuario(admin)
        val u = usuario(5)
        assertTrue(HashContrasena.verificar("NuevaClave99", u.salt, u.hashClave))
        assertFalse(HashContrasena.verificar("Tecnico123", u.salt, u.hashClave))
    }

    @Test fun `un tecnico que pasa a ser gerencia pierde su jefe`() {
        vm.editarUsuario(admin, 6)
        vm.onRolChange(Rol.GERENCIA_FINANZAS)
        assertTrue(vm.validarFormulario())
        vm.guardarUsuario(admin)
        assertNull(usuario(6).jefeId)
    }

    @Test fun `el administrador no puede cambiar su propio rol ni desactivarse`() {
        vm.editarUsuario(admin, 1)
        vm.onRolChange(Rol.TECNICO)
        vm.onActivoChange(false)
        vm.guardarUsuario(admin)
        assertEquals(Rol.ADMINISTRADOR, usuario(1).rol)
        assertTrue(usuario(1).activo)
    }

    @Test fun `el administrador puede desactivar a otro usuario`() {
        vm.editarUsuario(admin, 7)
        vm.onActivoChange(false)
        vm.guardarUsuario(admin)
        assertFalse(usuario(7).activo)
    }
}
