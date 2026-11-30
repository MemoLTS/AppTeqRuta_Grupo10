package cl.teqruta.usuarios.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Entidad JPA: tabla "usuarios". El id lo define la app (es la llave del PUT idempotente). */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    private Integer id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String correo;

    /** ADMINISTRADOR, JEFE_SERVICIO, TECNICO, CONDUCTOR o GERENCIA_FINANZAS */
    @Column(nullable = false, length = 30)
    private String rol;

    @Column(nullable = false)
    private boolean activo = true;

    /** Contrasena ya protegida en el telefono (PBKDF2). La clave en texto nunca llega al servidor. */
    private String salt;
    private String hashClave;

    /** Solo los tecnicos tienen jefe de servicio. */
    private Integer jefeId;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public String getSalt() { return salt; }
    public void setSalt(String salt) { this.salt = salt; }
    public String getHashClave() { return hashClave; }
    public void setHashClave(String hashClave) { this.hashClave = hashClave; }
    public Integer getJefeId() { return jefeId; }
    public void setJefeId(Integer jefeId) { this.jefeId = jefeId; }
}
