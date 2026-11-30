/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Main.java to edit this template
 */
package ventaapretados;

import bussiness.GestorApretado;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import persistencia.ArchivoApretadosRepository;
import persistencia.FirebaseApretadosRepository;
import persistencia.RepositorioApretados;
import ui.VentanaPrincipal;

/**
 * Punto de entrada principal del sistema de venta de apretados.
 *
 * @author victor
 */
public class VentaApretados {

    /**
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // Si no está disponible Nimbus, continúa con el Look & Feel por defecto
        }

        Thread.setDefaultUncaughtExceptionHandler((hilo, error) -> {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    null,
                    "Ocurrió una situación inesperada, pero tus datos guardados están seguros.\n"
                    + "Por favor intenta realizar la acción nuevamente.",
                    "Aviso del Sistema",
                    JOptionPane.WARNING_MESSAGE
            ));
        });

        SwingUtilities.invokeLater(() -> {
            RepositorioApretados repositorio = new FirebaseApretadosRepository(new ArchivoApretadosRepository());
            GestorApretado gestor = new GestorApretado(repositorio);
            VentanaPrincipal ventana = new VentanaPrincipal(gestor);
            ventana.setVisible(true);
        });
    }
}
