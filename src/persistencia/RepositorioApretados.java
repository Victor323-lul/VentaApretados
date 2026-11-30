/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package persistencia;

import dominio.Apretado;
import dominio.Movimiento;
import java.util.List;

/**
 * Contrato de persistencia para el inventario de sabores y el historial de movimientos.
 *
 * @author victor
 */
public interface RepositorioApretados {

    void guardar(List<Apretado> inventario, List<Movimiento> movimientos);

    List<Apretado> cargarInventario();

    List<Movimiento> cargarMovimientos();
}
