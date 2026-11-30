package cl.teqruta.traslados.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;

/** Entidad JPA: tabla "tramos" (distancia y peaje oficiales entre dos ubicaciones; vale en ambos sentidos). */
@Entity
@Table(name = "tramos")
@Check(constraints = "origen_id <> destino_id AND distancia_km > 0 AND peaje_clp >= 0")
public class Tramo {

    @Id
    private Integer id;
    @Column(nullable = false)
    private Integer origenId;
    @Column(nullable = false)
    private Integer destinoId;
    @Column(nullable = false)
    private double distanciaKm;
    @Column(nullable = false)
    private int peajeClp;
    @Column(nullable = false)
    private boolean activo = true;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getOrigenId() { return origenId; }
    public void setOrigenId(Integer origenId) { this.origenId = origenId; }
    public Integer getDestinoId() { return destinoId; }
    public void setDestinoId(Integer destinoId) { this.destinoId = destinoId; }
    public double getDistanciaKm() { return distanciaKm; }
    public void setDistanciaKm(double distanciaKm) { this.distanciaKm = distanciaKm; }
    public int getPeajeClp() { return peajeClp; }
    public void setPeajeClp(int peajeClp) { this.peajeClp = peajeClp; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
