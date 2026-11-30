#!/usr/bin/env python3
"""Servidor de referencia de TeqRuta (solo desarrollo y pruebas).

Implementa el contrato de docs/API_REST.md con la biblioteca estándar de Python (no hay que instalar
nada) y guarda todo en una base de datos SQLite (bd.py): lo que la app envía sobrevive a reinicios.
NO es el servidor de producción (sin https, sin usuarios individuales, un solo token).

Uso:   python3 servidor.py [--puerto 8080] [--token secreto] [--bd teqruta.db]
Desde el emulador de Android el PC es http://10.0.2.2:PUERTO/api/v1/
Pruebas: python3 -m unittest -v   (dentro de esta carpeta)
"""
import argparse
import json
import os
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from bd import BaseTeqRuta, ErrorValidacion


class Manejador(BaseHTTPRequestHandler):
    base = None   # BaseTeqRuta
    token = ""    # vacío = sin autenticación

    def _responder(self, codigo, cuerpo=None):
        datos = b"" if cuerpo is None else json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
        self.send_response(codigo)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(datos)))
        self.end_headers()
        self.wfile.write(datos)

    def _autorizado(self):
        if not self.token or self.headers.get("Authorization") == f"Bearer {self.token}":
            return True
        self._responder(401, {"mensaje": "Token inválido o ausente"})
        return False

    def do_GET(self):
        ruta = self.path.split("?")[0].rstrip("/")
        if ruta == "/api/v1/salud":  # sin token: sirve para comprobar que el servidor y su base responden
            return self._responder(200, {"ok": True, "baseDatos": "sqlite", "registros": self.base.estado()})
        if not self._autorizado():
            return
        tablas = {"/api/v1/usuarios": self.base.usuarios, "/api/v1/ubicaciones": self.base.ubicaciones,
                  "/api/v1/vehiculos": self.base.vehiculos, "/api/v1/tramos": self.base.tramos,
                  "/api/v1/traslados": self.base.traslados}
        if ruta in tablas:
            self._responder(200, tablas[ruta]())
        else:
            self._responder(404, {"mensaje": "Ruta no encontrada"})

    def do_PUT(self):
        crudo = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        if not self._autorizado():
            return
        ruta = self.path.split("?")[0]
        try:
            cuerpo = json.loads(crudo.decode("utf-8"))
        except ValueError:
            return self._responder(400, {"mensaje": "El cuerpo no es JSON válido"})
        if not isinstance(cuerpo, dict):
            return self._responder(400, {"mensaje": "El cuerpo debe ser un objeto JSON"})

        try:
            m = re.fullmatch(r"/api/v1/(usuarios|vehiculos)/(\d+)", ruta)
            if m:  # PUT /usuarios/{id} y /vehiculos/{id}
                id_ruta = int(m.group(2))
                guardar = self.base.guardar_usuario if m.group(1) == "usuarios" else self.base.guardar_vehiculo
                existia = guardar(cuerpo, id_ruta)
                return self._responder(200 if existia else 201, {"id": id_ruta, "recibido": True})
            m = re.fullmatch(r"/api/v1/tecnicos/(\d+)/traslados/(\d+)", ruta)
            if m:  # PUT /tecnicos/{id}/traslados/{idLocal}
                tecnico_id, id_local = int(m.group(1)), int(m.group(2))
                existia = self.base.guardar_traslado(tecnico_id, id_local, cuerpo)
                return self._responder(200 if existia else 201, {"idLocal": id_local, "recibido": True})
        except ErrorValidacion as e:
            return self._responder(422, {"mensaje": str(e)})
        self._responder(404, {"mensaje": "Ruta no encontrada"})

    def log_message(self, formato, *args):
        print("%s %s" % (self.command, self.path), "->", args[1] if len(args) > 1 else "")


def crear_servidor(base, token="", host="0.0.0.0", puerto=8080):
    """Crea el servidor HTTP sobre una BaseTeqRuta (puerto 0 = uno libre, útil en pruebas)."""
    class Handler(Manejador):
        pass
    Handler.base = base
    Handler.token = token
    return ThreadingHTTPServer((host, puerto), Handler)


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--puerto", type=int, default=8080)
    p.add_argument("--token", default="")
    p.add_argument("--bd", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "teqruta.db"))
    a = p.parse_args()
    base = BaseTeqRuta(a.bd)
    print(f"TeqRuta servidor de referencia en http://0.0.0.0:{a.puerto}/api/v1/  "
          f"(token: {'sí' if a.token else 'no'}, base de datos: {a.bd})")
    print("Registros:", base.estado())
    crear_servidor(base, a.token, "0.0.0.0", a.puerto).serve_forever()
