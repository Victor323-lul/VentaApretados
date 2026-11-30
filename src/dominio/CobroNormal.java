/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

/**
 *
 * @author victor
 */
public class CobroNormal implements ReglaCobro{

    @Override
    public double calcularTotal(Apretado apretado, int cantidad) {
        
        return apretado.getPrecioUnitario() * cantidad;
    }
    
}
