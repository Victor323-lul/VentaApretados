/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dominio;

/**
 *
 * @author victor
 */
public class PerdidaMerma extends Movimiento{

    private String motivo;
    public PerdidaMerma(String sabor, int cantidad, double monto, String motivo) {
        super(sabor, cantidad, monto);
         if(motivo == null || motivo.trim().isEmpty())
             throw new IllegalArgumentException("El motivo debe existir.");
         
         this.motivo = motivo.trim();
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        if (motivo == null || motivo.trim().isEmpty()) {
            throw new IllegalArgumentException("El motivo debe existir.");
        }
        this.motivo = motivo.trim();
    }

    @Override
    public double getImpactoBalance() {
        
        return -monto;
         }

    @Override
    public String getResumen() {
        return String.format("Pérdida de %d x %s (-₡%,.2f) — Motivo: %s", cantidad, sabor, monto, motivo);
    }
    
}
