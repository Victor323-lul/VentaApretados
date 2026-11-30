/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

/**
 *
 * @author victor
 */
public class IngresoVenta extends Movimiento{

    public IngresoVenta(String sabor, int cantidad, double monto) {
        super(sabor, cantidad, monto);
    }

    @Override
    public double getImpactoBalance() {
        return monto;
    }

    @Override
    public String getResumen() {
        return String.format("Venta de %d x %s (+₡%,.2f)", cantidad, sabor, monto);
    }
    
}
