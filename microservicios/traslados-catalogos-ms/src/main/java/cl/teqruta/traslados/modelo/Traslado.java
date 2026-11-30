package cl.teqruta.traslados.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import org.hibernate.annotations.Check;

/**
 * Entidad JPA: tabla "traslados". Se guardan las columnas para consultar (patente, origen, destino, estado)
 * y el traslado completo tal como lo envio la app en "cuerpo" (JSON), incluido el calculo de costo.
 */
@Entity
@Table(name = "traslados")
@IdClass(TrasladoId.class)
@Check(constraints = "estado IN ('PENDIENTE_VALIDACION','VALIDADO','RECHAZADO')")
public class Traslado {

    @Id
    private Integer tecnicoId;
    @Id
    private Integer idLocal;

    @Column(nullable = false, length = 10)
    private String patente;
    @Column(nullable = false)
    private Integer origenId;
    @Column(nullable = false)
    private Integer destinoId;
    @Column(nullable = false, length = 30)
    private String estado;
    @Column(nullable = false, length = 20000)
    private String cuerpo;
    @Column(nullable = false)
    private long actualizadoMs;

    public Integer getTecnicoId() { return tecnicoId; }
    public void setTecnicoId(Integer tecnicoId) { this.tecnicoId = tecnicoId; }
    public Integer getIdLocal() { return idLocal; }
    public void setIdLocal(Integer idLocal) { this.idLocal = idLocal; }
    public String getPatente() { return patente; }
    public void setPatente(String patente) { this.patente = patente; }
    public Integer getOrigenId() { return origenId; }
    public void setOrigenId(Integer origenId) { this.origenId = origenId; }
    public Integer getDestinoId() { return destinoId; }
    public void setDestinoId(Integer destinoId) { this.destinoId = destinoId; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getCuerpo() { return cuerpo; }
    public void setCuerpo(String cuerpo) { this.cuerpo = cuerpo; }
    public long getActualizadoMs() { return actualizadoMs; }
    public void setActualizadoMs(long actualizadoMs) { this.actualizadoMs = actualizadoMs; }
}
