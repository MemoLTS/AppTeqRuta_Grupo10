package com.example.teqruta.data.remoto

import com.example.teqruta.model.CalculoCosto
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapeoJsonTest {

    private val calculo = CalculoCosto(
        distanciaOficialKm = 112.0, distanciaDeclaradaKm = 125.0, costoPorKmClp = 150.0,
        costoDistanciaClp = 16_800, peajeClp = 3_200, costoTotalClp = 20_000,
        desviacionPct = 11.607142857142858, hayDesviacion = true, calculadoMs = 5_000
    )

    private val completo = Traslado(
        id = 7, tecnicoId = 4, patente = "BCDF12", origenId = 1, destinoId = 3, inicioMs = 1_000,
        finMs = 5_000, distanciaKm = 125.0, gastoVehiculoClp = 8_000,
        estado = EstadoTraslado.RECHAZADO, calculo = calculo,
        validadoPorId = 2, resueltoMs = 6_000, motivoRechazo = "Km no coinciden"
    )

    // Se pasa por texto, igual que viaja por la red
    private fun viajar(t: Traslado) = MapeoJson.trasladoDeJson(JSONObject(MapeoJson.trasladoAJson(t).toString()))

    @Test
    fun `lee un vehiculo y pasa la patente a mayusculas`() {
        val v = MapeoJson.vehiculoDeJson(
            JSONObject("""{"id":1,"usuarioId":4,"patente":"bcdf12","descripcion":"Camión","tipo":"EMPRESA","costoCombustiblePorKmClp":90,"costoTransportePorKmClp":150}""")
        )
        assertEquals("BCDF12", v.patente)
        assertEquals(TipoVehiculo.EMPRESA, v.tipo)
        assertEquals(4, v.usuarioId)
        assertEquals(90.0, v.costoCombustiblePorKmClp, 0.0)
        assertEquals(150.0, v.costoTransportePorKmClp, 0.0)
        // si el servidor no manda "activo", se asume activo
        assertTrue(v.activo)
    }

    @Test
    fun `acepta combustible igual al transporte`() {
        val v = MapeoJson.vehiculoDeJson(vehiculoJson(combustible = 150, transporte = 150))
        assertEquals(v.costoCombustiblePorKmClp, v.costoTransportePorKmClp, 0.0)
        assertEquals(0.0, v.margenPorKmClp, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza un vehiculo cuyo combustible supera al transporte`() {
        MapeoJson.vehiculoDeJson(vehiculoJson(combustible = 151, transporte = 150))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza costos en cero o negativos`() {
        MapeoJson.vehiculoDeJson(vehiculoJson(combustible = 0, transporte = 150))
    }

    @Test(expected = JSONException::class)
    fun `un vehiculo sin usuarioId es invalido`() {
        MapeoJson.vehiculoDeJson(
            JSONObject("""{"id":1,"patente":"BCDF12","descripcion":"x","tipo":"EMPRESA","costoCombustiblePorKmClp":90,"costoTransportePorKmClp":150}""")
        )
    }

    private fun vehiculoJson(combustible: Int, transporte: Int) = JSONObject(
        """{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"x","tipo":"EMPRESA",""" +
            """"costoCombustiblePorKmClp":$combustible,"costoTransportePorKmClp":$transporte}"""
    )

    // ---------- Usuarios y vehículos (ida y vuelta) ----------

    private fun viajar(u: Usuario) = MapeoJson.usuarioDeJson(JSONObject(MapeoJson.usuarioAJson(u).toString()))

    private fun usuarioJson(extra: String = "", rol: String = "TECNICO", nombre: String = "Ana Pérez", correo: String = "ana@teqruta.cl", id: Int = 4) =
        JSONObject("""{"id":$id,"nombre":"$nombre","correo":"$correo","rol":"$rol"$extra}""")

    @Test
    fun `un usuario con jefe y clave vuelve igual despues de ir y volver por JSON`() {
        val u = Usuario(4, "Tecnico Uno", "tecnico1@teqruta.cl", Rol.TECNICO, true, "salt123", "hash456", jefeId = 2)
        assertEquals(u, viajar(u))
    }

    @Test
    fun `un usuario sin jefe y desactivado vuelve igual`() {
        val u = Usuario(1, "Admin", "admin@teqruta.cl", Rol.ADMINISTRADOR, false, "s", "h")
        assertEquals(u, viajar(u))
        assertTrue(MapeoJson.usuarioAJson(u).isNull("jefeId"))
    }

    @Test
    fun `la clave viaja solo como sal y hash`() {
        val json = MapeoJson.usuarioAJson(Usuario(4, "T", "t@x.cl", Rol.TECNICO, true, "salt123", "hash456"))
        assertEquals("salt123", json.getString("salt"))
        assertEquals("hash456", json.getString("hashClave"))
        assertFalse(json.has("clave"))
        assertFalse(json.has("contrasena"))
    }

    @Test
    fun `un usuario sin sal ni hash queda con clave vacia`() {
        val u = MapeoJson.usuarioDeJson(usuarioJson())
        assertEquals("", u.salt)
        assertEquals("", u.hashClave)
        // si no manda "activo" se asume activo
        assertTrue(u.activo)
    }

    @Test
    fun `una clave null en el JSON queda vacia y no como el texto null`() {
        val u = MapeoJson.usuarioDeJson(usuarioJson(extra = ""","salt":null,"hashClave":null"""))
        assertEquals("", u.salt)
        assertEquals("", u.hashClave)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un rol desconocido es invalido`() {
        MapeoJson.usuarioDeJson(usuarioJson(rol = "SUPERUSUARIO"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `solo un tecnico puede tener jefe`() {
        MapeoJson.usuarioDeJson(usuarioJson(rol = "GERENCIA_FINANZAS", extra = ""","jefeId":2"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un correo sin arroba es invalido`() {
        MapeoJson.usuarioDeJson(usuarioJson(correo = "sin-arroba"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un nombre vacio es invalido`() {
        MapeoJson.usuarioDeJson(usuarioJson(nombre = "  "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un id de usuario en cero es invalido`() {
        MapeoJson.usuarioDeJson(usuarioJson(id = 0))
    }

    @Test(expected = JSONException::class)
    fun `un usuario sin correo lanza JSONException`() {
        MapeoJson.usuarioDeJson(JSONObject("""{"id":4,"nombre":"Ana","rol":"TECNICO"}"""))
    }

    @Test
    fun `un vehiculo vuelve igual despues de ir y volver por JSON`() {
        val v = Vehiculo(1, 4, "BCDF12", "Camión de reparto", TipoVehiculo.EMPRESA, 90.5, 150.25, activo = false)
        assertEquals(v, MapeoJson.vehiculoDeJson(JSONObject(MapeoJson.vehiculoAJson(v).toString())))
    }

    @Test
    fun `el vehiculo viaja con su usuario y los dos costos por km`() {
        val json = MapeoJson.vehiculoAJson(Vehiculo(1, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0))
        assertEquals(4, json.getInt("usuarioId"))
        assertEquals(90.0, json.getDouble("costoCombustiblePorKmClp"), 0.0)
        assertEquals(150.0, json.getDouble("costoTransportePorKmClp"), 0.0)
        assertFalse(json.has("costoPorKmClp"))
    }

    @Test
    fun `lee una ubicacion y respeta activa false`() {
        val u = MapeoJson.ubicacionDeJson(
            JSONObject("""{"id":2,"nombre":"Bodega","ciudad":"Concepción","direccion":"Calle 1","tipo":"CLIENTE","activa":false}""")
        )
        assertEquals(TipoUbicacion.CLIENTE, u.tipo)
        assertFalse(u.activa)
    }

    @Test
    fun `lee una lista de tramos`() {
        val tramos = MapeoJson.listaDeJson(
            """[{"id":1,"origenId":1,"destinoId":3,"distanciaKm":112.5,"peajeClp":3200},
                {"id":2,"origenId":1,"destinoId":2,"distanciaKm":8,"peajeClp":0,"activo":false}]""",
            MapeoJson::tramoDeJson
        )
        assertEquals(2, tramos.size)
        assertEquals(112.5, tramos[0].distanciaKm, 0.0)
        assertTrue(tramos[0].activo)
        assertFalse(tramos[1].activo)
    }

    @Test
    fun `una lista vacia es valida`() {
        assertTrue(MapeoJson.listaDeJson("[]", MapeoJson::tramoDeJson).isEmpty())
    }

    @Test(expected = JSONException::class)
    fun `un campo obligatorio faltante lanza JSONException`() {
        MapeoJson.vehiculoDeJson(JSONObject("""{"id":1,"patente":"BCDF12"}"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un tipo de vehiculo desconocido lanza IllegalArgumentException`() {
        MapeoJson.vehiculoDeJson(
            JSONObject("""{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"x","tipo":"BICICLETA","costoCombustiblePorKmClp":1,"costoTransportePorKmClp":2}""")
        )
    }

    @Test(expected = JSONException::class)
    fun `un texto que no es una lista lanza JSONException`() {
        MapeoJson.listaDeJson("{}", MapeoJson::tramoDeJson)
    }

    @Test
    fun `un calculo nulo en el JSON queda como null`() {
        val json = JSONObject(MapeoJson.trasladoAJson(completo).toString())
        json.put("calculo", JSONObject.NULL)
        assertNull(MapeoJson.trasladoDeJson(json).calculo)
    }
}
