package tarifas;

import estaciones.Estacion;
import viajes.Viaje;

import java.io.Serializable;

public class PromocionRebalanceo implements Promocion, Serializable {

    private double porcentajeDescuento;
    private double umbralOrigenSaturado;
    private double umbralDestinoEscaso;

    public PromocionRebalanceo() {
        this(30.0, 0.80, 0.25);
    }

    public PromocionRebalanceo(double porcentajeDescuento) {
        this(porcentajeDescuento, 0.80, 0.25);
    }

    public PromocionRebalanceo(double porcentajeDescuento, double umbralOrigenSaturado, double umbralDestinoEscaso) {
        this.porcentajeDescuento = Math.max(0.0, Math.min(100.0, porcentajeDescuento));
        this.umbralOrigenSaturado = Math.max(0.0, Math.min(1.0, umbralOrigenSaturado));
        this.umbralDestinoEscaso = Math.max(0.0, Math.min(1.0, umbralDestinoEscaso));
    }

    @Override
    public boolean aplica(Viaje viaje) {
        if (viaje == null || viaje.getOrigen() == null || viaje.getDestino() == null) {
            return false;
        }
        Estacion origen = viaje.getOrigen();
        Estacion destino = viaje.getDestino();
        if (origen.getCodigo().equals(destino.getCodigo())) {
            return false;
        }
        boolean origenSaturado = origen.getCapacidadTotal() > 0 && origen.getOcupacion() >= this.umbralOrigenSaturado;
        boolean destinoEscaso = destino.getCapacidadTotal() > 0 && destino.getOcupacion() <= this.umbralDestinoEscaso;
        return origenSaturado || destinoEscaso;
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

    public double getUmbralOrigenSaturado() {
        return umbralOrigenSaturado;
    }

    public double getUmbralDestinoEscaso() {
        return umbralDestinoEscaso;
    }
}
