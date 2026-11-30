package cl.teqruta.traslados.modelo;

import java.io.Serializable;
import java.util.Objects;

/** Llave compuesta de un traslado: (tecnicoId, idLocal). Por eso reenviar el mismo traslado no lo duplica. */
public class TrasladoId implements Serializable {

    private Integer tecnicoId;
    private Integer idLocal;

    public TrasladoId() {
    }

    public TrasladoId(Integer tecnicoId, Integer idLocal) {
        this.tecnicoId = tecnicoId;
        this.idLocal = idLocal;
    }

    public Integer getTecnicoId() { return tecnicoId; }
    public Integer getIdLocal() { return idLocal; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TrasladoId otro)) return false;
        return Objects.equals(tecnicoId, otro.tecnicoId) && Objects.equals(idLocal, otro.idLocal);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tecnicoId, idLocal);
    }
}
