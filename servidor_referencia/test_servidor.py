"""Pruebas del servidor de referencia: capa de datos (SQLite) y endpoints HTTP.

Ejecutar dentro de esta carpeta:   python3 -m unittest -v
Cada prueba usa un archivo SQLite temporal propio; el HTTP se prueba contra un servidor real en un hilo.
"""
import json
import os
import shutil
import sqlite3
import tempfile
import threading
import unittest
import urllib.error
import urllib.request

from bd import BaseTeqRuta, ErrorValidacion
from servidor import crear_servidor


def usuario(**k):
    u = {"id": 8, "nombre": "Tec Ocho", "correo": "t8@x.cl", "rol": "TECNICO", "activo": True,
         "salt": "S", "hashClave": "H", "jefeId": 2}
    u.update(k)
    return u


def vehiculo(**k):
    v = {"id": 9, "usuarioId": 4, "patente": "nnnn12", "descripcion": "Nueva", "tipo": "EMPRESA",
         "costoCombustiblePorKmClp": 80, "costoTransportePorKmClp": 120}
    v.update(k)
    return v


def traslado(**k):
    t = {"idLocal": 1, "tecnicoId": 4, "patente": "BCDF12", "origenId": 1, "destinoId": 3,
         "inicioMs": 1000, "estado": "PENDIENTE_VALIDACION"}
    t.update(k)
    return t


class BaseConArchivo(unittest.TestCase):
    def setUp(self):
        self.carpeta = tempfile.mkdtemp()
        self.ruta = os.path.join(self.carpeta, "prueba.db")
        self.bd = BaseTeqRuta(self.ruta)

    def tearDown(self):
        shutil.rmtree(self.carpeta, ignore_errors=True)

    def rechaza(self, funcion, *args, contiene=""):
        with self.assertRaises(ErrorValidacion) as ctx:
            funcion(*args)
        self.assertIn(contiene, str(ctx.exception))


class TestEsquemaYPersistencia(BaseConArchivo):
    def test_crea_el_archivo_y_siembra_los_datos_de_ejemplo(self):
        self.assertTrue(os.path.exists(self.ruta))
        self.assertEqual(self.bd.estado(),
                         {"usuarios": 7, "ubicaciones": 5, "vehiculos": 3, "tramos": 6, "traslados": 0})

    def test_los_datos_sobreviven_a_reabrir_la_base(self):
        self.bd.guardar_usuario(usuario(), 8)
        self.bd.guardar_traslado(4, 1, traslado())
        otra = BaseTeqRuta(self.ruta)  # como reiniciar el servidor
        self.assertEqual(len(otra.usuarios()), 8)
        self.assertEqual(len(otra.traslados()), 1)

    def test_reabrir_no_duplica_ni_pisa_los_datos_de_ejemplo(self):
        self.bd.guardar_vehiculo(vehiculo(id=1, usuarioId=4, patente="BCDF12", costoCombustiblePorKmClp=50,
                                          costoTransportePorKmClp=60), 1)
        otra = BaseTeqRuta(self.ruta)
        self.assertEqual(len(otra.vehiculos()), 3)
        self.assertEqual(otra.vehiculos()[0]["costoTransportePorKmClp"], 60.0)

    def test_el_ejemplo_respeta_todas_las_reglas(self):
        for v in self.bd.vehiculos():
            self.assertLessEqual(v["costoCombustiblePorKmClp"], v["costoTransportePorKmClp"])
        ids = {u["id"] for u in self.bd.usuarios()}
        self.assertTrue(all(v["usuarioId"] in ids for v in self.bd.vehiculos()))

    def test_las_claves_foraneas_estan_activas(self):
        with self.bd.conectar() as c:
            self.assertEqual(c.execute("PRAGMA foreign_keys").fetchone()[0], 1)


class TestRestriccionesDeLaBase(BaseConArchivo):
    """La propia base rechaza datos inválidos aunque se salte la validación de Python."""

    def insertar(self, sql, params):
        with self.bd.conectar() as c:
            c.execute(sql, params)

    def test_check_combustible_no_puede_superar_al_transporte(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO vehiculos (usuario_id, patente, descripcion, tipo, "
                          "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (4,'ZZZZ99','x','EMPRESA',200,100)", ())

    def test_check_combustible_igual_al_transporte_es_valido(self):
        self.insertar("INSERT INTO vehiculos (usuario_id, patente, descripcion, tipo, "
                      "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (4,'ZZZZ99','x','EMPRESA',100,100)", ())
        self.assertEqual(len(self.bd.vehiculos()), 4)

    def test_check_costos_deben_ser_positivos(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO vehiculos (usuario_id, patente, descripcion, tipo, "
                          "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (4,'ZZZZ99','x','EMPRESA',0,100)", ())

    def test_fk_el_vehiculo_necesita_un_usuario_existente(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO vehiculos (usuario_id, patente, descripcion, tipo, "
                          "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (99,'ZZZZ99','x','EMPRESA',50,100)", ())

    def test_unique_patente(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO vehiculos (usuario_id, patente, descripcion, tipo, "
                          "costo_combustible_por_km_clp, costo_transporte_por_km_clp) VALUES (4,'BCDF12','x','EMPRESA',50,100)", ())

    def test_unique_correo_sin_distinguir_mayusculas(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO usuarios (id, nombre, correo, rol) VALUES (50,'x','TECNICO1@TeqRuta.CL','TECNICO')", ())

    def test_check_solo_un_tecnico_tiene_jefe(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO usuarios (id, nombre, correo, rol, jefe_id) VALUES (50,'x','x@x.cl','GERENCIA_FINANZAS',2)", ())

    def test_check_rol_valido(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO usuarios (id, nombre, correo, rol) VALUES (50,'x','x@x.cl','SUPERUSUARIO')", ())

    def test_check_el_tramo_no_une_un_lugar_consigo_mismo(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO tramos (id, origen_id, destino_id, distancia_km) VALUES (50,1,1,10)", ())

    def test_check_distancia_positiva_y_peaje_no_negativo(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO tramos (id, origen_id, destino_id, distancia_km) VALUES (50,1,2,0)", ())
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO tramos (id, origen_id, destino_id, distancia_km, peaje_clp) VALUES (50,1,2,5,-1)", ())

    def test_fk_el_tramo_necesita_ubicaciones_existentes(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO tramos (id, origen_id, destino_id, distancia_km) VALUES (50,1,99,10)", ())

    def test_check_estado_del_traslado(self):
        with self.assertRaises(sqlite3.IntegrityError):
            self.insertar("INSERT INTO traslados (tecnico_id, id_local, patente, origen_id, destino_id, estado, cuerpo, "
                          "actualizado_ms) VALUES (4,1,'BCDF12',1,3,'EN_CURSO','{}',0)", ())


class TestUsuarios(BaseConArchivo):
    def test_crea_y_luego_actualiza_el_mismo_usuario(self):
        self.assertFalse(self.bd.guardar_usuario(usuario(), 8))
        self.assertTrue(self.bd.guardar_usuario(usuario(nombre="Renombrado"), 8))
        self.assertEqual(len(self.bd.usuarios()), 8)
        self.assertEqual([u for u in self.bd.usuarios() if u["id"] == 8][0]["nombre"], "Renombrado")

    def test_conserva_la_clave_si_llega_vacia(self):
        self.bd.guardar_usuario(usuario(), 8)
        self.bd.guardar_usuario(usuario(salt="", hashClave="", nombre="Otro"), 8)
        u = [u for u in self.bd.usuarios() if u["id"] == 8][0]
        self.assertEqual((u["salt"], u["hashClave"], u["nombre"]), ("S", "H", "Otro"))

    def test_reemplaza_la_clave_si_llega_una_nueva(self):
        self.bd.guardar_usuario(usuario(), 8)
        self.bd.guardar_usuario(usuario(salt="S2", hashClave="H2"), 8)
        u = [u for u in self.bd.usuarios() if u["id"] == 8][0]
        self.assertEqual((u["salt"], u["hashClave"]), ("S2", "H2"))

    def test_desactivar_un_usuario(self):
        self.bd.guardar_usuario(usuario(), 8)
        self.bd.guardar_usuario(usuario(activo=False), 8)
        self.assertFalse([u for u in self.bd.usuarios() if u["id"] == 8][0]["activo"])

    def test_correo_repetido_sin_distinguir_mayusculas(self):
        self.rechaza(self.bd.guardar_usuario, usuario(id=9, correo="TECNICO1@teqruta.cl"), 9, contiene="correo")

    def test_el_mismo_usuario_puede_reenviar_su_correo(self):
        self.bd.guardar_usuario(usuario(), 8)
        self.assertTrue(self.bd.guardar_usuario(usuario(), 8))

    def test_jefe_solo_para_tecnicos(self):
        self.rechaza(self.bd.guardar_usuario, usuario(rol="GERENCIA_FINANZAS"), 8, contiene="técnico")

    def test_el_jefe_debe_existir_y_ser_jefe_de_servicio(self):
        self.rechaza(self.bd.guardar_usuario, usuario(jefeId=99), 8, contiene="jefe")
        self.rechaza(self.bd.guardar_usuario, usuario(jefeId=7), 8, contiene="jefe")  # gerencia no es jefe

    def test_rol_invalido(self):
        self.rechaza(self.bd.guardar_usuario, usuario(rol="X"), 8, contiene="Rol")

    def test_nombre_vacio_o_correo_sin_arroba(self):
        self.rechaza(self.bd.guardar_usuario, usuario(nombre="  "), 8, contiene="inválido")
        self.rechaza(self.bd.guardar_usuario, usuario(correo="sin-arroba"), 8, contiene="inválido")

    def test_la_ruta_debe_coincidir_con_el_cuerpo(self):
        self.rechaza(self.bd.guardar_usuario, usuario(id=11), 8, contiene="ruta")

    def test_faltan_campos(self):
        u = usuario()
        del u["correo"]
        self.rechaza(self.bd.guardar_usuario, u, 8, contiene="correo")

    def test_un_envio_invalido_no_deja_nada_guardado(self):
        antes = self.bd.usuarios()
        with self.assertRaises(ErrorValidacion):
            self.bd.guardar_usuario(usuario(rol="X"), 8)
        self.assertEqual(self.bd.usuarios(), antes)


class TestVehiculos(BaseConArchivo):
    def test_crea_con_patente_en_mayusculas_y_su_usuario(self):
        self.assertFalse(self.bd.guardar_vehiculo(vehiculo(), 9))
        v = [v for v in self.bd.vehiculos() if v["id"] == 9][0]
        self.assertEqual((v["patente"], v["usuarioId"]), ("NNNN12", 4))
        self.assertEqual((v["costoCombustiblePorKmClp"], v["costoTransportePorKmClp"]), (80.0, 120.0))

    def test_actualiza_de_forma_idempotente(self):
        self.bd.guardar_vehiculo(vehiculo(), 9)
        self.assertTrue(self.bd.guardar_vehiculo(vehiculo(costoTransportePorKmClp=130), 9))
        self.assertEqual(len(self.bd.vehiculos()), 4)

    def test_combustible_mayor_al_transporte_se_rechaza(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(costoCombustiblePorKmClp=130), 9, contiene="combustible")

    def test_combustible_igual_al_transporte_se_acepta(self):
        self.bd.guardar_vehiculo(vehiculo(costoCombustiblePorKmClp=120), 9)

    def test_combustible_un_poco_mayor_tambien_se_rechaza(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(costoCombustiblePorKmClp=120.01), 9, contiene="combustible")

    def test_costos_cero_negativos_o_texto(self):
        for malo in (0, -5, "150"):
            self.rechaza(self.bd.guardar_vehiculo, vehiculo(costoTransportePorKmClp=malo), 9, contiene="mayores a 0")

    def test_costo_booleano_no_es_numero(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(costoCombustiblePorKmClp=True), 9, contiene="mayores a 0")

    def test_el_dueno_debe_existir_y_ser_tecnico(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(usuarioId=99), 9, contiene="técnico")
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(usuarioId=2), 9, contiene="técnico")

    def test_patente_repetida_en_otro_vehiculo(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(id=12, patente="bcdf12"), 12, contiene="patente")

    def test_un_vehiculo_puede_reenviar_su_propia_patente(self):
        self.assertTrue(self.bd.guardar_vehiculo(vehiculo(id=1, usuarioId=4, patente="BCDF12"), 1))

    def test_se_puede_cambiar_de_dueno(self):
        self.bd.guardar_vehiculo(vehiculo(id=1, usuarioId=5, patente="BCDF12"), 1)
        self.assertEqual(self.bd.vehiculos()[0]["usuarioId"], 5)

    def test_tipo_invalido(self):
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(tipo="BICICLETA"), 9, contiene="Tipo")

    def test_faltan_campos_y_ruta_distinta(self):
        v = vehiculo()
        del v["usuarioId"]
        self.rechaza(self.bd.guardar_vehiculo, v, 9, contiene="usuarioId")
        self.rechaza(self.bd.guardar_vehiculo, vehiculo(id=10), 9, contiene="ruta")


class TestTraslados(BaseConArchivo):
    def test_crea_y_reenvia_sin_duplicar(self):
        self.assertFalse(self.bd.guardar_traslado(4, 1, traslado()))
        self.assertTrue(self.bd.guardar_traslado(4, 1, traslado()))
        self.assertEqual(len(self.bd.traslados()), 1)

    def test_actualiza_el_estado_al_reenviar(self):
        self.bd.guardar_traslado(4, 1, traslado())
        self.bd.guardar_traslado(4, 1, traslado(estado="VALIDADO"))
        self.assertEqual(self.bd.traslados()[0]["estado"], "VALIDADO")

    def test_guarda_el_cuerpo_completo_con_su_calculo(self):
        t = traslado(calculo={"costoTotalClp": 20000, "hayDesviacion": True}, motivoRechazo=None)
        self.bd.guardar_traslado(4, 1, t)
        self.assertEqual(self.bd.traslados()[0], t)

    def test_el_mismo_id_local_de_otro_tecnico_es_otro_traslado(self):
        self.bd.guardar_traslado(4, 1, traslado())
        self.bd.guardar_traslado(5, 1, traslado(tecnicoId=5, patente="GHJK34"))
        self.assertEqual(len(self.bd.traslados()), 2)

    def test_la_patente_no_distingue_mayusculas(self):
        self.bd.guardar_traslado(4, 1, traslado(patente="bcdf12"))

    def test_patente_inexistente(self):
        self.rechaza(self.bd.guardar_traslado, 4, 1, traslado(patente="ZZZZ99"), contiene="patente")

    def test_vehiculo_de_otro_usuario(self):
        self.rechaza(self.bd.guardar_traslado, 5, 1, traslado(tecnicoId=5), contiene="otro usuario")

    def test_estado_en_curso_no_se_acepta(self):
        self.rechaza(self.bd.guardar_traslado, 4, 1, traslado(estado="EN_CURSO"), contiene="Estado")

    def test_ubicacion_inexistente(self):
        self.rechaza(self.bd.guardar_traslado, 4, 1, traslado(destinoId=99), contiene="ubicación")

    def test_faltan_campos_y_ruta_distinta(self):
        t = traslado()
        del t["inicioMs"]
        self.rechaza(self.bd.guardar_traslado, 4, 1, t, contiene="inicioMs")
        self.rechaza(self.bd.guardar_traslado, 4, 2, traslado(), contiene="ruta")

    def test_traslado_con_un_vehiculo_que_cambio_de_dueno(self):
        self.bd.guardar_vehiculo(vehiculo(id=1, usuarioId=5, patente="BCDF12"), 1)
        self.rechaza(self.bd.guardar_traslado, 4, 1, traslado(), contiene="otro usuario")


class TestHttp(unittest.TestCase):
    TOKEN = "secreto"

    @classmethod
    def setUpClass(cls):
        cls.carpeta = tempfile.mkdtemp()
        cls.bd = BaseTeqRuta(os.path.join(cls.carpeta, "http.db"))
        cls.servidor = crear_servidor(cls.bd, cls.TOKEN, "127.0.0.1", 0)
        cls.base = f"http://127.0.0.1:{cls.servidor.server_address[1]}/api/v1/"
        threading.Thread(target=cls.servidor.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        cls.servidor.shutdown()
        cls.servidor.server_close()
        shutil.rmtree(cls.carpeta, ignore_errors=True)

    def llamar(self, metodo, ruta, cuerpo=None, token=TOKEN, crudo=None):
        datos = crudo if crudo is not None else (None if cuerpo is None else json.dumps(cuerpo).encode())
        req = urllib.request.Request(self.base + ruta, method=metodo, data=datos,
                                     headers={"Content-Type": "application/json"})
        if token:
            req.add_header("Authorization", "Bearer " + token)
        try:
            with urllib.request.urlopen(req) as r:
                return r.status, json.loads(r.read().decode() or "null")
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read().decode() or "null")

    def test_salud_no_pide_token_y_muestra_la_base(self):
        estado, cuerpo = self.llamar("GET", "salud", token=None)
        self.assertEqual(estado, 200)
        self.assertEqual(cuerpo["baseDatos"], "sqlite")
        self.assertGreaterEqual(cuerpo["registros"]["usuarios"], 7)

    def test_sin_token_o_con_token_malo_es_401(self):
        self.assertEqual(self.llamar("GET", "vehiculos", token=None)[0], 401)
        self.assertEqual(self.llamar("GET", "vehiculos", token="malo")[0], 401)
        self.assertEqual(self.llamar("PUT", "usuarios/50", usuario(id=50), token="malo")[0], 401)

    def test_listas_de_catalogos(self):
        for ruta, minimo in (("usuarios", 7), ("ubicaciones", 5), ("vehiculos", 3), ("tramos", 6)):
            estado, lista = self.llamar("GET", ruta)
            self.assertEqual(estado, 200)
            self.assertGreaterEqual(len(lista), minimo, ruta)

    def test_los_vehiculos_traen_dueno_y_los_dos_costos(self):
        _, lista = self.llamar("GET", "vehiculos")
        for v in lista:
            self.assertIn("usuarioId", v)
            self.assertLessEqual(v["costoCombustiblePorKmClp"], v["costoTransportePorKmClp"])

    def test_put_usuario_201_luego_200(self):
        self.assertEqual(self.llamar("PUT", "usuarios/20", usuario(id=20, correo="t20@x.cl"))[0], 201)
        self.assertEqual(self.llamar("PUT", "usuarios/20", usuario(id=20, correo="t20@x.cl"))[0], 200)

    def test_put_usuario_invalido_es_422_con_mensaje(self):
        estado, cuerpo = self.llamar("PUT", "usuarios/21", usuario(id=21, correo="tecnico1@teqruta.cl"))
        self.assertEqual(estado, 422)
        self.assertIn("correo", cuerpo["mensaje"])

    def test_put_vehiculo_combustible_mayor_es_422(self):
        estado, cuerpo = self.llamar("PUT", "vehiculos/30", vehiculo(id=30, patente="HHHH11", costoCombustiblePorKmClp=500))
        self.assertEqual(estado, 422)
        self.assertIn("combustible", cuerpo["mensaje"])

    def test_put_vehiculo_valido_y_aparece_en_la_lista(self):
        self.assertEqual(self.llamar("PUT", "vehiculos/31", vehiculo(id=31, patente="jjjj22"))[0], 201)
        _, lista = self.llamar("GET", "vehiculos")
        self.assertIn("JJJJ22", [v["patente"] for v in lista])

    def test_put_traslado_201_200_y_listado(self):
        self.assertEqual(self.llamar("PUT", "tecnicos/4/traslados/77", traslado(idLocal=77))[0], 201)
        self.assertEqual(self.llamar("PUT", "tecnicos/4/traslados/77", traslado(idLocal=77, estado="VALIDADO"))[0], 200)
        _, lista = self.llamar("GET", "traslados")
        self.assertEqual([t["estado"] for t in lista if t["idLocal"] == 77], ["VALIDADO"])

    def test_put_traslado_de_vehiculo_ajeno_es_422(self):
        estado, cuerpo = self.llamar("PUT", "tecnicos/5/traslados/78", traslado(idLocal=78, tecnicoId=5))
        self.assertEqual(estado, 422)
        self.assertIn("otro usuario", cuerpo["mensaje"])

    def test_cuerpo_que_no_es_json_es_400(self):
        self.assertEqual(self.llamar("PUT", "usuarios/9", crudo=b"esto no es json")[0], 400)

    def test_cuerpo_que_no_es_objeto_es_400(self):
        self.assertEqual(self.llamar("PUT", "usuarios/9", crudo=b"[1,2,3]")[0], 400)

    def test_rutas_desconocidas_son_404(self):
        self.assertEqual(self.llamar("GET", "nada")[0], 404)
        self.assertEqual(self.llamar("PUT", "nada/1", {})[0], 404)

    def test_lo_enviado_por_http_queda_en_el_archivo_sqlite(self):
        self.llamar("PUT", "usuarios/40", usuario(id=40, correo="t40@x.cl"))
        with self.bd.conectar() as c:
            fila = tuple(c.execute("SELECT correo, rol FROM usuarios WHERE id = 40").fetchone())
        self.assertEqual(fila, ("t40@x.cl", "TECNICO"))


if __name__ == "__main__":
    unittest.main()
