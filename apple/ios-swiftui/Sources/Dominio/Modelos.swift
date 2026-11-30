import Foundation

// MARK: - Capa 1: Dominio

enum ValidacionError: LocalizedError {
    case mensaje(String)

    var errorDescription: String? {
        switch self {
        case .mensaje(let texto):
            return texto
        }
    }
}

struct Apretado: Identifiable, Equatable {
    var id: String { sabor.lowercased() }
    var sabor: String
    var precioUnitario: Double
    var cantidadDisponible: Int

    func hayCantidad(_ cantidad: Int) -> Bool {
        cantidad >= 0 && cantidadDisponible >= cantidad
    }

    mutating func descontar(_ cantidad: Int) {
        guard cantidadDisponible - cantidad >= 0 else { return }
        cantidadDisponible -= cantidad
    }

    mutating func reabastecer(_ cantidad: Int) {
        cantidadDisponible += cantidad
    }
}

protocol Movimiento: Identifiable {
    var id: UUID { get }
    var sabor: String { get }
    var cantidad: Int { get }
    var monto: Double { get }
    var fechaHora: Date { get }
    var impactoBalance: Double { get }
    var resumen: String { get }
}

struct IngresoVenta: Movimiento {
    let id: UUID
    let sabor: String
    let cantidad: Int
    let monto: Double
    let fechaHora: Date

    init(id: UUID = UUID(), sabor: String, cantidad: Int, monto: Double, fechaHora: Date = Date()) throws {
        let limpio = sabor.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !limpio.isEmpty else { throw ValidacionError.mensaje("El sabor es obligatorio.") }
        guard cantidad > 0 else { throw ValidacionError.mensaje("La cantidad debe ser mayor a 0.") }
        guard monto > 0 else { throw ValidacionError.mensaje("El monto debe ser mayor a 0.") }
        self.id = id
        self.sabor = limpio
        self.cantidad = cantidad
        self.monto = monto
        self.fechaHora = fechaHora
    }

    var impactoBalance: Double { monto }

    var resumen: String {
        String(format: "Venta de %d x %@ (+₡%.0f)", cantidad, sabor, monto)
    }
}

struct PerdidaMerma: Movimiento {
    let id: UUID
    let sabor: String
    let cantidad: Int
    let monto: Double
    let fechaHora: Date
    let motivo: String

    init(id: UUID = UUID(), sabor: String, cantidad: Int, monto: Double, motivo: String, fechaHora: Date = Date()) throws {
        let saborLimpio = sabor.trimmingCharacters(in: .whitespacesAndNewlines)
        let motivoLimpio = motivo.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !saborLimpio.isEmpty else { throw ValidacionError.mensaje("El sabor es obligatorio.") }
        guard cantidad > 0 else { throw ValidacionError.mensaje("La cantidad debe ser mayor a 0.") }
        guard monto > 0 else { throw ValidacionError.mensaje("El monto debe ser mayor a 0.") }
        guard !motivoLimpio.isEmpty else { throw ValidacionError.mensaje("El motivo de la pérdida es obligatorio.") }
        self.id = id
        self.sabor = saborLimpio
        self.cantidad = cantidad
        self.monto = monto
        self.fechaHora = fechaHora
        self.motivo = motivoLimpio
    }

    var impactoBalance: Double { -monto }

    var resumen: String {
        String(format: "Pérdida de %d x %@ (-₡%.0f) — Motivo: %@", cantidad, sabor, monto, motivo)
    }
}

protocol ReglaCobro {
    func calcularTotal(apretado: Apretado, cantidad: Int) throws -> Double
}

struct CobroNormal: ReglaCobro {
    func calcularTotal(apretado: Apretado, cantidad: Int) throws -> Double {
        apretado.precioUnitario * Double(cantidad)
    }
}

struct CobroPromocion: ReglaCobro {
    let cantidadPromo: Int
    let precioPromo: Double

    init(cantidadPromo: Int, precioPromo: Double) throws {
        guard cantidadPromo > 0 else {
            throw ValidacionError.mensaje("La cantidad mínima de la promoción debe ser mayor a 0.")
        }
        guard precioPromo > 0 else {
            throw ValidacionError.mensaje("El precio promocional debe ser mayor a 0.")
        }
        self.cantidadPromo = cantidadPromo
        self.precioPromo = precioPromo
    }

    func calcularTotal(apretado: Apretado, cantidad: Int) throws -> Double {
        guard cantidad >= cantidadPromo else {
            throw ValidacionError.mensaje("Esta promoción requiere llevar al menos \(cantidadPromo) unidades.")
        }
        return precioPromo * Double(cantidad)
    }
}
