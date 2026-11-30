/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package bussiness;

import dominio.Apretado;
import dominio.CobroNormal;
import dominio.IngresoVenta;
import dominio.Movimiento;
import dominio.PerdidaMerma;
import dominio.ReglaCobro;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import persistencia.RepositorioApretados;

/**
 * Servicio encargado de gestionar el inventario de apretados,
 * las reglas de cobro y el historial de movimientos.
 *
 * @author victor
 */
public class GestorApretado {

    private List<Apretado> inventario;
    private List<Movimiento> movimientos;
    private ReglaCobro reglaCobro;
    private RepositorioApretados repositorio;

    public GestorApretado() {
        this(new CobroNormal(), null);
    }

    public GestorApretado(ReglaCobro reglaCobro) {
        this(reglaCobro, null);
    }

    public GestorApretado(RepositorioApretados repositorio) {
        this(new CobroNormal(), repositorio);
    }

    public GestorApretado(ReglaCobro reglaCobro, RepositorioApretados repositorio) {
        if (reglaCobro == null) {
            throw new IllegalArgumentException("La regla de cobro no puede ser nula.");
        }
        this.inventario = new ArrayList<>();
        this.movimientos = new ArrayList<>();
        this.reglaCobro = reglaCobro;
        this.repositorio = repositorio;
    }

    public RepositorioApretados getRepositorio() {
        return repositorio;
    }

    public void setRepositorio(RepositorioApretados repositorio) {
        this.repositorio = repositorio;
    }

    public void guardar() {
        if (repositorio == null) {
            throw new IllegalStateException("No se ha configurado un repositorio de persistencia.");
        }
        guardar(repositorio);
    }

    public void guardar(RepositorioApretados repo) {
        if (repo == null) {
            throw new IllegalArgumentException("El repositorio no puede ser nulo.");
        }
        repo.guardar(inventario, movimientos);
    }

    public void cargar() {
        if (repositorio == null) {
            throw new IllegalStateException("No se ha configurado un repositorio de persistencia.");
        }
        cargar(repositorio);
    }

    public void cargar(RepositorioApretados repo) {
        if (repo == null) {
            throw new IllegalArgumentException("El repositorio no puede ser nulo.");
        }
        cargarDatos(repo.cargarInventario(), repo.cargarMovimientos());
    }

    public void cargarDatos(List<Apretado> inventarioCargado, List<Movimiento> movimientosCargados) {
        if (inventarioCargado == null || movimientosCargados == null) {
            throw new IllegalArgumentException("Las listas cargadas no pueden ser nulas.");
        }
        this.inventario.clear();
        for (Apretado apretado : inventarioCargado) {
            agregarSabor(apretado);
        }
        this.movimientos.clear();
        this.movimientos.addAll(movimientosCargados);
    }

    public List<Apretado> getInventario() {
        return Collections.unmodifiableList(inventario);
    }

    public List<Movimiento> getMovimientos() {
        return Collections.unmodifiableList(movimientos);
    }

    public List<Movimiento> getHistorial() {
        return Collections.unmodifiableList(movimientos);
    }

    public ReglaCobro getReglaCobro() {
        return reglaCobro;
    }

    public void setReglaCobro(ReglaCobro reglaCobro) {
        if (reglaCobro == null) {
            throw new IllegalArgumentException("La regla de cobro no puede ser nula.");
        }
        this.reglaCobro = reglaCobro;
    }

    public Apretado buscarSabor(String sabor) {
        if (sabor == null || sabor.trim().isEmpty()) {
            return null;
        }
        String saborBuscado = sabor.trim();
        for (Apretado apretado : inventario) {
            if (apretado.getSabor().equalsIgnoreCase(saborBuscado)) {
                return apretado;
            }
        }
        return null;
    }

    public void agregarSabor(String sabor, double precioUnitario, int cantidadDisponible) {
        if (sabor == null || sabor.trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        if (precioUnitario <= 0) {
            throw new IllegalArgumentException("El precio unitario debe ser mayor a 0.");
        }
        if (cantidadDisponible < 0) {
            throw new IllegalArgumentException("La cantidad inicial no puede ser negativa.");
        }
        agregarSabor(new Apretado(sabor.trim(), precioUnitario, cantidadDisponible));
    }

    public void agregarSabor(Apretado nuevo) {
        if (nuevo == null) {
            throw new IllegalArgumentException("El apretado no puede ser nulo.");
        }
        if (nuevo.getSabor() == null || nuevo.getSabor().trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        if (nuevo.getPrecioUnitario() <= 0) {
            throw new IllegalArgumentException("El precio unitario debe ser mayor a 0.");
        }
        if (nuevo.getCantidadDisponible() < 0) {
            throw new IllegalArgumentException("La cantidad inicial no puede ser negativa.");
        }
        String saborLimpio = nuevo.getSabor().trim();
        if (buscarSabor(saborLimpio) != null) {
            throw new IllegalArgumentException("Ya existe un apretado registrado con el sabor: " + saborLimpio);
        }
        nuevo.setSabor(saborLimpio);
        inventario.add(nuevo);
    }

    public boolean eliminarSabor(String sabor) {
        if (sabor == null || sabor.trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        String buscado = sabor.trim();
        for (int i = 0; i < inventario.size(); i++) {
            if (inventario.get(i).getSabor().equalsIgnoreCase(buscado)) {
                inventario.remove(i);
                return true;
            }
        }
        throw new IllegalArgumentException("No existe el sabor: " + buscado);
    }

    public IngresoVenta vender(String sabor, int cantidad) {
        if (sabor == null || sabor.trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad a vender debe ser mayor a 0.");
        }
        Apretado apretado = buscarSabor(sabor);
        if (apretado == null) {
            throw new IllegalArgumentException("No existe el sabor: " + sabor.trim());
        }
        if (!apretado.hayCantidad(cantidad)) {
            throw new IllegalArgumentException(
                    "Stock insuficiente para " + apretado.getSabor()
                    + ". Disponible: " + apretado.getCantidadDisponible()
            );
        }

        double monto = reglaCobro.calcularTotal(apretado, cantidad);
        IngresoVenta venta = new IngresoVenta(apretado.getSabor(), cantidad, monto);
        apretado.descontar(cantidad);
        movimientos.add(venta);
        return venta;
    }

    public void reabastecer(String sabor, int cantidad) {
        if (sabor == null || sabor.trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad a reabastecer debe ser mayor a 0.");
        }
        Apretado apretado = buscarSabor(sabor);
        if (apretado == null) {
            throw new IllegalArgumentException("No existe el sabor: " + sabor.trim());
        }
        apretado.reabastecer(cantidad);
    }

    public PerdidaMerma registrarPerdida(String sabor, int cantidad, String motivo) {
        if (sabor == null || sabor.trim().isEmpty()) {
            throw new IllegalArgumentException("El sabor es obligatorio.");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad de pérdida debe ser mayor a 0.");
        }
        if (motivo == null || motivo.trim().isEmpty()) {
            throw new IllegalArgumentException("El motivo de la pérdida es obligatorio.");
        }
        Apretado apretado = buscarSabor(sabor);
        if (apretado == null) {
            throw new IllegalArgumentException("No existe el sabor: " + sabor.trim());
        }
        if (!apretado.hayCantidad(cantidad)) {
            throw new IllegalArgumentException(
                    "Stock insuficiente para registrar pérdida de " + apretado.getSabor()
                    + ". Disponible: " + apretado.getCantidadDisponible()
            );
        }

        double monto = apretado.getPrecioUnitario() * cantidad;
        PerdidaMerma perdida = new PerdidaMerma(apretado.getSabor(), cantidad, monto, motivo.trim());
        apretado.descontar(cantidad);
        movimientos.add(perdida);
        return perdida;
    }

    public Movimiento eliminarMovimiento(int indice) {
        if (indice < 0 || indice >= movimientos.size()) {
            throw new IllegalArgumentException("El movimiento seleccionado no es válido.");
        }
        return movimientos.remove(indice);
    }

    public void limpiarMovimientos() {
        movimientos.clear();
    }

    public double getTotalIngresos() {
        double total = 0.0;
        for (Movimiento m : movimientos) {
            if (m instanceof IngresoVenta) {
                total += m.getMonto();
            }
        }
        return total;
    }

    public double getTotalPerdidas() {
        double total = 0.0;
        for (Movimiento m : movimientos) {
            if (m instanceof PerdidaMerma) {
                total += m.getMonto();
            }
        }
        return total;
    }

    public double getBalance() {
        double balance = 0.0;
        for (Movimiento m : movimientos) {
            balance += m.getImpactoBalance();
        }
        return balance;
    }
}
