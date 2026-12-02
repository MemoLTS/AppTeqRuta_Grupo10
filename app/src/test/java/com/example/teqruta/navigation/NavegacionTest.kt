package com.example.teqruta.navigation

import com.example.teqruta.ui.utils.TipoPantalla
import com.example.teqruta.ui.utils.toTipoPantalla
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavegacionTest {

    private val pantallas = listOf(
        Screen.Login, Screen.Home, Screen.TrasladoNuevo, Screen.TrasladoFinalizar, Screen.Traslados,
        Screen.Reportes, Screen.Cotizador, Screen.Boletas, Screen.Catalogos, Screen.Usuarios, Screen.UsuarioForm
    )

    @Test fun `las rutas son unicas y no vacias`() {
        assertTrue(pantallas.all { it.route.isNotBlank() })
        assertEquals(pantallas.size, pantallas.map { it.route }.toSet().size)
    }

    @Test fun `las rutas no llevan espacios`() {
        assertTrue(pantallas.none { it.route.contains(' ') })
    }

    @Test fun `login y home tienen sus rutas conocidas`() {
        assertEquals("login_page", Screen.Login.route)
        assertEquals("home_page", Screen.Home.route)
    }

    @Test fun `NavigateTo tiene valores por defecto sin opciones`() {
        val e = NavigationEvent.NavigateTo(Screen.Home)
        assertNull(e.popUpToRoute)
        assertEquals(false, e.inclusive)
        assertEquals(false, e.singleTop)
    }

    @Test fun `dos eventos con los mismos datos son iguales`() {
        assertEquals(NavigationEvent.NavigateTo(Screen.Home, Screen.Login, true), NavigationEvent.NavigateTo(Screen.Home, Screen.Login, true))
        assertNotEquals(NavigationEvent.NavigateTo(Screen.Home), NavigationEvent.NavigateTo(Screen.Traslados))
        assertNotEquals(NavigationEvent.PopBackStack, NavigationEvent.NavigateUp)
    }

    @Test fun `el ancho de ventana se convierte al tipo de pantalla`() {
        assertEquals(TipoPantalla.COMPACTA, WindowWidthSizeClass.Compact.toTipoPantalla())
        assertEquals(TipoPantalla.MEDIANA, WindowWidthSizeClass.Medium.toTipoPantalla())
        assertEquals(TipoPantalla.EXPANDIDA, WindowWidthSizeClass.Expanded.toTipoPantalla())
    }
}
