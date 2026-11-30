package com.example.teqruta.viewmodel

import com.example.teqruta.navigation.NavigationEvent
import com.example.teqruta.navigation.Screen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule val principal = ReglaDispatcherPrincipal()

    // El flujo no guarda eventos: hay que estar escuchando antes de pedir la navegación.
    private fun kotlinx.coroutines.test.TestScope.escuchar(vm: MainViewModel, destino: MutableList<NavigationEvent>): Job =
        launch(UnconfinedTestDispatcher(testScheduler)) { vm.navigationEvents.toList(destino) }

    @Test fun `navigateTo emite el evento con sus opciones`() = runTest {
        val vm = MainViewModel()
        val eventos = mutableListOf<NavigationEvent>()
        val job = escuchar(vm, eventos)
        vm.navigateTo(Screen.Home, popUpToRoute = Screen.Login, inclusive = true, singleTop = true)
        assertEquals(
            listOf<NavigationEvent>(NavigationEvent.NavigateTo(Screen.Home, Screen.Login, inclusive = true, singleTop = true)),
            eventos
        )
        job.cancel()
    }

    @Test fun `navigateTo sin opciones usa los valores por defecto`() = runTest {
        val vm = MainViewModel()
        val eventos = mutableListOf<NavigationEvent>()
        val job = escuchar(vm, eventos)
        vm.navigateTo(Screen.Traslados)
        assertEquals(listOf<NavigationEvent>(NavigationEvent.NavigateTo(Screen.Traslados)), eventos)
        job.cancel()
    }

    @Test fun `navigateBack y navigateUp emiten sus eventos`() = runTest {
        val vm = MainViewModel()
        val eventos = mutableListOf<NavigationEvent>()
        val job = escuchar(vm, eventos)
        vm.navigateBack()
        vm.navigateUp()
        assertEquals(listOf(NavigationEvent.PopBackStack, NavigationEvent.NavigateUp), eventos)
        job.cancel()
    }

    @Test fun `los eventos llegan en el orden en que se piden`() = runTest {
        val vm = MainViewModel()
        val eventos = mutableListOf<NavigationEvent>()
        val job = escuchar(vm, eventos)
        vm.navigateTo(Screen.Home)
        vm.navigateTo(Screen.Reportes)
        vm.navigateBack()
        assertEquals(3, eventos.size)
        assertEquals(Screen.Reportes, (eventos[1] as NavigationEvent.NavigateTo).route)
        job.cancel()
    }
}
