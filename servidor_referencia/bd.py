"""Base de datos del servidor de referencia de TeqRuta (SQLite, biblioteca estándar de Python).

Todo lo que el servidor recibe se guarda en un archivo SQLite (por defecto teqruta.db): sobrevive a
reinicios. Las reglas del negocio se validan aquí con mensajes claros (el servidor responde 422) y
además están como restricciones de la propia base (CHECK, UNIQUE, claves foráneas), de modo que ni
un error de programación puede guardar un dato inválido.
"""
import json
import sqlite3
import time

ROLES = ("ADMINISTRADOR", "JEFE_SERVICIO", "TECNICO", "CONDUCTOR", "GERENCIA_FINANZAS")
TIPOS_VEHICULO = ("EMPRESA", "PARTICULAR")
TIPOS_UBICACION = ("SEDE", "CLIENTE")
ESTADOS_TRASLADO = ("PENDIENTE_VALIDACION", "VALIDADO", "RECHAZADO")
OBLIGATORIOS_TRASLADO = ("idLocal", "tecnicoId", "patente", "origenId", "destinoId", "inicioMs", "estado")

ESQUEMA = """
CREATE TABLE IF NOT EXISTS usuarios (
    id INTEGER PRIMARY KEY,
    nombre TEXT NOT NULL CHECK (length(trim(nombre)) > 0),
    correo TEXT NOT NULL UNIQUE COLLATE NOCASE CHECK (correo LIKE '%_@_%'),
    rol TEXT NOT NULL CHECK (rol IN ('ADMINISTRADOR','JEFE_SERVICIO','TECNICO','CONDUCTOR','GERENCIA_FINANZAS')),
    activo INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0,1)),
    salt TEXT NOT NULL DEFAULT '',
    hash_clave TEXT NOT NULL DEFAULT '',
    jefe_id INTEGER REFERENCES usuarios(id),
    CHECK (jefe_id IS NULL OR rol IN ('TECNICO','CONDUCTOR'))
);
CREATE TABLE IF NOT EXISTS ubicaciones (
    id INTEGER PRIMARY KEY,
    nombre TEXT NOT NULL,
    ciudad TEXT NOT NULL,
    direccion TEXT NOT NULL,
    tipo TEXT NOT NULL CHECK (tipo IN ('SEDE','CLIENTE')),
    activa INTEGER NOT NULL DEFAULT 1 CHECK (activa IN (0,1))
);
CREATE TABLE IF NOT EXISTS vehiculos (
    id INTEGER PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES usuarios(id),
    patente TEXT NOT NULL UNIQUE,
    descripcion TEXT NOT NULL,
    tipo TEXT NOT NULL CHECK (tipo IN ('EMPRESA','PARTICULAR')),
    costo_combustible_por_km_clp REAL NOT NULL CHECK (costo_combustible_por_km_clp > 0),
    costo_transporte_por_km_clp REAL NOT NULL CHECK (costo_transporte_por_km_clp > 0),
    activo INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0,1)),
    -- Regla: el combustible por km nunca puede ser mayor que el transporte por km
    CHECK (costo_combustible_por_km_clp <= costo_transporte_por_km_clp)
);
CREATE TABLE IF NOT EXISTS tramos (
    id INTEGER PRIMARY KEY,
    origen_id INTEGER NOT NULL REFERENCES ubicaciones(id),
    destino_id INTEGER NOT NULL REFERENCES ubicaciones(id),
    distancia_km REAL NOT NULL CHECK (distancia_km > 0),
    peaje_clp INTEGER NOT NULL DEFAULT 0 CHECK (peaje_clp >= 0),
    activo INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0,1)),
    CHECK (origen_id <> destino_id)
);
CREATE TABLE IF NOT EXISTS traslados (
    tecnico_id INTEGER NOT NULL REFERENCES usuarios(id),
    id_local INTEGER NOT NULL,
    patente TEXT NOT NULL,
    origen_id INTEGER NOT NULL REFERENCES ubicaciones(id),
    destino_id INTEGER NOT NULL REFERENCES ubicaciones(id),
    estado TEXT NOT NULL CHECK (estado IN ('PENDIENTE_VALIDACION','VALIDADO','RECHAZADO')),
    cuerpo TEXT NOT NULL,              -- el traslado completo tal como lo envió la app (JSON)
    actualizado_ms INTEGER NOT NULL,
    PRIMARY KEY (tecnico_id, id_local) -- idempotencia: mismo traslado = mismo registro
);
"""

# Datos de ejemplo: los mismos ids y correos de la app (DatosIniciales.kt). Las claves vacías las aporta
# el teléfono que envía cada usuario; el servidor las entrega a los demás tal como las recibió.
USUARIOS_EJEMPLO = [
    (1, "Administrador TeqRuta", "admin@teqruta.cl", "ADMINISTRADOR", None),
    (2, "Jefa Servicio Uno", "jefe1@teqruta.cl", "JEFE_SERVICIO", None),
    (3, "Jefe Servicio Dos", "jefe2@teqruta.cl", "JEFE_SERVICIO", None),
    (4, "Tecnico Uno", "tecnico1@teqruta.cl", "TECNICO", 2),
    (5, "Tecnico Dos", "tecnico2@teqruta.cl", "TECNICO", 2),
    (6, "Tecnico Tres", "tecnico3@teqruta.cl", "TECNICO", 3),
    (7, "Gerencia Finanzas", "gerencia@teqruta.cl", "GERENCIA_FINANZAS", None),
]
UBICACIONES_EJEMPLO = [
    (1, "Centro de Distribución Concepción", "Concepción", "Dirección de la sede", "SEDE"),
    (2, "Bodega Cliente Concepción", "Concepción", "Dirección de ejemplo 100", "CLIENTE"),
    (3, "Centro de Acopio Chillán", "Chillán", "Dirección de ejemplo 200", "CLIENTE"),
    (4, "Terminal Cliente Los Ángeles", "Los Ángeles", "Dirección de ejemplo 300", "CLIENTE"),
    (5, "Bodega Cliente Temuco", "Temuco", "Dirección de ejemplo 400", "CLIENTE"),
]
VEHICULOS_EJEMPLO = [
    (1, 4, "BCDF12", "Camión de reparto", "EMPRESA", 90.0, 150.0),
    (2, 5, "GHJK34", "Auto del técnico", "PARTICULAR", 70.0, 110.0),
    (3, 6, "LPRS56", "Camión liviano", "EMPRESA", 100.0, 170.0),
]
TRAMOS_EJEMPLO = [
    (1, 1, 2, 8.0, 0), (2, 1, 3, 112.0, 3200), (3, 1, 4, 110.0, 3000),
    (4, 1, 5, 285.0, 9000), (5, 2, 3, 118.0, 3200), (6, 3, 4, 100.0, 2500),
]


class ErrorValidacion(Exception):
    """Dato rechazado por una regla del negocio: el servidor responde 422 con este mensaje."""


def _es_numero(valor):
    return isinstance(valor, (int, float)) and not isinstance(valor, bool)


class _Conexion:
    """Contexto de una conexión SQLite: commit/rollback y cierre al salir."""

    def __init__(self, ruta):
        self._c = sqlite3.connect(ruta, timeout=10)
        self._c.row_factory = sqlite3.Row
        self._c.execute("PRAGMA foreign_keys = ON")

    def __enter__(self):
        return self._c

    def __exit__(self, tipo, valor, traza):
        try:
            if tipo is None:
                self._c.commit()
            else:
                self._c.rollback()
        finally:
            self._c.close()
        return False


class BaseTeqRuta:
    def __init__(self, ruta="teqruta.db"):
        self.ruta = ruta
        with self.conectar() as c:
            c.executescript(ESQUEMA)
            self._sembrar(c)

    def conectar(self):
        """Una conexión nueva por operación (el servidor atiende varias peticiones a la vez).

        Se usa con `with`: confirma (commit) si todo sale bien, revierte si hay error y SIEMPRE cierra.
        """
        return _Conexion(self.ruta)

    def _sembrar(self, c):
        if c.execute("SELECT COUNT(*) FROM usuarios").fetchone()[0] > 0:
            return  # ya tiene datos: nunca se pisan al reiniciar
        c.executemany("INSERT INTO usuarios (id, nombre, correo, rol, jefe_id) VALUES (?,?,?,?,?)",
                      sorted(USUARIOS_EJEMPLO, key=lambda u: u[4] is not None))
        c.executemany("INSERT INTO ubicaciones (id, nombre, ciudad, direccion, tipo) VALUES (?,?,?,?,?)", UBICACIONES_EJEMPLO)
        c.executemany("INSERT INTO vehiculos (id, usuario_id, patente, descripcion, tipo, "
                      "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (?,?,?,?,?,?,?)", VEHICULOS_EJEMPLO)
        c.executemany("INSERT INTO tramos (id, origen_id, destino_id, distancia_km, peaje_clp) VALUES (?,?,?,?,?)", TRAMOS_EJEMPLO)

    # ---------- Estado y lecturas ----------

    def estado(self):
        with self.conectar() as c:
            return {t: c.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
                    for t in ("usuarios", "ubicaciones", "vehiculos", "tramos", "traslados")}

    def usuarios(self):
        with self.conectar() as c:
            return [{"id": r["id"], "nombre": r["nombre"], "correo": r["correo"], "rol": r["rol"],
                     "activo": bool(r["activo"]), "salt": r["salt"], "hashClave": r["hash_clave"],
                     "jefeId": r["jefe_id"]} for r in c.execute("SELECT * FROM usuarios ORDER BY id")]

    def ubicaciones(self):
        with self.conectar() as c:
            return [{"id": r["id"], "nombre": r["nombre"], "ciudad": r["ciudad"], "direccion": r["direccion"],
                     "tipo": r["tipo"], "activa": bool(r["activa"])}
                    for r in c.execute("SELECT * FROM ubicaciones ORDER BY id")]

    def vehiculos(self):
        with self.conectar() as c:
            return [{"id": r["id"], "usuarioId": r["usuario_id"], "patente": r["patente"],
                     "descripcion": r["descripcion"], "tipo": r["tipo"],
                     "costoCombustiblePorKmClp": r["costo_combustible_por_km_clp"],
                     "costoTransportePorKmClp": r["costo_transporte_por_km_clp"], "activo": bool(r["activo"])}
                    for r in c.execute("SELECT * FROM vehiculos ORDER BY id")]

    def tramos(self):
        with self.conectar() as c:
            return [{"id": r["id"], "origenId": r["origen_id"], "destinoId": r["destino_id"],
                     "distanciaKm": r["distancia_km"], "peajeClp": r["peaje_clp"], "activo": bool(r["activo"])}
                    for r in c.execute("SELECT * FROM tramos ORDER BY id")]

    def traslados(self):
        with self.conectar() as c:
            return [json.loads(r["cuerpo"]) for r in
                    c.execute("SELECT cuerpo FROM traslados ORDER BY tecnico_id, id_local")]

    # ---------- Escrituras (idempotentes por id) ----------

    def guardar_usuario(self, u, id_ruta):
        """Crea o actualiza un usuario. Retorna True si ya existía. Lanza ErrorValidacion."""
        faltan = [k for k in ("id", "nombre", "correo", "rol") if u.get(k) is None]
        if faltan:
            raise ErrorValidacion("Faltan campos: " + ", ".join(faltan))
        if u["id"] != id_ruta:
            raise ErrorValidacion("La ruta no coincide con el cuerpo")
        if u["rol"] not in ROLES:
            raise ErrorValidacion("Rol no admitido: " + str(u["rol"]))
        nombre, correo = str(u["nombre"]).strip(), str(u["correo"]).strip()
        if not nombre or "@" not in correo:
            raise ErrorValidacion("Nombre o correo inválido")
        jefe_id = u.get("jefeId")
        with self.conectar() as c:
            if c.execute("SELECT 1 FROM usuarios WHERE id <> ? AND lower(correo) = lower(?)", (id_ruta, correo)).fetchone():
                raise ErrorValidacion("El correo ya pertenece a otro usuario")
            if jefe_id is not None:
                if u["rol"] not in ("TECNICO", "CONDUCTOR"):
                    raise ErrorValidacion("Solo un técnico puede tener jefe")
                jefe = c.execute("SELECT rol FROM usuarios WHERE id = ?", (jefe_id,)).fetchone()
                if jefe is None or jefe["rol"] != "JEFE_SERVICIO":
                    raise ErrorValidacion("El jefe debe ser un usuario existente con rol JEFE_SERVICIO")
            actual = c.execute("SELECT salt, hash_clave FROM usuarios WHERE id = ?", (id_ruta,)).fetchone()
            # Si llega sin clave, se conserva la que ya tenía (no se borra una clave por un envío incompleto)
            salt = u.get("salt") or (actual["salt"] if actual else "")
            hash_clave = u.get("hashClave") or (actual["hash_clave"] if actual else "")
            c.execute(
                "INSERT INTO usuarios (id, nombre, correo, rol, activo, salt, hash_clave, jefe_id) VALUES (?,?,?,?,?,?,?,?) "
                "ON CONFLICT(id) DO UPDATE SET nombre=excluded.nombre, correo=excluded.correo, rol=excluded.rol, "
                "activo=excluded.activo, salt=excluded.salt, hash_clave=excluded.hash_clave, jefe_id=excluded.jefe_id",
                (id_ruta, nombre, correo, u["rol"], int(bool(u.get("activo", True))), salt, hash_clave, jefe_id))
            return actual is not None

    def guardar_vehiculo(self, v, id_ruta):
        faltan = [k for k in ("id", "usuarioId", "patente", "descripcion", "tipo",
                              "costoCombustiblePorKmClp", "costoTransportePorKmClp") if v.get(k) is None]
        if faltan:
            raise ErrorValidacion("Faltan campos: " + ", ".join(faltan))
        if v["id"] != id_ruta:
            raise ErrorValidacion("La ruta no coincide con el cuerpo")
        if v["tipo"] not in TIPOS_VEHICULO:
            raise ErrorValidacion("Tipo de vehículo no admitido: " + str(v["tipo"]))
        comb, transp = v["costoCombustiblePorKmClp"], v["costoTransportePorKmClp"]
        if not (_es_numero(comb) and _es_numero(transp)) or comb <= 0 or transp <= 0:
            raise ErrorValidacion("Los costos por km deben ser mayores a 0")
        if comb > transp:
            raise ErrorValidacion("El costo de combustible por km no puede ser mayor que el costo de transporte por km")
        patente = str(v["patente"]).strip().upper()
        with self.conectar() as c:
            duenio = c.execute("SELECT rol FROM usuarios WHERE id = ?", (v["usuarioId"],)).fetchone()
            if duenio is None or duenio["rol"] not in ("TECNICO", "CONDUCTOR"):
                raise ErrorValidacion("El vehículo debe pertenecer a un técnico existente")
            if c.execute("SELECT 1 FROM vehiculos WHERE id <> ? AND patente = ?", (id_ruta, patente)).fetchone():
                raise ErrorValidacion("Ya existe un vehículo con esta patente")
            existia = c.execute("SELECT 1 FROM vehiculos WHERE id = ?", (id_ruta,)).fetchone() is not None
            c.execute(
                "INSERT INTO vehiculos (id, usuario_id, patente, descripcion, tipo, costo_combustible_por_km_clp, "
                "costo_transporte_por_km_clp, activo) VALUES (?,?,?,?,?,?,?,?) "
                "ON CONFLICT(id) DO UPDATE SET usuario_id=excluded.usuario_id, patente=excluded.patente, "
                "descripcion=excluded.descripcion, tipo=excluded.tipo, "
                "costo_combustible_por_km_clp=excluded.costo_combustible_por_km_clp, "
                "costo_transporte_por_km_clp=excluded.costo_transporte_por_km_clp, activo=excluded.activo",
                (id_ruta, v["usuarioId"], patente, v["descripcion"], v["tipo"], float(comb), float(transp),
                 int(bool(v.get("activo", True)))))
            return existia

    def guardar_traslado(self, tecnico_id, id_local, t):
        faltan = [k for k in OBLIGATORIOS_TRASLADO if t.get(k) is None]
        if faltan:
            raise ErrorValidacion("Faltan campos: " + ", ".join(faltan))
        if t["tecnicoId"] != tecnico_id or t["idLocal"] != id_local:
            raise ErrorValidacion("La ruta no coincide con el cuerpo")
        if t["estado"] not in ESTADOS_TRASLADO:
            raise ErrorValidacion("Estado no admitido: " + str(t["estado"]))
        with self.conectar() as c:
            vehiculo = c.execute("SELECT usuario_id FROM vehiculos WHERE patente = ?", (str(t["patente"]).upper(),)).fetchone()
            if vehiculo is None:
                raise ErrorValidacion("La patente no existe: " + str(t["patente"]))
            # El vehículo pertenece a un usuario: solo su dueño registra traslados con él
            if vehiculo["usuario_id"] != tecnico_id:
                raise ErrorValidacion("El vehículo " + str(t["patente"]) + " pertenece a otro usuario")
            for campo in ("origenId", "destinoId"):
                if c.execute("SELECT 1 FROM ubicaciones WHERE id = ?", (t[campo],)).fetchone() is None:
                    raise ErrorValidacion("La ubicación no existe: " + campo + " = " + str(t[campo]))
            if c.execute("SELECT 1 FROM usuarios WHERE id = ?", (tecnico_id,)).fetchone() is None:
                raise ErrorValidacion("El técnico no existe: " + str(tecnico_id))
            existia = c.execute("SELECT 1 FROM traslados WHERE tecnico_id = ? AND id_local = ?",
                                (tecnico_id, id_local)).fetchone() is not None
            c.execute(
                "INSERT INTO traslados (tecnico_id, id_local, patente, origen_id, destino_id, estado, cuerpo, actualizado_ms) "
                "VALUES (?,?,?,?,?,?,?,?) ON CONFLICT(tecnico_id, id_local) DO UPDATE SET patente=excluded.patente, "
                "origen_id=excluded.origen_id, destino_id=excluded.destino_id, estado=excluded.estado, "
                "cuerpo=excluded.cuerpo, actualizado_ms=excluded.actualizado_ms",
                (tecnico_id, id_local, str(t["patente"]).upper(), t["origenId"], t["destinoId"], t["estado"],
                 json.dumps(t, ensure_ascii=False), int(time.time() * 1000)))
            return existia
