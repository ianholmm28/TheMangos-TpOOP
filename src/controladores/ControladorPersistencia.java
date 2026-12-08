package controladores;

import estaciones.Estacion;
import estaciones.Traslado;
import personal.Operador;
import personal.Personal;
import personal.Tecnico;
import reclamos.Reclamo;
import reservas.Reserva;
import tarifas.Promocion;
import tarifas.Tarifa;
import usuarios.Usuario;
import vehiculos.OrdenMantenimiento;
import vehiculos.Vehiculo;
import viajes.Viaje;
import tarifas.CalculadorTarifa;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ControladorPersistencia {

    private CalculadorTarifa calculador;
    private Map<String, Usuario> usuarios;
    private Map<String, Estacion> estaciones;
    private Map<String, Vehiculo> vehiculos;
    private Map<String, Personal> personal;
    private Map<String, Tecnico> tecnicos;
    private Map<String, Operador> operadores;
    private List<Viaje> viajes;
    private List<Traslado> traslados;
    private List<OrdenMantenimiento> ordenes;
    private List<Reclamo> reclamos;
    private List<Reserva> reservas;

    public ControladorPersistencia(
            Map<String, Usuario> usuarios,
            Map<String, Estacion> estaciones,
            Map<String, Vehiculo> vehiculos,
            Map<String, Personal> personal,
            Map<String, Tecnico> tecnicos,
            Map<String, Operador> operadores,
            List<Viaje> viajes,
            List<Traslado> traslados,
            List<OrdenMantenimiento> ordenes,
            CalculadorTarifa calculador) {
        this(usuarios, estaciones, vehiculos, personal, tecnicos, operadores, viajes, traslados, ordenes, new ArrayList<Reclamo>(), new ArrayList<Reserva>(), calculador);
    }

    public ControladorPersistencia(
            Map<String, Usuario> usuarios,
            Map<String, Estacion> estaciones,
            Map<String, Vehiculo> vehiculos,
            Map<String, Personal> personal,
            Map<String, Tecnico> tecnicos,
            Map<String, Operador> operadores,
            List<Viaje> viajes,
            List<Traslado> traslados,
            List<OrdenMantenimiento> ordenes,
            List<Reclamo> reclamos,
            List<Reserva> reservas,
            CalculadorTarifa calculador) {
        this.usuarios = usuarios;
        this.estaciones = estaciones;
        this.vehiculos = vehiculos;
        this.personal = personal;
        this.tecnicos = tecnicos;
        this.operadores = operadores;
        this.viajes = viajes;
        this.traslados = traslados;
        this.ordenes = ordenes;
        this.reclamos = (reclamos != null) ? reclamos : new ArrayList<Reclamo>();
        this.reservas = (reservas != null) ? reservas : new ArrayList<Reserva>();
        this.calculador = calculador;
    }

    public void cargarDatos(){
        File archivo = new File("sistema.dat");
        if (!archivo.exists()){
            return;
        }
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream("sistema.dat"))){
            this.usuarios.putAll((Map<String, Usuario>) ois.readObject());
            this.estaciones.putAll((Map<String, Estacion>) ois.readObject());
            this.vehiculos.putAll((Map<String, Vehiculo>) ois.readObject());
            this.personal.putAll((Map<String, Personal>) ois.readObject());
            this.tecnicos.putAll((Map<String, Tecnico>) ois.readObject());
            this.operadores.putAll((Map<String, Operador>) ois.readObject());
            this.viajes.addAll((List<Viaje>) ois.readObject());
            this.traslados.addAll((List<Traslado>) ois.readObject());
            this.ordenes.addAll((List<OrdenMantenimiento>) ois.readObject());

            List<Tarifa> tarifas = (List<Tarifa>) ois.readObject();
            for (Tarifa tarifa : tarifas){
                this.calculador.agregarTarifa(tarifa);
            }
            try {
                List<Promocion> promociones = (List<Promocion>) ois.readObject();
                for (Promocion promocion : promociones) {
                    this.calculador.agregarPromocion(promocion);
                }
                this.reclamos.addAll((List<Reclamo>) ois.readObject());
                this.reservas.addAll((List<Reserva>) ois.readObject());
            } catch (EOFException e) {
                // Archivo guardado en una versión anterior sin promociones, reclamos o reservas
            }
        }
        catch (IOException | ClassNotFoundException e){
            System.out.println("Error de E/S: "+e.getMessage());
        }
    }

    public void guardarDatos(){
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("sistema.dat"))){
            oos.writeObject(this.usuarios);
            oos.writeObject(this.estaciones);
            oos.writeObject(this.vehiculos);
            oos.writeObject(this.personal);
            oos.writeObject(this.tecnicos);
            oos.writeObject(this.operadores);
            oos.writeObject(this.viajes);
            oos.writeObject(this.traslados);
            oos.writeObject(this.ordenes);
            oos.writeObject(this.calculador.getTarifas());
            oos.writeObject(this.calculador.getPromociones());
            oos.writeObject(this.reclamos);
            oos.writeObject(this.reservas);
        }
        catch (IOException e){
            System.out.println("Error de E/S: "+e.getMessage());
        }
    }
}
