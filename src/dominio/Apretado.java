/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

/**
 * Clase de apretados, contiene informacion de los apretados 
 * 
 * @author victor Martinez
 * @version 1.0
 */
public class Apretado {
    private String sabor;
    private double precioUnitario; 
    private int cantidadDisponible;

    public Apretado(String sabor, double precioUnitario, int cantidadDisponible) {
        this.sabor = sabor;
        this.precioUnitario = precioUnitario;
        this.cantidadDisponible = cantidadDisponible;
    }

    public String getSabor() {
        return sabor;
    }

    public void setSabor(String sabor) {
        this.sabor = sabor;
    }

    public double getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(double precioUnitario) {
        this.precioUnitario = precioUnitario;
    }

    public int getCantidadDisponible() {
        return cantidadDisponible;
    }

    public void setCantidadDisponible(int cantidadDisponible) {
        this.cantidadDisponible = cantidadDisponible;
    }

    @Override
    public String toString() {
        return "Apretado{" + "sabor=" + sabor + ", precioUnitario=" + precioUnitario + ", cantidadDisponible=" + cantidadDisponible + '}';
    }
    
    
    public boolean hayCantidad(int cantidad){
        return cantidad >= 0  && this.cantidadDisponible >= cantidad;
    }
    
     public void descontar(int cantidad){
         if((this.cantidadDisponible - cantidad)< 0){
             return;
         }
         this.cantidadDisponible -= cantidad;
     }
     
     public void reabastecer(int cantidad){
         setCantidadDisponible(this.cantidadDisponible + cantidad);
     }
    
    
}
