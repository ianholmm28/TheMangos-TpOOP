package reservas;

import enums.EstadoReserva;
import enums.TipoReserva;
import estaciones.Estacion;
import excepciones.ReglaNegocioException;
import usuarios.Usuario;
import vehiculos.Vehiculo;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Reserva implements Serializable {
    public static final int MINUTOS_ESTANDAR = 15;
    public static final int MINUTOS_EXTENDIDA = 45;
    public static final double COSTO_EXTENDIDA = 500.0;

    private int numero;
    private Usuario usuario;
    private Estacion estacion;
    private Vehiculo vehiculo;
    private TipoReserva tipo;
    private LocalDateTime inicio;
    private LocalDateTime vencimiento;
    private EstadoReserva estado;
    private double costo;

    public Reserva(int numero, Usuario usuario, Estacion estacion, Vehiculo vehiculo, LocalDateTime inicio) {
        this(numero, usuario, estacion, vehiculo, TipoReserva.ESTANDAR, inicio);
    }

    public Reserva(int numero, Usuario usuario, Estacion estacion, Vehiculo vehiculo, TipoReserva tipo, LocalDateTime inicio) {
        this.numero = numero;
        this.usuario = usuario;
        this.estacion = estacion;
        this.vehiculo = vehiculo;
        this.tipo = (tipo != null) ? tipo : TipoReserva.ESTANDAR;
        this.inicio = inicio;
        if (this.tipo == TipoReserva.EXTENDIDA) {
            this.vencimiento = inicio.plusMinutes(MINUTOS_EXTENDIDA);
            this.costo = COSTO_EXTENDIDA;
        } else {
            this.vencimiento = inicio.plusMinutes(MINUTOS_ESTANDAR);
            this.costo = 0.0;
        }
        this.estado = EstadoReserva.ACTIVA;
    }

    public boolean estaActiva() {
        return this.estado == EstadoReserva.ACTIVA;
    }

    public boolean estaVencida(LocalDateTime ahora) {
        return this.estado == EstadoReserva.ACTIVA && ahora != null && ahora.isAfter(this.vencimiento);
    }

    public void confirmar() throws ReglaNegocioException {
        if (!estaActiva()) {
            throw new ReglaNegocioException("Solo se puede confirmar una reserva activa.");
        }
        this.estado = EstadoReserva.CONFIRMADA;
    }

    public void cancelar() throws ReglaNegocioException {
        if (!estaActiva()) {
            throw new ReglaNegocioException("Solo se puede cancelar una reserva activa.");
        }
        this.estado = EstadoReserva.CANCELADA;
    }

    public void marcarVencida() {
        if (estaActiva()) {
            this.estado = EstadoReserva.VENCIDA;
        }
    }

    public int getNumero() { return numero; }
    public Usuario getUsuario() { return usuario; }
    public Estacion getEstacion() { return estacion; }
    public Vehiculo getVehiculo() { return vehiculo; }
    public TipoReserva getTipo() { return tipo; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getVencimiento() { return vencimiento; }
    public EstadoReserva getEstado() { return estado; }
    public double getCosto() { return costo; }
}
