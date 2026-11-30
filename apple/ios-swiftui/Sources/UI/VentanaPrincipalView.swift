import SwiftUI

// MARK: - Capa 4: UI Nativa iOS (SwiftUI)

struct VentanaPrincipalView: View {
    @ObservedObject var gestor: GestorApretado

    @State private var saborSeleccionado: String?
    @State private var cantidad: Int = 1
    @State private var mensajeBanner: String = "Listo para atender."

    @State private var mostrarNuevoSabor = false
    @State private var mostrarPerdida = false
    @State private var mostrarHistorial = false
    @State private var mostrarReglaCobro = false

    @State private var tituloAlerta = ""
    @State private var mensajeAlerta = ""
    @State private var mostrarAlerta = false

    // Campos de formularios modales
    @State private var nuevoNombre = ""
    @State private var nuevoPrecio = "500"
    @State private var nuevoStock = "10"
    @State private var motivoPerdida = "Bolsa rota"
    @State private var usarPromo = false
    @State private var promoMin = "3"
    @State private var promoPrecio = "400"

    private let umbralStockBajo = 5

    var body: some View {
        VStack(spacing: 10) {
            encabezado
            tarjetasResumen
            bannerEstado
            barraInventario
            listaSabores
            panelAtencionRapida
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(Color(red: 0.96, green: 0.97, blue: 0.98).ignoresSafeArea())
        .onAppear(perform: sincronizarAlAbrir)
        .alert(tituloAlerta, isPresented: $mostrarAlerta) {
            Button("Entendido", role: .cancel) {}
        } message: {
            Text(mensajeAlerta)
        }
        .sheet(isPresented: $mostrarNuevoSabor) { hojaNuevoSabor }
        .sheet(isPresented: $mostrarPerdida) { hojaRegistrarPerdida }
        .sheet(isPresented: $mostrarReglaCobro) { hojaReglaCobro }
        .sheet(isPresented: $mostrarHistorial) { hojaHistorial }
    }

    private var encabezado: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("Heladería Lorena")
                    .font(.title2.bold())
                Text("Venta y control rápido de apretados")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Button {
                mostrarReglaCobro = true
            } label: {
                Text(textoReglaCobro)
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 7)
                    .background(Color.blue.opacity(0.12))
                    .foregroundStyle(.blue)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
            }
        }
    }

    private var tarjetasResumen: some View {
        HStack(spacing: 8) {
            tarjetaKpi(titulo: "INGRESOS", valor: moneda(gestor.totalIngresos), color: .green)
            tarjetaKpi(titulo: "PÉRDIDAS", valor: moneda(gestor.totalPerdidas), color: .red)
            tarjetaKpi(
                titulo: "BALANCE",
                valor: (gestor.balance < 0 ? "-" : "") + moneda(abs(gestor.balance)),
                color: gestor.balance < 0 ? .red : .blue
            )
        }
    }

    private func tarjetaKpi(titulo: String, valor: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(titulo)
                .font(.system(size: 10, weight: .bold))
                .foregroundStyle(.secondary)
            Text(valor)
                .font(.system(size: 15, weight: .heavy))
                .foregroundStyle(color)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(color.opacity(0.1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private var bannerEstado: some View {
        Text(mensajeBanner)
            .font(.footnote.bold())
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(Color.blue.opacity(0.1))
            .foregroundStyle(.blue)
            .clipShape(RoundedRectangle(cornerRadius: 10))
    }

    private var barraInventario: some View {
        HStack {
            Text("Inventario de Sabores")
                .font(.headline)
            Spacer()
            Button("Historial (\(gestor.movimientos.count))") {
                mostrarHistorial = true
            }
            .font(.caption.bold())
            .buttonStyle(.bordered)

            Button("+ Sabor") {
                nuevoNombre = ""
                nuevoPrecio = "500"
                nuevoStock = "10"
                mostrarNuevoSabor = true
            }
            .font(.caption.bold())
            .buttonStyle(.borderedProminent)
        }
    }

    private var listaSabores: some View {
        ScrollView {
            VStack(spacing: 8) {
                if gestor.inventario.isEmpty {
                    Text("Aún no hay sabores registrados.\nToca '+ Sabor' para agregar Coco, Mora, Maní, etc.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(24)
                        .frame(maxWidth: .infinity)
                        .background(Color.white)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                } else {
                    ForEach(gestor.inventario) { ap in
                        filaSabor(ap)
                    }
                }
            }
        }
    }

    private func filaSabor(_ ap: Apretado) -> some View {
        let activo = saborSeleccionado?.lowercased() == ap.sabor.lowercased()
        let colorEstado: Color = ap.cantidadDisponible == 0 ? .red : (ap.cantidadDisponible <= umbralStockBajo ? .orange : .green)
        let textoEstado = ap.cantidadDisponible == 0
            ? "⛔ Agotado (0)"
            : (ap.cantidadDisponible <= umbralStockBajo ? "⚠️ Poco: \(ap.cantidadDisponible)" : "✅ Disp: \(ap.cantidadDisponible)")

        return Button {
            saborSeleccionado = ap.sabor
        } label: {
            HStack {
                VStack(alignment: .leading, spacing: 3) {
                    Text((activo ? "● " : "") + ap.sabor)
                        .font(.headline)
                        .foregroundStyle(.primary)
                    Text("Precio unitario: \(moneda(ap.precioUnitario))")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Text(textoEstado)
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(colorEstado.opacity(0.14))
                    .foregroundStyle(colorEstado)
                    .clipShape(RoundedRectangle(cornerRadius: 8))

                Button(role: .destructive) {
                    try? gestor.eliminarSabor(sabor: ap.sabor)
                    try? gestor.guardar()
                    if saborSeleccionado?.lowercased() == ap.sabor.lowercased() {
                        saborSeleccionado = gestor.inventario.first?.sabor
                    }
                    mensajeBanner = "Sabor eliminado: \(ap.sabor)"
                } label: {
                    Image(systemName: "xmark")
                        .font(.caption.bold())
                        .padding(8)
                        .background(Color.red.opacity(0.12))
                        .foregroundStyle(.red)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain)
            }
            .padding(12)
            .background(activo ? Color.blue.opacity(0.08) : Color.white)
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(activo ? Color.blue : Color.gray.opacity(0.25), lineWidth: activo ? 2 : 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
    }

    private var panelAtencionRapida: some View {
        let ap = saborSeleccionado.flatMap { gestor.buscarSabor($0) }

        return VStack(spacing: 8) {
            HStack {
                Text(ap.map { "\($0.sabor) (\($0.cantidadDisponible) disp.)" } ?? "Selecciona un sabor")
                    .font(.subheadline.bold())
                Spacer()
                Text(textoTotalEstimado(ap: ap))
                    .font(.subheadline.bold())
                    .foregroundStyle(.green)
            }

            HStack(spacing: 6) {
                Button("−") { cantidad = max(1, cantidad - 1) }
                    .font(.title3.bold())
                    .frame(width: 42, height: 40)
                    .background(Color.gray.opacity(0.15))
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                Text("\(cantidad)")
                    .font(.headline)
                    .frame(width: 50, height: 40)
                    .background(Color.gray.opacity(0.08))
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                Button("+") { cantidad += 1 }
                    .font(.title3.bold())
                    .frame(width: 42, height: 40)
                    .background(Color.gray.opacity(0.15))
                    .clipShape(RoundedRectangle(cornerRadius: 10))

                ForEach([1, 2, 3, 5], id: \.self) { preset in
                    Button("\(preset)") { cantidad = preset }
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity, minHeight: 38)
                        .background(Color.gray.opacity(0.12))
                        .clipShape(RoundedRectangle(cornerRadius: 9))
                }
            }
            .buttonStyle(.plain)

            Button {
                ejecutarVenta()
            } label: {
                Text("Registrar Venta")
                    .font(.headline)
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity, minHeight: 46)
                    .background(ap == nil ? Color.gray : Color.green)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
            }
            .disabled(ap == nil)

            HStack(spacing: 8) {
                Button {
                    ejecutarReabastecer()
                } label: {
                    Text("+ Reabastecer")
                        .font(.subheadline.bold())
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 42)
                        .background(ap == nil ? Color.gray : Color.blue)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .disabled(ap == nil)

                Button {
                    motivoPerdida = "Bolsa rota"
                    mostrarPerdida = true
                } label: {
                    Text("Pérdida / Merma")
                        .font(.subheadline.bold())
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 42)
                        .background(ap == nil ? Color.gray : Color.red)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .disabled(ap == nil)
            }
        }
        .padding(12)
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(color: .black.opacity(0.05), radius: 6, y: -2)
    }

    // MARK: - Hojas modales

    private var hojaNuevoSabor: some View {
        NavigationStack {
            Form {
                TextField("Nombre del sabor (ej. Coco)", text: $nuevoNombre)
                TextField("Precio unitario (₡)", text: $nuevoPrecio)
                    .keyboardType(.decimalPad)
                TextField("Cantidad inicial", text: $nuevoStock)
                    .keyboardType(.numberPad)
            }
            .navigationTitle("Nuevo Sabor")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { mostrarNuevoSabor = false }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        guard let precio = Double(nuevoPrecio.replacingOccurrences(of: ",", with: ".")),
                              let stock = Int(nuevoStock) else {
                            alerta("Datos inválidos", "Verifica que el precio y la cantidad sean numéricos.")
                            return
                        }
                        do {
                            try gestor.agregarSabor(sabor: nuevoNombre, precioUnitario: precio, cantidadDisponible: stock)
                            try? gestor.guardar()
                            saborSeleccionado = nuevoNombre.trimmingCharacters(in: .whitespacesAndNewlines)
                            mensajeBanner = "✓ Sabor agregado: \(nuevoNombre)"
                            mostrarNuevoSabor = false
                        } catch {
                            alerta("No se pudo agregar", error.localizedDescription)
                        }
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private var hojaRegistrarPerdida: some View {
        NavigationStack {
            Form {
                Section("Motivos rápidos") {
                    HStack {
                        ForEach(["Bolsa rota", "Derretido", "Derrame"], id: \.self) { m in
                            Button(m) { motivoPerdida = m }
                                .buttonStyle(.bordered)
                                .font(.caption)
                        }
                    }
                }
                Section("Detalle") {
                    TextField("Motivo de la pérdida", text: $motivoPerdida)
                }
            }
            .navigationTitle("Registrar Pérdida")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { mostrarPerdida = false }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Confirmar") {
                        guard let sabor = saborSeleccionado else { return }
                        do {
                            let p = try gestor.registrarPerdida(sabor: sabor, cantidad: cantidad, motivo: motivoPerdida)
                            try? gestor.guardar()
                            cantidad = 1
                            mensajeBanner = "Pérdida: \(p.cantidad) x \(p.sabor) (-\(moneda(p.monto)))"
                            mostrarPerdida = false
                        } catch {
                            alerta("No se pudo registrar", error.localizedDescription)
                        }
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private var hojaReglaCobro: some View {
        NavigationStack {
            Form {
                Picker("Modo", selection: $usarPromo) {
                    Text("Cobro Normal").tag(false)
                    Text("Promoción").tag(true)
                }
                .pickerStyle(.segmented)

                if usarPromo {
                    TextField("Cantidad mínima", text: $promoMin)
                        .keyboardType(.numberPad)
                    TextField("Precio promocional c/u (₡)", text: $promoPrecio)
                        .keyboardType(.decimalPad)
                }
            }
            .navigationTitle("Modo de Cobro")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { mostrarReglaCobro = false }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Aplicar") {
                        do {
                            if usarPromo {
                                guard let min = Int(promoMin),
                                      let precio = Double(promoPrecio.replacingOccurrences(of: ",", with: ".")) else {
                                    alerta("Datos inválidos", "Revisa la cantidad mínima y el precio.")
                                    return
                                }
                                gestor.reglaCobro = try CobroPromocion(cantidadPromo: min, precioPromo: precio)
                                mensajeBanner = "✓ Promoción activa: \(min)+ uds a \(moneda(precio))"
                            } else {
                                gestor.reglaCobro = CobroNormal()
                                mensajeBanner = "Modo cambiado a Cobro Normal."
                            }
                            mostrarReglaCobro = false
                        } catch {
                            alerta("Error", error.localizedDescription)
                        }
                    }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private var hojaHistorial: some View {
        NavigationStack {
            List {
                if gestor.movimientos.isEmpty {
                    Text("Todavía no hay ventas ni pérdidas registradas.")
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(Array(gestor.movimientos.enumerated().reversed()), id: \.offset) { indiceReal, mov in
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(mov.resumen)
                                    .font(.subheadline.bold())
                                    .foregroundStyle(mov.impactoBalance >= 0 ? .green : .red)
                                Text(mov.fechaHora.formatted(date: .numeric, time: .shortened))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button(role: .destructive) {
                                try? gestor.eliminarMovimiento(en: indiceReal)
                                try? gestor.guardar()
                            } label: {
                                Image(systemName: "xmark")
                                    .font(.caption.bold())
                            }
                            .buttonStyle(.bordered)
                        }
                    }
                }
            }
            .navigationTitle("Historial")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if !gestor.movimientos.isEmpty {
                        Button("Vaciar", role: .destructive) {
                            gestor.limpiarMovimientos()
                            try? gestor.guardar()
                        }
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Cerrar") { mostrarHistorial = false }
                }
            }
        }
    }

    // MARK: - Acciones y utilidades

    private func sincronizarAlAbrir() {
        do {
            try gestor.cargar()
            saborSeleccionado = gestor.inventario.first?.sabor
            mensajeBanner = gestor.inventario.isEmpty
                ? "Bienvenida. Toca '+ Sabor' para comenzar."
                : "Datos listos (\(gestor.inventario.count) sabores cargados)."
        } catch {
            mensajeBanner = "Se inició con inventario limpio."
        }
    }

    private func ejecutarVenta() {
        guard let sabor = saborSeleccionado else { return }
        do {
            let v = try gestor.vender(sabor: sabor, cantidad: cantidad)
            try? gestor.guardar()
            cantidad = 1
            mensajeBanner = "✓ Venta: \(v.cantidad) x \(v.sabor) — Cobrar \(moneda(v.monto))"
        } catch {
            alerta("No se pudo vender", error.localizedDescription)
        }
    }

    private func ejecutarReabastecer() {
        guard let sabor = saborSeleccionado else { return }
        do {
            try gestor.reabastecer(sabor: sabor, cantidad: cantidad)
            try? gestor.guardar()
            cantidad = 1
            mensajeBanner = "✓ Stock actualizado en \(sabor)."
        } catch {
            alerta("Error", error.localizedDescription)
        }
    }

    private var textoReglaCobro: String {
        if let promo = gestor.reglaCobro as? CobroPromocion {
            return "Promo: \(promo.cantidadPromo)+ a \(moneda(promo.precioPromo))"
        }
        return "Cobro: Normal ▾"
    }

    private func textoTotalEstimado(ap: Apretado?) -> String {
        guard let ap else { return "Total: ₡0" }
        if let total = try? gestor.reglaCobro.calcularTotal(apretado: ap, cantidad: cantidad) {
            return "Cobrar: \(moneda(total))"
        }
        return "Mín. promo no alcanzado"
    }

    private func alerta(_ titulo: String, _ mensaje: String) {
        tituloAlerta = titulo
        mensajeAlerta = mensaje
        mostrarAlerta = true
    }

    private func moneda(_ valor: Double) -> String {
        String(format: "₡%.0f", valor)
    }
}
