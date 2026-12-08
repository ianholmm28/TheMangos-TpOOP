package controladores;

import enums.EstadoReserva;
import enums.EstadoVehiculo;
import enums.TipoReserva;
import estaciones.Estacion;
import excepciones.ReglaNegocioException;
import excepciones.UsuarioNoEncontradoException;
import excepciones.VehiculoNoDisponibleException;
import reloj.Reloj;
import reservas.Reserva;
import tarifas.CalculadorTarifa;
import usuarios.Usuario;
import vehiculos.Electrico;
import vehiculos.Vehiculo;
import viajes.Viaje;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ControladorReservas {
    public static final int MAX_VENCIDAS_30_DIAS = 3;
    public static final int DIAS_PENALIZACION_RESERVA = 7;

    private Map<String, Usuario> usuarios;
    private Map<String, Estacion> estaciones;
    private List<Reserva> reservas;
    private List<Viaje> viajes;
    private List<String> avisosAlerta;
    private CalculadorTarifa calculador;
    private Reloj reloj;
    private int proximoNumeroReserva;

    public ControladorReservas(
            Map<String, Usuario> usuarios,
            Map<String, Estacion> estaciones,
            List<Reserva> reservas,
            List<Viaje> viajes,
            CalculadorTarifa calculador,
            Reloj reloj) {
        this(usuarios, estaciones, reservas, viajes, new ArrayList<String>(), calculador, reloj);
    }

    public ControladorReservas(
            Map<String, Usuario> usuarios,
            Map<String, Estacion> estaciones,
            List<Reserva> reservas,
            List<Viaje> viajes,
            List<String> avisosAlerta,
            CalculadorTarifa calculador,
            Reloj reloj) {
        this.usuarios = (usuarios != null) ? usuarios : new HashMap<>();
        this.estaciones = (estaciones != null) ? estaciones : new HashMap<>();
        this.reservas = (reservas != null) ? reservas : new ArrayList<>();
        this.viajes = (viajes != null) ? viajes : new ArrayList<>();
        this.avisosAlerta = (avisosAlerta != null) ? avisosAlerta : new ArrayList<>();
        this.calculador = calculador;
        this.reloj = reloj;
        this.proximoNumeroReserva = calcularProximoNumero();
    }

    private int calcularProximoNumero() {
        int max = 0;
        for (Reserva r : this.reservas) {
            if (r.getNumero() > max) {
                max = r.getNumero();
            }
        }
        return max + 1;
    }

    public Reserva reservarVehiculo(String documento, String codEstacion, String codVehiculo) throws ReglaNegocioException {
        return reservarVehiculo(documento, codEstacion, codVehiculo, TipoReserva.ESTANDAR);
    }

    public Reserva reservarVehiculo(String documento, String codEstacion, String codVehiculo, TipoReserva tipo) throws ReglaNegocioException {
        controlarReservasVencidas();

        Usuario usuario = buscarUsuario(documento);
        Estacion estacion = buscarEstacion(codEstacion);

        if (getReservaActiva(documento) != null) {
            throw new ReglaNegocioException("El usuario ya tiene una reserva activa.");
        }
        if (estaPenalizadoParaReservar(documento)) {
            throw new ReglaNegocioException("El usuario está suspendido para reservar por acumular 3 o más reservas vencidas.");
        }

        Vehiculo vehiculo = estacion.buscarVehiculo(codVehiculo);
        if (vehiculo == null || !vehiculo.estaDisponible()) {
            throw new VehiculoNoDisponibleException("El vehículo no está disponible en la estación: " + codVehiculo);
        }

        TipoReserva tipoFinal = (tipo != null) ? tipo : TipoReserva.ESTANDAR;
        double costoReserva = (tipoFinal == TipoReserva.EXTENDIDA) ? Reserva.COSTO_EXTENDIDA : 0.0;

        LocalDateTime ahora = this.reloj.ahora();
        usuario.verificarRenovacionPlan(YearMonth.from(ahora));
        double saldoMinimo = this.calculador.saldoMinimo(vehiculo.getTipo(), ahora.toLocalDate());
        usuario.verificarHabilitacion(saldoMinimo + costoReserva);

        if (costoReserva > 0) {
            usuario.getCuenta().debitar(costoReserva, "Reserva extendida vehículo " + vehiculo.getCodigo(), ahora);
        }

        vehiculo.setEstado(EstadoVehiculo.RESERVADO);
        Reserva nueva = new Reserva(this.proximoNumeroReserva++, usuario, estacion, vehiculo, tipoFinal, ahora);
        this.reservas.add(nueva);
        return nueva;
    }

    public void cancelarReserva(String documento) throws ReglaNegocioException {
        controlarReservasVencidas();
        buscarUsuario(documento);
        Reserva activa = getReservaActiva(documento);
        if (activa == null) {
            throw new ReglaNegocioException("El usuario no tiene una reserva activa para cancelar.");
        }
        activa.cancelar();
        restaurarEstadoVehiculo(activa.getVehiculo());
    }

    public Viaje retirarConReserva(String documento) throws ReglaNegocioException {
        controlarReservasVencidas();
        Usuario usuario = buscarUsuario(documento);
        Reserva activa = getReservaActiva(documento);
        if (activa == null) {
            throw new ReglaNegocioException("El usuario no tiene una reserva activa vigente.");
        }

        Estacion estacion = activa.getEstacion();
        Vehiculo vehiculo = activa.getVehiculo();
        if (estacion.buscarVehiculo(vehiculo.getCodigo()) == null || vehiculo.getEstado() != EstadoVehiculo.RESERVADO) {
            throw new VehiculoNoDisponibleException("El vehículo reservado ya no se encuentra disponible en la estación.");
        }

        LocalDateTime ahora = this.reloj.ahora();
        usuario.verificarRenovacionPlan(YearMonth.from(ahora));
        double saldoRequerido = this.calculador.saldoMinimo(vehiculo.getTipo(), ahora.toLocalDate());
        usuario.verificarHabilitacion(saldoRequerido);

        estacion.entregar(vehiculo.getCodigo());
        vehiculo.setEstado(EstadoVehiculo.EN_USO);

        if (estacion.necesitaRedistribucion()) {
            double porcentaje = estacion.getOcupacion() * 100;
            this.avisosAlerta.add("Alerta. La estación " + estacion.getCodigo() + " se encuentra al " + porcentaje + "% de ocupación.");
        }

        Viaje nuevoViaje = new Viaje(usuario, vehiculo, estacion, ahora);
        nuevoViaje.agregarPunto(estacion.getLatitud(), estacion.getLongitud(), ahora);
        usuario.iniciarViaje(nuevoViaje);
        this.viajes.add(nuevoViaje);
        activa.confirmar();
        return nuevoViaje;
    }

    public List<Reserva> controlarReservasVencidas() {
        List<Reserva> vencidas = new ArrayList<>();
        LocalDateTime ahora = this.reloj.ahora();
        for (Reserva reserva : this.reservas) {
            if (reserva.estaVencida(ahora)) {
                reserva.marcarVencida();
                restaurarEstadoVehiculo(reserva.getVehiculo());
                vencidas.add(reserva);
            }
        }
        return vencidas;
    }

    private void restaurarEstadoVehiculo(Vehiculo vehiculo) {
        if (vehiculo.getEstado() == EstadoVehiculo.FUERA_DE_SERVICIO) {
            return;
        }
        if (vehiculo.fallasUltimos30Dias(this.reloj.ahora()) >= 3) {
            vehiculo.enviarAReparacion();
        } else if (vehiculo instanceof Electrico && ((Electrico) vehiculo).getNivelBateria() < 15) {
            vehiculo.setEstado(EstadoVehiculo.BATERIA_BAJA);
        } else {
            vehiculo.setEstado(EstadoVehiculo.DISPONIBLE);
        }
    }

    public int reservasVencidasUltimos30Dias(String documento) {
        LocalDateTime limite = this.reloj.ahora().minusDays(30);
        int contador = 0;
        for (Reserva reserva : this.reservas) {
            if (reserva.getUsuario().getDocumento().equals(documento)
                    && reserva.getEstado() == EstadoReserva.VENCIDA
                    && !reserva.getVencimiento().isBefore(limite)) {
                contador++;
            }
        }
        return contador;
    }

    public boolean estaPenalizadoParaReservar(String documento) {
        if (reservasVencidasUltimos30Dias(documento) < MAX_VENCIDAS_30_DIAS) {
            return false;
        }
        LocalDateTime ultimaVencida = null;
        for (Reserva reserva : this.reservas) {
            if (reserva.getUsuario().getDocumento().equals(documento)
                    && reserva.getEstado() == EstadoReserva.VENCIDA) {
                if (ultimaVencida == null || reserva.getVencimiento().isAfter(ultimaVencida)) {
                    ultimaVencida = reserva.getVencimiento();
                }
            }
        }
        if (ultimaVencida == null) {
            return false;
        }
        return !this.reloj.ahora().isAfter(ultimaVencida.plusDays(DIAS_PENALIZACION_RESERVA));
    }

    public Reserva getReservaActiva(String documento) {
        for (Reserva reserva : this.reservas) {
            if (reserva.getUsuario().getDocumento().equals(documento) && reserva.estaActiva()) {
                return reserva;
            }
        }
        return null;
    }

    public Reserva buscarReserva(int numero) throws ReglaNegocioException {
        for (Reserva reserva : this.reservas) {
            if (reserva.getNumero() == numero) {
                return reserva;
            }
        }
        throw new ReglaNegocioException("No existe la reserva número: " + numero);
    }

    public Usuario buscarUsuario(String documento) throws UsuarioNoEncontradoException {
        Usuario u = this.usuarios.get(documento);
        if (u == null) {
            throw new UsuarioNoEncontradoException("No existe el usuario con documento: " + documento);
        }
        return u;
    }

    public Estacion buscarEstacion(String codigo) throws ReglaNegocioException {
        Estacion e = this.estaciones.get(codigo);
        if (e == null) {
            throw new ReglaNegocioException("No existe la estación: " + codigo);
        }
        return e;
    }

    public List<Reserva> getReservas() {
        return new ArrayList<>(this.reservas);
    }

    public List<Reserva> getReservasUsuario(String documento) {
        List<Reserva> resultado = new ArrayList<>();
        for (Reserva reserva : this.reservas) {
            if (reserva.getUsuario().getDocumento().equals(documento)) {
                resultado.add(reserva);
            }
        }
        return resultado;
    }
}
