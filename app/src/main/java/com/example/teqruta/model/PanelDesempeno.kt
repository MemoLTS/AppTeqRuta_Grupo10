package com.example.teqruta.model

// Datos del panel de la página principal para jefes de servicio, gerencia y administrador:
// desempeño de los traslados y disponibilidad de vehículos. Son cálculos puros (sin UI) para poder probarlos.
data class PanelDesempeno(
    val enCurso: Int,
    val porValidar: Int,
    val validados: Int,
    val rechazados: Int,
    // Vehículos activos sin traslado en curso
    val vehiculosDisponibles: Int,
    // Vehículos activos con un traslado en curso
    val vehiculosEnUso: Int,
    val vehiculosInactivos: Int
) {
    val totalTraslados: Int get() = enCurso + porValidar + validados + rechazados
    val totalVehiculos: Int get() = vehiculosDisponibles + vehiculosEnUso + vehiculosInactivos

    // Porcentaje de traslados resueltos por el jefe que fueron aprobados (null si aún no se resuelve ninguno)
    val aprobacionPorcentaje: Int?
        get() = (validados + rechazados).takeIf { it > 0 }?.let { validados * 100 / it }

    companion object {
        // Quién ve el panel: los mismos perfiles que revisan el desempeño
        fun puedeVer(actor: Usuario) = PoliticaAcceso.puedeVerPanelDesempeno(actor)

        // El jefe ve su equipo (traslados y vehículos de los usuarios que dependen de él);
        // gerencia y administrador ven todo. Devuelve null si el perfil no ve el panel.
        fun calcular(
            actor: Usuario,
            traslados: List<Traslado>,
            usuarios: List<Usuario>,
            vehiculos: List<Vehiculo>
        ): PanelDesempeno? {
            if (!puedeVer(actor)) return null
            val equipo: Set<Int>? = if (actor.rol == Rol.JEFE_SERVICIO) {
                usuarios.filter { it.jefeId == actor.id }.map { it.id }.toSet()
            } else null
            val deTraslados = traslados.filter { equipo == null || it.tecnicoId in equipo }
            val deVehiculos = vehiculos.filter { equipo == null || it.usuarioId in equipo }

            // Un vehículo está en uso si algún traslado (de cualquiera) con su patente sigue en curso
            val patentesEnUso = traslados.filter { it.estado == EstadoTraslado.EN_CURSO }.map { it.patente }.toSet()
            val activos = deVehiculos.filter { it.activo }
            return PanelDesempeno(
                enCurso = deTraslados.count { it.estado == EstadoTraslado.EN_CURSO },
                porValidar = deTraslados.count { it.estado == EstadoTraslado.PENDIENTE_VALIDACION },
                validados = deTraslados.count { it.estado == EstadoTraslado.VALIDADO },
                rechazados = deTraslados.count { it.estado == EstadoTraslado.RECHAZADO },
                vehiculosDisponibles = activos.count { it.patente !in patentesEnUso },
                vehiculosEnUso = activos.count { it.patente in patentesEnUso },
                vehiculosInactivos = deVehiculos.count { !it.activo }
            )
        }
    }
}
