package tarifas;

import viajes.Viaje;

import java.io.Serializable;
import java.time.DayOfWeek;

public class PromocionFinDeSemana implements Promocion, Serializable {

    private double porcentajeDescuento;

    public PromocionFinDeSemana() {
        this(25.0);
    }

    public PromocionFinDeSemana(double porcentajeDescuento) {
        this.porcentajeDescuento = Math.max(0.0, Math.min(100.0, porcentajeDescuento));
    }

    @Override
    public boolean aplica(Viaje viaje) {
        if (viaje == null || viaje.getInicio() == null) {
            return false;
        }
        DayOfWeek dia = viaje.getInicio().getDayOfWeek();
        return dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY;
    }

    @Override
    public double calcularDescuento(Viaje viaje, Tarifa tarifa) {
        if (!aplica(viaje) || tarifa == null) {
            return 0.0;
        }
        double base = tarifa.calcularBase(viaje.getMinutosCobrables());
        return base * (this.porcentajeDescuento / 100.0);
    }

    public double getPorcentajeDescuento() {
        return porcentajeDescuento;
    }
}
