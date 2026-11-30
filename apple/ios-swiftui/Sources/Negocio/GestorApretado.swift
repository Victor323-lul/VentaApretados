import Foundation
import Combine

// MARK: - Capa 3: Negocio

final class GestorApretado: ObservableObject {
    @Published private(set) var inventario: [Apretado] = []
    @Published private(set) var movimientos: [any Movimiento] = []
    @Published var reglaCobro: any ReglaCobro = CobroNormal()

    private let repositorio: RepositorioApretados?

    init(repositorio: RepositorioApretados? = ArchivoApretadosRepository()) {
        self.repositorio = repositorio
    }

    func guardar() throws {
        try repositorio?.guardar(inventario: inventario, movimientos: movimientos)
    }

    func cargar() throws {
        guard let repo = repositorio else { return }
        self.inventario = try repo.cargarInventario()
        self.movimientos = try repo.cargarMovimientos()
    }

    func buscarSabor(_ sabor: String) -> Apretado? {
        let buscado = sabor.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return inventario.first { $0.sabor.lowercased() == buscado }
    }

    func agregarSabor(sabor: String, precioUnitario: Double, cantidadDisponible: Int) throws {
        let limpio = sabor.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !limpio.isEmpty else { throw ValidacionError.mensaje("El sabor es obligatorio.") }
        guard precioUnitario > 0 else { throw ValidacionError.mensaje("El precio unitario debe ser mayor a 0.") }
        guard cantidadDisponible >= 0 else { throw ValidacionError.mensaje("La cantidad inicial no puede ser negativa.") }
        guard buscarSabor(limpio) == nil else {
            throw ValidacionError.mensaje("Ya existe un apretado registrado con el sabor: \(limpio)")
        }
        inventario.append(Apretado(sabor: limpio, precioUnitario: precioUnitario, cantidadDisponible: cantidadDisponible))
    }

    func eliminarSabor(sabor: String) throws {
        guard let idx = indiceSabor(sabor) else {
            throw ValidacionError.mensaje("No existe el sabor: \(sabor)")
        }
        inventario.remove(at: idx)
    }

    @discardableResult
    func vender(sabor: String, cantidad: Int) throws -> IngresoVenta {
        guard cantidad > 0 else { throw ValidacionError.mensaje("La cantidad a vender debe ser mayor a 0.") }
        guard let idx = indiceSabor(sabor) else {
            throw ValidacionError.mensaje("No existe el sabor: \(sabor)")
        }
        guard inventario[idx].hayCantidad(cantidad) else {
            throw ValidacionError.mensaje(
                "Stock insuficiente para \(inventario[idx].sabor). Disponible: \(inventario[idx].cantidadDisponible)"
            )
        }
        let monto = try reglaCobro.calcularTotal(apretado: inventario[idx], cantidad: cantidad)
        let venta = try IngresoVenta(sabor: inventario[idx].sabor, cantidad: cantidad, monto: monto)
        inventario[idx].descontar(cantidad)
        movimientos.append(venta)
        return venta
    }

    func reabastecer(sabor: String, cantidad: Int) throws {
        guard cantidad > 0 else { throw ValidacionError.mensaje("La cantidad a reabastecer debe ser mayor a 0.") }
        guard let idx = indiceSabor(sabor) else {
            throw ValidacionError.mensaje("No existe el sabor: \(sabor)")
        }
        inventario[idx].reabastecer(cantidad)
    }

    @discardableResult
    func registrarPerdida(sabor: String, cantidad: Int, motivo: String) throws -> PerdidaMerma {
        guard cantidad > 0 else { throw ValidacionError.mensaje("La cantidad de pérdida debe ser mayor a 0.") }
        guard let idx = indiceSabor(sabor) else {
            throw ValidacionError.mensaje("No existe el sabor: \(sabor)")
        }
        guard inventario[idx].hayCantidad(cantidad) else {
            throw ValidacionError.mensaje(
                "Stock insuficiente para \(inventario[idx].sabor). Disponible: \(inventario[idx].cantidadDisponible)"
            )
        }
        let monto = inventario[idx].precioUnitario * Double(cantidad)
        let perdida = try PerdidaMerma(sabor: inventario[idx].sabor, cantidad: cantidad, monto: monto, motivo: motivo)
        inventario[idx].descontar(cantidad)
        movimientos.append(perdida)
        return perdida
    }

    func eliminarMovimiento(en indice: Int) throws {
        guard indice >= 0 && indice < movimientos.count else {
            throw ValidacionError.mensaje("Movimiento no válido.")
        }
        movimientos.remove(at: indice)
    }

    func limpiarMovimientos() {
        movimientos.removeAll()
    }

    var totalIngresos: Double {
        movimientos.compactMap { $0 as? IngresoVenta }.reduce(0) { $0 + $1.monto }
    }

    var totalPerdidas: Double {
        movimientos.compactMap { $0 as? PerdidaMerma }.reduce(0) { $0 + $1.monto }
    }

    var balance: Double {
        movimientos.reduce(0) { $0 + $1.impactoBalance }
    }

    private func indiceSabor(_ sabor: String) -> Int? {
        let buscado = sabor.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return inventario.firstIndex { $0.sabor.lowercased() == buscado }
    }
}
