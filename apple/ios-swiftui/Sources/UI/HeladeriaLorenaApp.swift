import SwiftUI

@main
struct HeladeriaLorenaApp: App {
    @StateObject private var gestor = GestorApretado()

    var body: some Scene {
        WindowGroup {
            VentanaPrincipalView(gestor: gestor)
        }
    }
}
