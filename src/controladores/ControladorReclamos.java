package controladores;

import enums.EstadoReclamo;
import enums.EstadoVehiculo;
import enums.EstadoViaje;
import enums.TipoReclamo;
import excepciones.ReglaNegocioException;
import excepciones.UsuarioNoEncontradoException;
import personal.Operador;
import reclamos.Reclamo;
import reloj.Reloj;
import usuarios.Usuario;
import vehiculos.Vehiculo;
import viajes.Viaje;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ControladorReclamos {
    public static final int MAX_RECLAMOS_EN_REVISION_OPERADOR = 5;

    private Map<String, Usuario> usuarios;
    private Map<String, Operador> operadores;
    private List<Reclamo> reclamos;
    private List<String> avisosEscalamiento;
    private Reloj reloj;
    private int proximoNumeroReclamo;

    public ControladorReclamos(
            Map<String, Usuario> usuarios,
            Map<String, Operador> operadores,
            List<Reclamo> reclamos,
            Reloj reloj) {
        this.usuarios = (usuarios != null) ? usuarios : new HashMap<>();
        this.operadores = (operadores != null) ? operadores : new HashMap<>();
        this.reclamos = (reclamos != null) ? reclamos : new ArrayList<>();
        this.avisosEscalamiento = new ArrayList<>();
        this.reloj = reloj;
        this.proximoNumeroReclamo = calcularProximoNumero();
    }

    private int calcularProximoNumero() {
        int max = 0;
        for (Reclamo r : this.reclamos) {
            if (r.getNumero() > max) {
                max = r.getNumero();
            }
        }
        return max + 1;
    }

    public Reclamo presentarReclamo(String documento, Viaje viaje, TipoReclamo tipo, String descripcion, double montoReclamado) throws ReglaNegocioException {
        Usuario usuario = buscarUsuario(documento);
        if (viaje == null) {
            throw new ReglaNegocioException("Debe seleccionar un viaje válido.");
        }
        if (!viaje.getUsuario().getDocumento().equals(usuario.getDocumento())) {
            throw new ReglaNegocioException("El viaje seleccionado no pertenece al usuario.");
        }
        if (viaje.getEstado() != EstadoViaje.CERRADO) {
            throw new ReglaNegocioException("Solo se pueden presentar reclamos sobre viajes cerrados.");
        }
        if (tipo == null) {
            throw new ReglaNegocioException("Debe indicar el tipo de reclamo.");
        }
        if (descripcion == null || descripcion.trim().isEmpty()) {
            throw new ReglaNegocioException("La descripción del reclamo no puede estar vacía.");
        }
        if (montoReclamado <= 0 || montoReclamado > viaje.getImporte()) {
            throw new ReglaNegocioException("El monto reclamado debe ser mayor a cero y no superar el importe del viaje.");
        }
        for (Reclamo existente : this.reclamos) {
            if (existente.getViaje().equals(viaje) && (existente.estaPendiente() || existente.fueAprobado())) {
                throw new ReglaNegocioException("El viaje ya tiene un reclamo pendiente o aprobado.");
            }
        }

        Reclamo nuevo = new Reclamo(this.proximoNumeroReclamo++, usuario, viaje, tipo, descripcion.trim(), montoReclamado, this.reloj.ahora());
        this.reclamos.add(nuevo);
        return nuevo;
    }

    public void tomarEnRevision(int numeroReclamo, String legajoOperador) throws ReglaNegocioException {
        Reclamo reclamo = buscarReclamo(numeroReclamo);
        Operador operador = buscarOperador(legajoOperador);

        int enRevision = 0;
        for (Reclamo r : this.reclamos) {
            if (r.getEstado() == EstadoReclamo.EN_REVISION && r.getOperadorAsignado() != null && r.getOperadorAsignado().getLegajo().equals(operador.getLegajo())) {
                enRevision++;
            }
        }
        if (enRevision >= MAX_RECLAMOS_EN_REVISION_OPERADOR) {
            throw new ReglaNegocioException("El operador ya tiene " + MAX_RECLAMOS_EN_REVISION_OPERADOR + " reclamos en revisión simultáneos.");
        }

        reclamo.asignarA(operador, this.reloj.ahora());
    }

    public void aprobarReclamo(int numeroReclamo, String observacion) throws ReglaNegocioException {
        Reclamo reclamo = buscarReclamo(numeroReclamo);
        LocalDateTime ahora = this.reloj.ahora();
        reclamo.aprobar(observacion, ahora);

        Viaje viaje = reclamo.getViaje();
        String motivoAjuste = "Reintegro reclamo #" + reclamo.getNumero() + ": " + observacion.trim();
        viaje.agregarNotaAjuste(ahora, motivoAjuste, reclamo.getMontoReclamado());
        viaje.getUsuario().getCuenta().ajustar(reclamo.getMontoReclamado(), "Nota de ajuste: " + motivoAjuste, ahora);
        if (viaje.getUsuario().getCuenta().getSaldo() >= 0) {
            viaje.getUsuario().rehabilitar();
        }

        if (reclamo.getTipo() == TipoReclamo.FALLA_VEHICULO) {
            Vehiculo vehiculo = viaje.getVehiculo();
            if (vehiculo.getEstado() != EstadoVehiculo.FUERA_DE_SERVICIO) {
                vehiculo.registrarFalla("Reclamo #" + reclamo.getNumero() + ": " + reclamo.getDescripcion(), ahora);
                if (vehiculo.fallasUltimos30Dias(ahora) >= 3 && vehiculo.getEstado() != EstadoVehiculo.EN_USO) {
                    vehiculo.enviarAReparacion();
                }
            }
        }
    }

    public void rechazarReclamo(int numeroReclamo, String observacion) throws ReglaNegocioException {
        Reclamo reclamo = buscarReclamo(numeroReclamo);
        reclamo.rechazar(observacion, this.reloj.ahora());
    }

    public void reabrirReclamo(int numeroReclamo, String documento, String motivo) throws ReglaNegocioException {
        Reclamo reclamo = buscarReclamo(numeroReclamo);
        if (!reclamo.getUsuario().getDocumento().equals(documento)) {
            throw new ReglaNegocioException("Solo el usuario titular del reclamo puede reabrirlo.");
        }
        reclamo.reabrir(motivo, this.reloj.ahora());
    }

    public void cerrarReclamo(int numeroReclamo, String observacion) throws ReglaNegocioException {
        Reclamo reclamo = buscarReclamo(numeroReclamo);
        reclamo.cerrar(observacion, this.reloj.ahora());
    }

    public List<Reclamo> controlarReclamosVencidos() {
        List<Reclamo> afectados = new ArrayList<>();
        LocalDateTime ahora = this.reloj.ahora();
        for (Reclamo reclamo : this.reclamos) {
            if (reclamo.getEstado() == EstadoReclamo.ABIERTO && !reclamo.isEscalado()) {
                long horas = Duration.between(reclamo.getFechaUltimaApertura(), ahora).toHours();
                if (horas >= 24) {
                    reclamo.escalar(ahora);
                    this.avisosEscalamiento.add("Alerta. El reclamo #" + reclamo.getNumero() + " superó las 24 hs sin atención y fue escalado al administrador.");
                    afectados.add(reclamo);
                }
            } else if (reclamo.getEstado() == EstadoReclamo.RECHAZADO && reclamo.getFechaResolucion() != null) {
                if (ahora.isAfter(reclamo.getFechaResolucion().plusDays(5))) {
                    try {
                        reclamo.cerrar("Cierre automático tras vencer el plazo de 5 días para reabrir.", ahora);
                        afectados.add(reclamo);
                    } catch (ReglaNegocioException e) {
                        // No ocurre porque se valida el estado RECHAZADO
                    }
                }
            }
        }
        return afectados;
    }

    public Reclamo buscarReclamo(int numero) throws ReglaNegocioException {
        for (Reclamo reclamo : this.reclamos) {
            if (reclamo.getNumero() == numero) {
                return reclamo;
            }
        }
        throw new ReglaNegocioException("No existe el reclamo número: " + numero);
    }

    public Operador buscarOperador(String legajo) throws ReglaNegocioException {
        Operador operador = this.operadores.get(legajo);
        if (operador == null) {
            throw new ReglaNegocioException("No se encontró el operador con legajo: " + legajo);
        }
        return operador;
    }

    public Usuario buscarUsuario(String documento) throws UsuarioNoEncontradoException {
        Usuario usuario = this.usuarios.get(documento);
        if (usuario == null) {
            throw new UsuarioNoEncontradoException("No existe el usuario con documento: " + documento);
        }
        return usuario;
    }

    public List<Reclamo> getReclamos() {
        List<Reclamo> resultado = new ArrayList<>(this.reclamos);
        Collections.sort(resultado);
        return resultado;
    }

    public List<Reclamo> getReclamosPendientes() {
        List<Reclamo> pendientes = new ArrayList<>();
        for (Reclamo reclamo : this.reclamos) {
            if (reclamo.estaPendiente()) {
                pendientes.add(reclamo);
            }
        }
        Collections.sort(pendientes);
        return pendientes;
    }

    public List<Reclamo> getReclamosUsuario(String documento) {
        List<Reclamo> delUsuario = new ArrayList<>();
        for (Reclamo reclamo : this.reclamos) {
            if (reclamo.getUsuario().getDocumento().equals(documento)) {
                delUsuario.add(reclamo);
            }
        }
        Collections.sort(delUsuario);
        return delUsuario;
    }

    public List<String> getAvisosEscalamiento() {
        return new ArrayList<>(this.avisosEscalamiento);
    }
}
