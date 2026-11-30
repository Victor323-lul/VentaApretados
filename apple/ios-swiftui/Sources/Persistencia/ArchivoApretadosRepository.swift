import Foundation

// MARK: - Capa 2: Persistencia

enum PersistenciaError: LocalizedError {
    case lectura(String)
    case escritura(String)
    case formato(String)

    var errorDescription: String? {
        switch self {
        case .lectura(let m), .escritura(let m), .formato(let m):
            return m
        }
    }
}

protocol RepositorioApretados {
    func guardar(inventario: [Apretado], movimientos: [any Movimiento]) throws
    func cargarInventario() throws -> [Apretado]
    func cargarMovimientos() throws -> [any Movimiento]
}

final class ArchivoApretadosRepository: RepositorioApretados {
    private let urlInventario: URL
    private let urlMovimientos: URL
    private let isoFormatter = ISO8601DateFormatter()

    init(directorioBase: URL? = nil) {
        let base = directorioBase ?? FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        self.urlInventario = base.appendingPathComponent("inventario.csv")
        self.urlMovimientos = base.appendingPathComponent("movimientos.csv")
    }

    func guardar(inventario: [Apretado], movimientos: [any Movimiento]) throws {
        var lineasInv = ["sabor,precioUnitario,cantidadDisponible"]
        for ap in inventario {
            lineasInv.append("\(escapar(ap.sabor)),\(ap.precioUnitario),\(ap.cantidadDisponible)")
        }

        var lineasMov = ["tipo,sabor,cantidad,monto,fechaHora,motivo"]
        for mov in movimientos {
            let fecha = isoFormatter.string(from: mov.fechaHora)
            if let venta = mov as? IngresoVenta {
                lineasMov.append("VENTA,\(escapar(venta.sabor)),\(venta.cantidad),\(venta.monto),\(fecha),")
            } else if let perdida = mov as? PerdidaMerma {
                lineasMov.append("PERDIDA,\(escapar(perdida.sabor)),\(perdida.cantidad),\(perdida.monto),\(fecha),\(escapar(perdida.motivo))")
            }
        }

        do {
            try lineasInv.joined(separator: "\n").write(to: urlInventario, atomically: true, encoding: .utf8)
            try lineasMov.joined(separator: "\n").write(to: urlMovimientos, atomically: true, encoding: .utf8)
        } catch {
            throw PersistenciaError.escritura("No se pudieron guardar los archivos en el dispositivo.")
        }
    }

    func cargarInventario() throws -> [Apretado] {
        guard FileManager.default.fileExists(atPath: urlInventario.path) else { return [] }
        let contenido: String
        do {
            contenido = try String(contentsOf: urlInventario, encoding: .utf8)
        } catch {
            throw PersistenciaError.lectura("Error al leer inventario.csv.")
        }

        var resultado: [Apretado] = []
        let filas = contenido.components(separatedBy: .newlines)
        for (idx, fila) in filas.enumerated() {
            let limpia = fila.trimmingCharacters(in: .whitespacesAndNewlines)
            if limpia.isEmpty { continue }
            if idx == 0 && limpia.lowercased().hasPrefix("sabor,") { continue }
            let cols = parsearCsv(limpia)
            guard cols.count == 3,
                  let precio = Double(cols[1]),
                  let cantidad = Int(cols[2]) else {
                throw PersistenciaError.formato("Línea inválida en inventario.csv (línea \(idx + 1)).")
            }
            resultado.append(Apretado(sabor: cols[0], precioUnitario: precio, cantidadDisponible: cantidad))
        }
        return resultado
    }

    func cargarMovimientos() throws -> [any Movimiento] {
        guard FileManager.default.fileExists(atPath: urlMovimientos.path) else { return [] }
        let contenido: String
        do {
            contenido = try String(contentsOf: urlMovimientos, encoding: .utf8)
        } catch {
            throw PersistenciaError.lectura("Error al leer movimientos.csv.")
        }

        var resultado: [any Movimiento] = []
        let filas = contenido.components(separatedBy: .newlines)
        for (idx, fila) in filas.enumerated() {
            let limpia = fila.trimmingCharacters(in: .whitespacesAndNewlines)
            if limpia.isEmpty { continue }
            if idx == 0 && limpia.lowercased().hasPrefix("tipo,") { continue }
            let cols = parsearCsv(limpia)
            guard cols.count == 6,
                  let cantidad = Int(cols[2]),
                  let monto = Double(cols[3]) else {
                throw PersistenciaError.formato("Línea inválida en movimientos.csv (línea \(idx + 1)).")
            }
            let fecha = isoFormatter.date(from: cols[4]) ?? Date()
            if cols[0].uppercased() == "VENTA" {
                resultado.append(try IngresoVenta(sabor: cols[1], cantidad: cantidad, monto: monto, fechaHora: fecha))
            } else {
                resultado.append(try PerdidaMerma(sabor: cols[1], cantidad: cantidad, monto: monto, motivo: cols[5], fechaHora: fecha))
            }
        }
        return resultado
    }

    private func escapar(_ texto: String) -> String {
        if texto.contains(",") || texto.contains("\"") || texto.contains("\n") {
            return "\"" + texto.replacingOccurrences(of: "\"", with: "\"\"") + "\""
        }
        return texto
    }

    private func parsearCsv(_ linea: String) -> [String] {
        var campos: [String] = []
        var actual = ""
        var enComillas = false
        let chars = Array(linea)
        var i = 0
        while i < chars.count {
            let c = chars[i]
            if enComillas {
                if c == "\"" {
                    if i + 1 < chars.count && chars[i + 1] == "\"" {
                        actual.append("\"")
                        i += 1
                    } else {
                        enComillas = false
                    }
                } else {
                    actual.append(c)
                }
            } else {
                if c == "\"" {
                    enComillas = true
                } else if c == "," {
                    campos.append(actual)
                    actual = ""
                } else {
                    actual.append(c)
                }
            }
            i += 1
        }
        campos.append(actual)
        return campos
    }
}
