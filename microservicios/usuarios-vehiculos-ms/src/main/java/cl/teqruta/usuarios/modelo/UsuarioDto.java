package cl.teqruta.usuarios.modelo;

/** JSON de un usuario (mismo formato que docs/API_REST.md). Los campos faltantes llegan como null. */
public record UsuarioDto(Integer id, String nombre, String correo, String rol, Boolean activo,
                         String salt, String hashClave, Integer jefeId) {

    public static UsuarioDto de(Usuario u) {
        return new UsuarioDto(u.getId(), u.getNombre(), u.getCorreo(), u.getRol(), u.isActivo(),
                u.getSalt(), u.getHashClave(), u.getJefeId());
    }
}
