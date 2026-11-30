/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

/**
 *
 * @author victor
 */
public class CobroPromocion implements ReglaCobro {

    private int cantidadPromo;
    private double precioPromo;

    public CobroPromocion(int cantidadPromo, double precioPromo) {
        if (cantidadPromo <= 0) {
            throw new IllegalArgumentException("La cantidad mínima de la promoción debe ser mayor a 0.");
        }
        if (precioPromo <= 0) {
            throw new IllegalArgumentException("El precio promocional debe ser mayor a 0.");
        }
        this.cantidadPromo = cantidadPromo;
        this.precioPromo = precioPromo;
    }

    public int getCantidadPromo() {
        return cantidadPromo;
    }

    public double getPrecioPromo() {
        return precioPromo;
    }

    @Override
    public double calcularTotal(Apretado apretado, int cantidad) {
        if (cantidad < cantidadPromo) {
            throw new IllegalArgumentException(
                    "Esta promoción requiere llevar al menos " + cantidadPromo + " unidades."
            );
        }

        return precioPromo * cantidad;
    }

}
