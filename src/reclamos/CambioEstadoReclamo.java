package reclamos;

import enums.EstadoReclamo;

import java.io.Serializable;
import java.time.LocalDateTime;

public class CambioEstadoReclamo implements Serializable {
    private LocalDateTime fecha;
    private EstadoReclamo estado;
    private String observacion;

    public CambioEstadoReclamo(LocalDateTime fecha, EstadoReclamo estado, String observacion) {
        this.fecha = fecha;
        this.estado = estado;
        this.observacion = observacion;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public EstadoReclamo getEstado() {
        return estado;
    }

    public String getObservacion() {
        return observacion;
    }
}
