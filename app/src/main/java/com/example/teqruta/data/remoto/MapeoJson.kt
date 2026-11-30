package com.example.teqruta.data.remoto

import com.example.teqruta.model.CalculoCosto
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import org.json.JSONArray
import org.json.JSONObject

// Conversión entre los modelos de la app y el JSON del contrato REST (docs/API_REST.md).
// Son funciones puras: se prueban en la JVM sin red. Los nombres de los campos JSON son los
// mismos de los modelos. Los enums viajan por su nombre (por ejemplo "PENDIENTE_VALIDACION").
// Si falta un campo obligatorio o un enum no se reconoce, lanzan JSONException o
// IllegalArgumentException; el cliente HTTP las convierte en RESPUESTA_INVALIDA.
object MapeoJson {

    // ---------- Usuarios (en ambos sentidos) ----------

    // salt y hashClave son la contraseña ya protegida (PBKDF2 con sal); la clave en texto nunca viaja.
    // Son opcionales al recibir: si el servidor no las manda, el usuario conserva las que ya tiene en
    // el teléfono (quedan vacías si es un usuario nuevo, que entonces no puede iniciar sesión todavía).
    fun usuarioAJson(u: Usuario): JSONObject = JSONObject().apply {
        put("id", u.id)
        put("nombre", u.nombre)
        put("correo", u.correo)
        put("rol", u.rol.name)
        put("activo", u.activo)
        put("salt", u.salt)
        put("hashClave", u.hashClave)
        put("jefeId", u.jefeId ?: JSONObject.NULL)
    }

    // Datos inválidos lanzan IllegalArgumentException (el cliente HTTP los informa como RESPUESTA_INVALIDA).
    fun usuarioDeJson(o: JSONObject): Usuario {
        val rol = Rol.valueOf(o.getString("rol"))
        val jefeId = o.intONull("jefeId")
        val nombre = o.getString("nombre").trim()
        val correo = o.getString("correo").trim()
        require(o.getInt("id") > 0) { "Id de usuario inválido" }
        require(nombre.isNotEmpty() && '@' in correo) { "Nombre o correo de usuario inválido" }
        // jefeId solo aplica a los técnicos (regla del modelo de usuarios)
        require(jefeId == null || rol.esOperativo) { "Solo un técnico puede tener jefe" }
        return Usuario(
            id = o.getInt("id"),
            nombre = nombre,
            correo = correo,
            rol = rol,
            activo = o.optBoolean("activo", true),
            salt = o.textoOVacio("salt"),
            hashClave = o.textoOVacio("hashClave"),
            jefeId = jefeId
        )
    }

    // ---------- Vehículos (app → servidor) ----------

    fun vehiculoAJson(v: Vehiculo): JSONObject = JSONObject().apply {
        put("id", v.id)
        put("usuarioId", v.usuarioId)
        put("patente", v.patente)
        put("descripcion", v.descripcion)
        put("tipo", v.tipo.name)
        put("costoCombustiblePorKmClp", v.costoCombustiblePorKmClp)
        put("costoTransportePorKmClp", v.costoTransportePorKmClp)
        put("costoExtraPorKgClp", v.costoExtraPorKgClp)
        put("ultimoUsuarioId", v.ultimoUsuarioId ?: JSONObject.NULL)
        put("activo", v.activo)
    }

    // ---------- Catálogos (servidor → app) ----------

    // El servidor debe respetar la regla del vehículo: combustible por km <= transporte por km.
    // Si no la cumple se lanza IllegalArgumentException (el cliente HTTP la informa como
    // RESPUESTA_INVALIDA) y ese vehículo no llega a la base local.
    fun vehiculoDeJson(o: JSONObject): Vehiculo {
        val combustible = o.getDouble("costoCombustiblePorKmClp")
        val transporte = o.getDouble("costoTransportePorKmClp")
        require(combustible > 0 && transporte > 0 && combustible <= transporte) {
            "Costos por km inválidos: el combustible no puede superar al transporte"
        }
        // Campos opcionales: un servidor antiguo puede no enviarlos
        val extra = o.optDouble("costoExtraPorKgClp", 0.0)
        require(extra >= 0) { "El costo extra por kg no puede ser negativo" }
        return Vehiculo(
            id = o.getInt("id"),
            usuarioId = o.getInt("usuarioId"),
            patente = o.getString("patente").uppercase(),
            descripcion = o.getString("descripcion"),
            tipo = TipoVehiculo.valueOf(o.getString("tipo")),
            costoCombustiblePorKmClp = combustible,
            costoTransportePorKmClp = transporte,
            activo = o.optBoolean("activo", true),
            costoExtraPorKgClp = extra,
            ultimoUsuarioId = o.intONull("ultimoUsuarioId")
        )
    }

    fun ubicacionAJson(u: Ubicacion): JSONObject = JSONObject().apply {
        put("id", u.id)
        put("nombre", u.nombre)
        put("ciudad", u.ciudad)
        put("direccion", u.direccion)
        put("tipo", u.tipo.name)
        put("activa", u.activa)
    }

    fun tramoAJson(t: Tramo): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("origenId", t.origenId)
        put("destinoId", t.destinoId)
        put("distanciaKm", t.distanciaKm)
        put("peajeClp", t.peajeClp)
        put("activo", t.activo)
    }

    fun ubicacionDeJson(o: JSONObject) = Ubicacion(
        id = o.getInt("id"),
        nombre = o.getString("nombre"),
        ciudad = o.getString("ciudad"),
        direccion = o.getString("direccion"),
        tipo = TipoUbicacion.valueOf(o.getString("tipo")),
        activa = o.optBoolean("activa", true)
    )

    fun tramoDeJson(o: JSONObject) = Tramo(
        id = o.getInt("id"),
        origenId = o.getInt("origenId"),
        destinoId = o.getInt("destinoId"),
        distanciaKm = o.getDouble("distanciaKm"),
        peajeClp = o.getInt("peajeClp"),
        activo = o.optBoolean("activo", true)
    )

    fun <T> listaDeJson(texto: String, convertir: (JSONObject) -> T): List<T> {
        val arreglo = JSONArray(texto)
        return List(arreglo.length()) { i -> convertir(arreglo.getJSONObject(i)) }
    }

    // ---------- Traslados (app → servidor) ----------

    // "idLocal" es el id que el traslado tiene en el teléfono. El servidor lo usa junto con
    // tecnicoId como llave para que reenviar el mismo traslado no lo duplique.
    fun trasladoAJson(t: Traslado): JSONObject = JSONObject().apply {
        put("idLocal", t.id)
        put("tecnicoId", t.tecnicoId)
        put("patente", t.patente)
        put("origenId", t.origenId)
        put("destinoId", t.destinoId)
        put("inicioMs", t.inicioMs)
        put("finMs", t.finMs ?: JSONObject.NULL)
        put("distanciaKm", t.distanciaKm ?: JSONObject.NULL)
        put("gastoVehiculoClp", t.gastoVehiculoClp ?: JSONObject.NULL)
        put("estado", t.estado.name)
        put("calculo", t.calculo?.let { calculoAJson(it) } ?: JSONObject.NULL)
        put("validadoPorId", t.validadoPorId ?: JSONObject.NULL)
        put("resueltoMs", t.resueltoMs ?: JSONObject.NULL)
        put("motivoRechazo", t.motivoRechazo ?: JSONObject.NULL)
    }

    fun trasladoDeJson(o: JSONObject) = Traslado(
        id = o.getInt("idLocal"),
        tecnicoId = o.getInt("tecnicoId"),
        patente = o.getString("patente"),
        origenId = o.getInt("origenId"),
        destinoId = o.getInt("destinoId"),
        inicioMs = o.getLong("inicioMs"),
        finMs = o.longONull("finMs"),
        distanciaKm = o.decimalONull("distanciaKm"),
        gastoVehiculoClp = o.intONull("gastoVehiculoClp"),
        estado = EstadoTraslado.valueOf(o.getString("estado")),
        calculo = if (o.isNull("calculo")) null else calculoDeJson(o.getJSONObject("calculo")),
        validadoPorId = o.intONull("validadoPorId"),
        resueltoMs = o.longONull("resueltoMs"),
        motivoRechazo = o.textoONull("motivoRechazo")
    )

    fun calculoAJson(c: CalculoCosto): JSONObject = JSONObject().apply {
        put("distanciaOficialKm", c.distanciaOficialKm)
        put("distanciaDeclaradaKm", c.distanciaDeclaradaKm)
        put("costoPorKmClp", c.costoPorKmClp)
        put("costoDistanciaClp", c.costoDistanciaClp)
        put("peajeClp", c.peajeClp)
        put("costoTotalClp", c.costoTotalClp)
        put("desviacionPct", c.desviacionPct)
        put("hayDesviacion", c.hayDesviacion)
        put("calculadoMs", c.calculadoMs)
    }

    fun calculoDeJson(o: JSONObject) = CalculoCosto(
        distanciaOficialKm = o.getDouble("distanciaOficialKm"),
        distanciaDeclaradaKm = o.getDouble("distanciaDeclaradaKm"),
        costoPorKmClp = o.getDouble("costoPorKmClp"),
        costoDistanciaClp = o.getInt("costoDistanciaClp"),
        peajeClp = o.getInt("peajeClp"),
        costoTotalClp = o.getInt("costoTotalClp"),
        desviacionPct = o.getDouble("desviacionPct"),
        hayDesviacion = o.getBoolean("hayDesviacion"),
        calculadoMs = o.getLong("calculadoMs")
    )

    // isNull también es verdadero cuando la clave no existe.
    private fun JSONObject.intONull(k: String): Int? = if (isNull(k)) null else getInt(k)
    private fun JSONObject.longONull(k: String): Long? = if (isNull(k)) null else getLong(k)
    private fun JSONObject.decimalONull(k: String): Double? = if (isNull(k)) null else getDouble(k)
    private fun JSONObject.textoONull(k: String): String? = if (isNull(k)) null else getString(k)
    // (no se usa optString: en Android devuelve el texto "null" cuando el valor es JSON null)
    private fun JSONObject.textoOVacio(k: String): String = if (isNull(k)) "" else getString(k)
}
