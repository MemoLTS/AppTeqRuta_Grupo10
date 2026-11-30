package cl.teqruta.usuarios.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;

/**
 * Entidad JPA: tabla "vehiculos". Cada vehiculo pertenece a un usuario (usuarioId), puede registrar el ultimo usuario que lo uso (opcional) y un costo extra por kg.
 * La regla "combustible por km <= transporte por km" tambien esta como restriccion CHECK de la base.
 */
@Entity
@Table(name = "vehiculos")
@Check(constraints = "costo_combustible_por_km_clp <= costo_transporte_por_km_clp")
public class Vehiculo {

    @Id
    private Integer id;

    @Column(nullable = false)
    private Integer usuarioId;

    @Column(nullable = false, unique = true, length = 10)
    private String patente;

    @Column(nullable = false)
    private String descripcion;

    /** EMPRESA o PARTICULAR */
    @Column(nullable = false, length = 20)
    private String tipo;

    @Column(nullable = false)
    private double costoCombustiblePorKmClp;

    @Column(nullable = false)
    private double costoTransportePorKmClp;

    /** Recargo por peso: CLP por kilogramo de carga (0 si no aplica). */
    @Column(nullable = false)
    private double costoExtraPorKgClp = 0.0;

    /** Ultimo usuario que uso el vehiculo (opcional). */
    @Column
    private Integer ultimoUsuarioId;

    @Column(nullable = false)
    private boolean activo = true;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Integer usuarioId) { this.usuarioId = usuarioId; }
    public String getPatente() { return patente; }
    public void setPatente(String patente) { this.patente = patente; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public double getCostoCombustiblePorKmClp() { return costoCombustiblePorKmClp; }
    public void setCostoCombustiblePorKmClp(double v) { this.costoCombustiblePorKmClp = v; }
    public double getCostoTransportePorKmClp() { return costoTransportePorKmClp; }
    public void setCostoTransportePorKmClp(double v) { this.costoTransportePorKmClp = v; }
    public double getCostoExtraPorKgClp() { return costoExtraPorKgClp; }
    public void setCostoExtraPorKgClp(double v) { this.costoExtraPorKgClp = v; }
    public Integer getUltimoUsuarioId() { return ultimoUsuarioId; }
    public void setUltimoUsuarioId(Integer ultimoUsuarioId) { this.ultimoUsuarioId = ultimoUsuarioId; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
