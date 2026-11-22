package reclamos;

import enums.EstadoReclamo;
import enums.PrioridadReclamo;
import enums.TipoReclamo;
import excepciones.ReglaNegocioException;
import personal.Operador;
import usuarios.Usuario;
import viajes.Viaje;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Reclamo implements Comparable<Reclamo>, Serializable {
    private int numero;
    private Usuario usuario;
    private Viaje viaje;
    private TipoReclamo tipo;
    private PrioridadReclamo prioridad;
    private EstadoReclamo estado;
    private String descripcion;
    private double montoReclamado;
    private LocalDateTime fechaApertura;
    private LocalDateTime fechaResolucion;
    private Operador operadorAsignado;
    private boolean escalado;
    private boolean aprobado;
    private List<CambioEstadoReclamo> historial;

    public Reclamo(int numero, Usuario usuario, Viaje viaje, TipoReclamo tipo, String descripcion, double montoReclamado, LocalDateTime fechaApertura) {
        this.numero = numero;
        this.usuario = usuario;
        this.viaje = viaje;
        this.tipo = tipo;
        this.prioridad = determinarPrioridad(tipo);
        this.estado = EstadoReclamo.ABIERTO;
        this.descripcion = descripcion;
        this.montoReclamado = montoReclamado;
        this.fechaApertura = fechaApertura;
        this.fechaResolucion = null;
        this.operadorAsignado = null;
        this.escalado = false;
        this.aprobado = false;
        this.historial = new ArrayList<>();
        this.historial.add(new CambioEstadoReclamo(fechaApertura, EstadoReclamo.ABIERTO, "Reclamo abierto: " + descripcion));
    }

    private PrioridadReclamo determinarPrioridad(TipoReclamo tipo) {
        if (tipo == TipoReclamo.FALLA_VEHICULO) {
            return PrioridadReclamo.ALTA;
        }
        if (tipo == TipoReclamo.COBRO_INDEBIDO) {
            return PrioridadReclamo.MEDIA;
        }
        return PrioridadReclamo.BAJA;
    }

    public void asignarA(Operador operador, LocalDateTime fecha) throws ReglaNegocioException {
        if (operador == null) {
            throw new ReglaNegocioException("Debe indicar un operador válido.");
        }
        if (this.estado != EstadoReclamo.ABIERTO) {
            throw new ReglaNegocioException("Solo se puede tomar en revisión un reclamo que está abierto.");
        }
        this.operadorAsignado = operador;
        this.estado = EstadoReclamo.EN_REVISION;
        this.historial.add(new CambioEstadoReclamo(fecha, EstadoReclamo.EN_REVISION, "Asignado a operador " + operador.getNombre()));
    }

    public void aprobar(String observacion, LocalDateTime fecha) throws ReglaNegocioException {
        if (this.estado != EstadoReclamo.EN_REVISION) {
            throw new ReglaNegocioException("El reclamo debe estar en revisión para poder aprobarlo.");
        }
        if (observacion == null || observacion.trim().isEmpty()) {
            throw new ReglaNegocioException("Debe ingresar una observación al aprobar el reclamo.");
        }
        this.estado = EstadoReclamo.APROBADO;
        this.aprobado = true;
        this.fechaResolucion = fecha;
        this.historial.add(new CambioEstadoReclamo(fecha, EstadoReclamo.APROBADO, observacion.trim()));
    }

    public void rechazar(String observacion, LocalDateTime fecha) throws ReglaNegocioException {
        if (this.estado != EstadoReclamo.EN_REVISION) {
            throw new ReglaNegocioException("El reclamo debe estar en revisión para poder rechazarlo.");
        }
        if (observacion == null || observacion.trim().isEmpty()) {
            throw new ReglaNegocioException("Debe ingresar una observación al rechazar el reclamo.");
        }
        this.estado = EstadoReclamo.RECHAZADO;
        this.fechaResolucion = fecha;
        this.historial.add(new CambioEstadoReclamo(fecha, EstadoReclamo.RECHAZADO, observacion.trim()));
    }

    public void reabrir(String motivo, LocalDateTime fecha) throws ReglaNegocioException {
        if (this.estado != EstadoReclamo.RECHAZADO) {
            throw new ReglaNegocioException("Solo se puede reabrir un reclamo que fue rechazado.");
        }
        if (motivo == null || motivo.trim().isEmpty()) {
            throw new ReglaNegocioException("Debe indicar el motivo de la reapertura.");
        }
        if (this.fechaResolucion != null && fecha.isAfter(this.fechaResolucion.plusDays(5))) {
            throw new ReglaNegocioException("El plazo de 5 días para reabrir el reclamo ya venció.");
        }
        this.estado = EstadoReclamo.ABIERTO;
        this.operadorAsignado = null;
        this.fechaResolucion = null;
        this.escalado = false;
        this.historial.add(new CambioEstadoReclamo(fecha, EstadoReclamo.ABIERTO, "Reabierto: " + motivo.trim()));
    }

    public void cerrar(String observacion, LocalDateTime fecha) throws ReglaNegocioException {
        if (this.estado != EstadoReclamo.APROBADO && this.estado != EstadoReclamo.RECHAZADO) {
            throw new ReglaNegocioException("Solo se puede cerrar un reclamo aprobado o rechazado.");
        }
        String detalle = (observacion != null && !observacion.trim().isEmpty()) ? observacion.trim() : "Reclamo cerrado.";
        this.estado = EstadoReclamo.CERRADO;
        this.historial.add(new CambioEstadoReclamo(fecha, EstadoReclamo.CERRADO, detalle));
    }

    public void escalar(LocalDateTime fecha) {
        if (this.escalado || this.estado != EstadoReclamo.ABIERTO) {
            return;
        }
        this.escalado = true;
        this.prioridad = PrioridadReclamo.ALTA;
        this.historial.add(new CambioEstadoReclamo(fecha, this.estado, "Reclamo escalado automáticamente por superar 24 hs sin atención."));
    }

    public LocalDateTime getFechaUltimaApertura() {
        for (int i = this.historial.size() - 1; i >= 0; i--) {
            CambioEstadoReclamo cambio = this.historial.get(i);
            if (cambio.getEstado() == EstadoReclamo.ABIERTO) {
                return cambio.getFecha();
            }
        }
        return this.fechaApertura;
    }

    public boolean estaPendiente() {
        return this.estado == EstadoReclamo.ABIERTO || this.estado == EstadoReclamo.EN_REVISION;
    }

    public boolean fueAprobado() {
        return this.aprobado;
    }

    @Override
    public int compareTo(Reclamo otro) {
        int cmpPrioridad = Integer.compare(this.prioridad.ordinal(), otro.prioridad.ordinal());
        if (cmpPrioridad != 0) {
            return cmpPrioridad;
        }
        int cmpFecha = this.fechaApertura.compareTo(otro.fechaApertura);
        if (cmpFecha != 0) {
            return cmpFecha;
        }
        return Integer.compare(this.numero, otro.numero);
    }

    public int getNumero() { return numero; }
    public Usuario getUsuario() { return usuario; }
    public Viaje getViaje() { return viaje; }
    public TipoReclamo getTipo() { return tipo; }
    public PrioridadReclamo getPrioridad() { return prioridad; }
    public EstadoReclamo getEstado() { return estado; }
    public String getDescripcion() { return descripcion; }
    public double getMontoReclamado() { return montoReclamado; }
    public LocalDateTime getFechaApertura() { return fechaApertura; }
    public LocalDateTime getFechaResolucion() { return fechaResolucion; }
    public Operador getOperadorAsignado() { return operadorAsignado; }
    public boolean isEscalado() { return escalado; }
    public List<CambioEstadoReclamo> getHistorial() { return new ArrayList<>(this.historial); }
}
