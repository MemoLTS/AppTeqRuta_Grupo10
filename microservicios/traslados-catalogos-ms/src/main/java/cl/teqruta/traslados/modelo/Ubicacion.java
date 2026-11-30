package cl.teqruta.traslados.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Entidad JPA: tabla "ubicaciones" (la sede de TeqRuta y los clientes). */
@Entity
@Table(name = "ubicaciones")
public class Ubicacion {

    @Id
    private Integer id;
    @Column(nullable = false, unique = true)
    private String nombre;
    @Column(nullable = false)
    private String ciudad;
    @Column(nullable = false)
    private String direccion;
    /** SEDE o CLIENTE */
    @Column(nullable = false, length = 20)
    private String tipo;
    @Column(nullable = false)
    private boolean activa = true;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public boolean isActiva() { return activa; }
    public void setActiva(boolean activa) { this.activa = activa; }
}
