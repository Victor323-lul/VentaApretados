/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

import java.time.LocalDateTime;

/**
 *
 * @author victor
 */
public abstract class Movimiento {
    protected String sabor;
    protected int cantidad;
    protected double monto;
    protected LocalDateTime fechaHora; 
    
    protected Movimiento(String sabor, int cantidad, double monto){
        
        if(sabor == null || sabor.trim().isEmpty())
            throw new IllegalArgumentException("El sabor es obligatorio");
        if(cantidad <= 0)
            throw new IllegalArgumentException("La cantidad debe ser mayor a 0.");
        if(monto <= 0)
            throw new IllegalArgumentException("El monto no puede ser negativo");
        
        this.sabor = sabor.trim();
        
        this.cantidad = cantidad;
        
        this.monto = monto;
        
        this.fechaHora = LocalDateTime.now();
        
    }

    public String getSabor() {
        return sabor;
    }

    public void setSabor(String sabor) {
        this.sabor = sabor;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public double getMonto() {
        return monto;
    }

    public void setMonto(double monto) {
        this.monto = monto;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }
    
    public abstract double getImpactoBalance();
    public abstract String getResumen();
}
