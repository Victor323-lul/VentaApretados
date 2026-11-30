/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ui;

import bussiness.GestorApretado;
import dominio.Apretado;
import dominio.CobroNormal;
import dominio.CobroPromocion;
import dominio.IngresoVenta;
import dominio.Movimiento;
import dominio.PerdidaMerma;
import dominio.ReglaCobro;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import persistencia.FirebaseApretadosRepository;
import persistencia.PersistenciaException;

/**
 * Pantalla principal interactiva para la gestión de ventas e inventario de apretados.
 * Presenta la información y delega toda la lógica de negocio a {@link GestorApretado}.
 *
 * @author victor
 */
public class VentanaPrincipal extends JFrame {

    private static final int UMBRAL_STOCK_BAJO = 5;

    // Paleta cálida y de alto contraste para lectura rápida
    private static final Color COLOR_FONDO_APP = new Color(245, 247, 250);
    private static final Color COLOR_TARJETA = Color.WHITE;
    private static final Color COLOR_BORDE = new Color(220, 226, 235);
    private static final Color COLOR_TEXTO_PRINCIPAL = new Color(23, 32, 42);
    private static final Color COLOR_TEXTO_SECUNDARIO = new Color(93, 109, 126);

    private static final Color COLOR_VERDE = new Color(22, 163, 74);
    private static final Color COLOR_VERDE_FONDO = new Color(240, 253, 244);
    private static final Color COLOR_VERDE_TEXTO = new Color(21, 128, 61);

    private static final Color COLOR_AZUL = new Color(37, 99, 235);
    private static final Color COLOR_AZUL_FONDO = new Color(239, 246, 255);
    private static final Color COLOR_AZUL_TEXTO = new Color(29, 78, 216);

    private static final Color COLOR_ROJO = new Color(220, 38, 38);
    private static final Color COLOR_ROJO_FONDO = new Color(254, 242, 242);
    private static final Color COLOR_ROJO_TEXTO = new Color(185, 28, 28);

    private static final Color COLOR_AMBAR_FONDO = new Color(254, 243, 199);
    private static final Color COLOR_AMBAR_TEXTO = new Color(146, 64, 14);

    private static final Color COLOR_GRIS_BOTON = new Color(229, 234, 242);

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter FORMATO_FECHA_TABLA = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm");

    private final GestorApretado gestor;

    // Componentes de resumen financiero
    private JLabel lblIngresosValor;
    private JLabel lblPerdidasValor;
    private JLabel lblBalanceValor;
    private JLabel lblModoCobro;

    // Banner de estado amigable
    private PanelRedondeado panelBanner;
    private JLabel lblMensajeBanner;

    // Tabla de inventario
    private DefaultTableModel modeloInventario;
    private JTable tablaInventario;

    // Controles de atención rápida
    private JLabel lblSaborSeleccionado;
    private JLabel lblDetalleSaborSeleccionado;
    private JTextField txtCantidad;
    private JLabel lblTotalEstimado;
    private BotonRedondeado btnVender;
    private BotonRedondeado btnReabastecer;
    private BotonRedondeado btnPerdida;
    private BotonRedondeado btnEliminarSabor;

    // Tabla de historial
    private DefaultTableModel modeloHistorial;
    private JTable tablaHistorial;
    private BotonRedondeado btnEliminarMovimiento;
    private BotonRedondeado btnLimpiarHistorial;
    private ScheduledExecutorService sincronizadorNube;

    public VentanaPrincipal(GestorApretado gestor) {
        if (gestor == null) {
            throw new IllegalArgumentException("El gestor de apretados es obligatorio.");
        }
        this.gestor = gestor;

        configurarVentana();
        inicializarComponentes();
        sincronizarAlAbrir();
        iniciarSincronizacionAutomaticaNube();
    }

    private void configurarVentana() {
        setTitle("Heladería Lorena — Venta y Control de Apretados");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 720));
        setSize(1180, 780);
        setLocationRelativeTo(null);
        getContentPane().setBackground(COLOR_FONDO_APP);
        setLayout(new BorderLayout(16, 16));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                guardarSilenciosoAlCerrar();
                dispose();
                System.exit(0);
            }
        });
    }

    private void inicializarComponentes() {
        JPanel contenedorRaiz = new JPanel(new BorderLayout(0, 14));
        contenedorRaiz.setOpaque(false);
        contenedorRaiz.setBorder(new EmptyBorder(16, 20, 18, 20));

        // Zona superior: Encabezado + Resumen Financiero + Banner de avisos
        JPanel zonaSuperior = new JPanel();
        zonaSuperior.setOpaque(false);
        zonaSuperior.setLayout(new BoxLayout(zonaSuperior, BoxLayout.Y_AXIS));
        zonaSuperior.add(crearEncabezado());
        zonaSuperior.add(Box.createVerticalStrut(12));
        zonaSuperior.add(crearPanelResumenFinanciero());
        zonaSuperior.add(Box.createVerticalStrut(10));
        zonaSuperior.add(crearBannerEstado());

        // Zona principal: Columna izquierda (Inventario + Historial) y Columna derecha (Atención Rápida a altura completa)
        JPanel columnaIzquierda = new JPanel(new BorderLayout(0, 14));
        columnaIzquierda.setOpaque(false);
        columnaIzquierda.add(crearPanelInventario(), BorderLayout.CENTER);
        columnaIzquierda.add(crearPanelHistorial(), BorderLayout.SOUTH);

        JPanel zonaCentral = new JPanel(new BorderLayout(16, 0));
        zonaCentral.setOpaque(false);
        zonaCentral.add(columnaIzquierda, BorderLayout.CENTER);
        zonaCentral.add(crearPanelAccionesRapidas(), BorderLayout.EAST);

        contenedorRaiz.add(zonaSuperior, BorderLayout.NORTH);
        contenedorRaiz.add(zonaCentral, BorderLayout.CENTER);

        add(contenedorRaiz, BorderLayout.CENTER);
    }

    private JPanel crearEncabezado() {
        JPanel panel = new JPanel(new BorderLayout(16, 8));
        panel.setOpaque(false);

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));

        JLabel lblTitulo = new JLabel("Heladería Lorena — Venta de Apretados");
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 24));
        lblTitulo.setForeground(COLOR_TEXTO_PRINCIPAL);

        JLabel lblSubtitulo = new JLabel("Selecciona un sabor, indica la cantidad y registra la operación en un clic.");
        lblSubtitulo.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblSubtitulo.setForeground(COLOR_TEXTO_SECUNDARIO);

        textos.add(lblTitulo);
        textos.add(Box.createVerticalStrut(2));
        textos.add(lblSubtitulo);

        JPanel panelCobro = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        panelCobro.setOpaque(false);

        lblModoCobro = new JLabel();
        lblModoCobro.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblModoCobro.setForeground(COLOR_AZUL_TEXTO);
        lblModoCobro.setOpaque(true);
        lblModoCobro.setBackground(COLOR_AZUL_FONDO);
        lblModoCobro.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(191, 219, 254), 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        BotonRedondeado btnCambiarCobro = new BotonRedondeado(
                "Cambiar Regla de Cobro",
                COLOR_TARJETA,
                COLOR_TEXTO_PRINCIPAL,
                COLOR_BORDE
        );
        btnCambiarCobro.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnCambiarCobro.addActionListener(e -> mostrarDialogoReglaCobro());

        panelCobro.add(lblModoCobro);
        panelCobro.add(btnCambiarCobro);

        panel.add(textos, BorderLayout.WEST);
        panel.add(panelCobro, BorderLayout.EAST);
        return panel;
    }

    private JPanel crearPanelResumenFinanciero() {
        JPanel grid = new JPanel(new GridLayout(1, 3, 16, 0));
        grid.setOpaque(false);

        lblIngresosValor = new JLabel("₡ 0.00");
        lblPerdidasValor = new JLabel("₡ 0.00");
        lblBalanceValor = new JLabel("₡ 0.00");

        grid.add(crearTarjetaResumen(
                "INGRESOS POR VENTAS",
                lblIngresosValor,
                COLOR_VERDE_FONDO,
                new Color(187, 247, 208),
                COLOR_VERDE_TEXTO
        ));
        grid.add(crearTarjetaResumen(
                "PÉRDIDAS / MERMA",
                lblPerdidasValor,
                COLOR_ROJO_FONDO,
                new Color(254, 202, 202),
                COLOR_ROJO_TEXTO
        ));
        grid.add(crearTarjetaResumen(
                "BALANCE TOTAL",
                lblBalanceValor,
                COLOR_AZUL_FONDO,
                new Color(191, 219, 254),
                COLOR_AZUL_TEXTO
        ));

        return grid;
    }

    private PanelRedondeado crearTarjetaResumen(
            String titulo,
            JLabel lblValor,
            Color colorFondo,
            Color colorBorde,
            Color colorTextoValor
    ) {
        PanelRedondeado tarjeta = new PanelRedondeado(14, colorFondo, colorBorde);
        tarjeta.setLayout(new BorderLayout(0, 4));
        tarjeta.setBorder(new EmptyBorder(12, 18, 12, 18));

        JLabel lblTitulo = new JLabel(titulo);
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblTitulo.setForeground(COLOR_TEXTO_SECUNDARIO);

        lblValor.setFont(new Font("SansSerif", Font.BOLD, 24));
        lblValor.setForeground(colorTextoValor);

        tarjeta.add(lblTitulo, BorderLayout.NORTH);
        tarjeta.add(lblValor, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel crearBannerEstado() {
        panelBanner = new PanelRedondeado(10, COLOR_AZUL_FONDO, new Color(191, 219, 254));
        panelBanner.setLayout(new BorderLayout());
        panelBanner.setBorder(new EmptyBorder(8, 14, 8, 14));

        lblMensajeBanner = new JLabel("Listo para atender.");
        lblMensajeBanner.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblMensajeBanner.setForeground(COLOR_AZUL_TEXTO);

        panelBanner.add(lblMensajeBanner, BorderLayout.CENTER);
        return panelBanner;
    }

    private JPanel crearPanelInventario() {
        PanelRedondeado panel = new PanelRedondeado(14, COLOR_TARJETA, COLOR_BORDE);
        panel.setLayout(new BorderLayout(0, 10));
        panel.setBorder(new EmptyBorder(14, 16, 14, 16));

        // Cabecera de la tabla con botón para agregar nuevo sabor
        JPanel cabecera = new JPanel(new BorderLayout(12, 0));
        cabecera.setOpaque(false);

        JPanel bloqueTitulo = new JPanel();
        bloqueTitulo.setOpaque(false);
        bloqueTitulo.setLayout(new BoxLayout(bloqueTitulo, BoxLayout.Y_AXIS));

        JLabel lblTitulo = new JLabel("Inventario de Sabores");
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblTitulo.setForeground(COLOR_TEXTO_PRINCIPAL);

        JLabel lblLeyenda = new JLabel("Indicadores:   ⛔ Agotado (0)     ⚠️ Queda poco (1 a " + UMBRAL_STOCK_BAJO + ")     ✅ Disponible");
        lblLeyenda.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblLeyenda.setForeground(COLOR_TEXTO_SECUNDARIO);

        bloqueTitulo.add(lblTitulo);
        bloqueTitulo.add(Box.createVerticalStrut(2));
        bloqueTitulo.add(lblLeyenda);

        btnEliminarSabor = new BotonRedondeado(
                "Eliminar Sabor",
                COLOR_ROJO_FONDO,
                COLOR_ROJO_TEXTO,
                new Color(254, 202, 202)
        );
        btnEliminarSabor.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnEliminarSabor.addActionListener(e -> ejecutarEliminarSabor());

        BotonRedondeado btnAgregarSabor = new BotonRedondeado(
                "+ Nuevo Sabor",
                COLOR_AZUL,
                Color.WHITE,
                COLOR_AZUL
        );
        btnAgregarSabor.setFont(new Font("SansSerif", Font.BOLD, 14));
        btnAgregarSabor.addActionListener(e -> mostrarDialogoAgregarSabor());

        JPanel botonesInventario = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botonesInventario.setOpaque(false);
        botonesInventario.add(btnEliminarSabor);
        botonesInventario.add(btnAgregarSabor);

        cabecera.add(bloqueTitulo, BorderLayout.WEST);
        cabecera.add(botonesInventario, BorderLayout.EAST);

        // Modelo y tabla
        modeloInventario = new DefaultTableModel(
                new Object[]{"Sabor", "Precio Unitario", "Disponibles", "Estado de Stock"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tablaInventario = new JTable(modeloInventario);
        tablaInventario.setRowHeight(42);
        tablaInventario.setFont(new Font("SansSerif", Font.PLAIN, 15));
        tablaInventario.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaInventario.setShowHorizontalLines(true);
        tablaInventario.setShowVerticalLines(false);
        tablaInventario.setGridColor(new Color(235, 239, 245));
        tablaInventario.setSelectionBackground(new Color(219, 234, 254));
        tablaInventario.setSelectionForeground(COLOR_TEXTO_PRINCIPAL);
        tablaInventario.setFillsViewportHeight(true);

        JTableHeader header = tablaInventario.getTableHeader();
        header.setFont(new Font("SansSerif", Font.BOLD, 14));
        header.setBackground(new Color(248, 250, 252));
        header.setForeground(COLOR_TEXTO_PRINCIPAL);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 38));
        header.setReorderingAllowed(false);

        RenderizadorInventario renderer = new RenderizadorInventario();
        for (int i = 0; i < tablaInventario.getColumnCount(); i++) {
            tablaInventario.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }
        tablaInventario.getColumnModel().getColumn(0).setPreferredWidth(190);
        tablaInventario.getColumnModel().getColumn(1).setPreferredWidth(120);
        tablaInventario.getColumnModel().getColumn(2).setPreferredWidth(100);
        tablaInventario.getColumnModel().getColumn(3).setPreferredWidth(160);

        tablaInventario.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarPanelSeleccion();
            }
        });

        JScrollPane scroll = new JScrollPane(tablaInventario);
        scroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDE, 1));
        scroll.getViewport().setBackground(Color.WHITE);

        panel.add(cabecera, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel crearPanelAccionesRapidas() {
        PanelRedondeado panel = new PanelRedondeado(14, COLOR_TARJETA, COLOR_BORDE);
        panel.setPreferredSize(new Dimension(375, 0));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(16, 18, 16, 18));

        JLabel lblTitulo = new JLabel("Atención Rápida");
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblTitulo.setForeground(COLOR_TEXTO_PRINCIPAL);
        lblTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Recuadro del sabor activo
        PanelRedondeado cajaSabor = new PanelRedondeado(12, new Color(248, 250, 252), COLOR_BORDE);
        cajaSabor.setLayout(new BoxLayout(cajaSabor, BoxLayout.Y_AXIS));
        cajaSabor.setBorder(new EmptyBorder(10, 14, 10, 14));
        cajaSabor.setAlignmentX(Component.LEFT_ALIGNMENT);
        cajaSabor.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

        lblSaborSeleccionado = new JLabel("Ningún sabor seleccionado");
        lblSaborSeleccionado.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblSaborSeleccionado.setForeground(COLOR_TEXTO_PRINCIPAL);

        lblDetalleSaborSeleccionado = new JLabel("Haz clic en un sabor de la tabla");
        lblDetalleSaborSeleccionado.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblDetalleSaborSeleccionado.setForeground(COLOR_TEXTO_SECUNDARIO);

        cajaSabor.add(lblSaborSeleccionado);
        cajaSabor.add(Box.createVerticalStrut(3));
        cajaSabor.add(lblDetalleSaborSeleccionado);

        // Selector de cantidad grande y cómodo
        JLabel lblCantidadTitulo = new JLabel("Cantidad de unidades:");
        lblCantidadTitulo.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblCantidadTitulo.setForeground(COLOR_TEXTO_PRINCIPAL);
        lblCantidadTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel filaStepper = new JPanel(new BorderLayout(8, 0));
        filaStepper.setOpaque(false);
        filaStepper.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaStepper.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));

        BotonRedondeado btnMenos = new BotonRedondeado("−", COLOR_GRIS_BOTON, COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
        btnMenos.setFont(new Font("SansSerif", Font.BOLD, 22));
        btnMenos.setPreferredSize(new Dimension(56, 44));
        btnMenos.addActionListener(e -> ajustarCantidad(-1));

        txtCantidad = new JTextField("1");
        txtCantidad.setFont(new Font("SansSerif", Font.BOLD, 20));
        txtCantidad.setHorizontalAlignment(SwingConstants.CENTER);
        txtCantidad.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_BORDE, 1),
                new EmptyBorder(4, 8, 4, 8)
        ));
        txtCantidad.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                actualizarTotalEstimado();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                actualizarTotalEstimado();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                actualizarTotalEstimado();
            }
        });

        BotonRedondeado btnMas = new BotonRedondeado("+", COLOR_GRIS_BOTON, COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
        btnMas.setFont(new Font("SansSerif", Font.BOLD, 22));
        btnMas.setPreferredSize(new Dimension(56, 44));
        btnMas.addActionListener(e -> ajustarCantidad(1));

        filaStepper.add(btnMenos, BorderLayout.WEST);
        filaStepper.add(txtCantidad, BorderLayout.CENTER);
        filaStepper.add(btnMas, BorderLayout.EAST);

        // Botones rápidos de cantidad (1, 2, 3, 5, 10)
        JPanel filaPresets = new JPanel(new GridLayout(1, 5, 6, 0));
        filaPresets.setOpaque(false);
        filaPresets.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaPresets.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        int[] cantidadesRapidas = {1, 2, 3, 5, 10};
        for (int cant : cantidadesRapidas) {
            BotonRedondeado btnPreset = new BotonRedondeado(
                    String.valueOf(cant),
                    new Color(241, 245, 249),
                    COLOR_TEXTO_PRINCIPAL,
                    COLOR_BORDE
            );
            btnPreset.setFont(new Font("SansSerif", Font.BOLD, 13));
            btnPreset.setPadding(new EmptyBorder(6, 4, 6, 4));
            btnPreset.addActionListener(e -> {
                txtCantidad.setText(String.valueOf(cant));
                actualizarTotalEstimado();
            });
            filaPresets.add(btnPreset);
        }

        // Vista previa del monto a cobrar
        lblTotalEstimado = new JLabel("Total a cobrar: ₡ 0.00");
        lblTotalEstimado.setFont(new Font("SansSerif", Font.BOLD, 16));
        lblTotalEstimado.setForeground(COLOR_VERDE_TEXTO);
        lblTotalEstimado.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Tres botones grandes y legibles para las operaciones principales
        btnVender = new BotonRedondeado(
                "Registrar Venta",
                COLOR_VERDE,
                Color.WHITE,
                COLOR_VERDE
        );
        btnVender.setFont(new Font("SansSerif", Font.BOLD, 16));
        btnVender.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnVender.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        btnVender.addActionListener(e -> ejecutarVenta());

        btnReabastecer = new BotonRedondeado(
                "Reabastecer Stock (+)",
                COLOR_AZUL,
                Color.WHITE,
                COLOR_AZUL
        );
        btnReabastecer.setFont(new Font("SansSerif", Font.BOLD, 15));
        btnReabastecer.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnReabastecer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        btnReabastecer.addActionListener(e -> ejecutarReabastecimiento());

        btnPerdida = new BotonRedondeado(
                "Registrar Pérdida / Merma",
                COLOR_ROJO,
                Color.WHITE,
                COLOR_ROJO
        );
        btnPerdida.setFont(new Font("SansSerif", Font.BOLD, 15));
        btnPerdida.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnPerdida.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        btnPerdida.addActionListener(e -> ejecutarRegistroPerdida());

        panel.add(lblTitulo);
        panel.add(Box.createVerticalStrut(10));
        panel.add(cajaSabor);
        panel.add(Box.createVerticalStrut(14));
        panel.add(lblCantidadTitulo);
        panel.add(Box.createVerticalStrut(6));
        panel.add(filaStepper);
        panel.add(Box.createVerticalStrut(6));
        panel.add(filaPresets);
        panel.add(Box.createVerticalStrut(12));
        panel.add(lblTotalEstimado);
        panel.add(Box.createVerticalStrut(12));
        panel.add(btnVender);
        panel.add(Box.createVerticalStrut(10));
        panel.add(btnReabastecer);
        panel.add(Box.createVerticalStrut(10));
        panel.add(btnPerdida);
        panel.add(Box.createVerticalGlue());

        return panel;
    }

    private JPanel crearPanelHistorial() {
        PanelRedondeado panel = new PanelRedondeado(14, COLOR_TARJETA, COLOR_BORDE);
        panel.setLayout(new BorderLayout(0, 6));
        panel.setBorder(new EmptyBorder(10, 16, 12, 16));
        panel.setPreferredSize(new Dimension(0, 175));

        JPanel barraHistorial = new JPanel(new BorderLayout(10, 0));
        barraHistorial.setOpaque(false);

        JLabel lblTitulo = new JLabel("Historial Reciente de Movimientos (más recientes primero)");
        lblTitulo.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblTitulo.setForeground(COLOR_TEXTO_PRINCIPAL);

        btnEliminarMovimiento = new BotonRedondeado(
                "Eliminar Movimiento",
                COLOR_ROJO_FONDO,
                COLOR_ROJO_TEXTO,
                new Color(254, 202, 202)
        );
        btnEliminarMovimiento.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnEliminarMovimiento.setPadding(new EmptyBorder(5, 12, 5, 12));
        btnEliminarMovimiento.setEnabled(false);
        btnEliminarMovimiento.addActionListener(e -> ejecutarEliminarMovimientoSeleccionado());

        btnLimpiarHistorial = new BotonRedondeado(
                "Vaciar Historial",
                COLOR_GRIS_BOTON,
                COLOR_TEXTO_PRINCIPAL,
                COLOR_BORDE
        );
        btnLimpiarHistorial.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnLimpiarHistorial.setPadding(new EmptyBorder(5, 12, 5, 12));
        btnLimpiarHistorial.setEnabled(false);
        btnLimpiarHistorial.addActionListener(e -> ejecutarLimpiarHistorial());

        JPanel accionesHistorial = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        accionesHistorial.setOpaque(false);
        accionesHistorial.add(btnEliminarMovimiento);
        accionesHistorial.add(btnLimpiarHistorial);

        barraHistorial.add(lblTitulo, BorderLayout.WEST);
        barraHistorial.add(accionesHistorial, BorderLayout.EAST);

        modeloHistorial = new DefaultTableModel(
                new Object[]{"Fecha y Hora", "Tipo", "Sabor", "Cant.", "Impacto", "Detalle"}, 0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tablaHistorial = new JTable(modeloHistorial);
        tablaHistorial.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaHistorial.setRowHeight(28);
        tablaHistorial.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && btnEliminarMovimiento != null) {
                btnEliminarMovimiento.setEnabled(tablaHistorial.getSelectedRow() >= 0);
            }
        });
        tablaHistorial.setFont(new Font("SansSerif", Font.PLAIN, 13));
        tablaHistorial.setShowVerticalLines(false);
        tablaHistorial.setGridColor(new Color(238, 242, 246));
        tablaHistorial.setFillsViewportHeight(true);

        JTableHeader header = tablaHistorial.getTableHeader();
        header.setFont(new Font("SansSerif", Font.BOLD, 12));
        header.setBackground(new Color(248, 250, 252));
        header.setReorderingAllowed(false);

        tablaHistorial.getColumnModel().getColumn(0).setPreferredWidth(135);
        tablaHistorial.getColumnModel().getColumn(1).setPreferredWidth(78);
        tablaHistorial.getColumnModel().getColumn(2).setPreferredWidth(125);
        tablaHistorial.getColumnModel().getColumn(3).setPreferredWidth(50);
        tablaHistorial.getColumnModel().getColumn(4).setPreferredWidth(115);
        tablaHistorial.getColumnModel().getColumn(5).setPreferredWidth(215);

        DefaultTableCellRenderer renderHistorial = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column
            ) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setBorder(new EmptyBorder(0, 10, 0, 10));
                setHorizontalAlignment(column == 3 ? SwingConstants.CENTER : SwingConstants.LEFT);
                String texto = value != null ? value.toString() : "";
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                    if ((column == 1 || column == 4) && (texto.startsWith("+") || "Venta".equals(texto))) {
                        c.setForeground(COLOR_VERDE_TEXTO);
                        setFont(table.getFont().deriveFont(Font.BOLD));
                    } else if ((column == 1 || column == 4) && (texto.startsWith("-") || "Pérdida".equals(texto))) {
                        c.setForeground(COLOR_ROJO_TEXTO);
                        setFont(table.getFont().deriveFont(Font.BOLD));
                    } else {
                        c.setForeground(COLOR_TEXTO_PRINCIPAL);
                        setFont(table.getFont().deriveFont(Font.PLAIN));
                    }
                }
                return c;
            }
        };
        for (int i = 0; i < tablaHistorial.getColumnCount(); i++) {
            tablaHistorial.getColumnModel().getColumn(i).setCellRenderer(renderHistorial);
        }

        JScrollPane scroll = new JScrollPane(tablaHistorial);
        scroll.setBorder(BorderFactory.createLineBorder(COLOR_BORDE, 1));
        scroll.getViewport().setBackground(Color.WHITE);

        panel.add(barraHistorial, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // ======================== SINCRONIZACIÓN Y REFRESCO ========================

    private void sincronizarAlAbrir() {
        if (gestor.getRepositorio() != null) {
            try {
                gestor.cargar();
                if (gestor.getInventario().isEmpty()) {
                    mostrarBannerInfo("Bienvenido/a. Agrega tu primer sabor con el botón '+ Nuevo Sabor'.");
                } else {
                    mostrarBannerExito("Datos cargados correctamente (" + gestor.getInventario().size() + " sabores).");
                }
            } catch (PersistenciaException ex) {
                mostrarBannerAdvertencia("No se pudieron leer todos los datos previos. Se inició con datos limpios.");
                mostrarAvisoAmigable(
                        "Problema al leer los archivos guardados",
                        "No se pudo cargar completamente el archivo de datos.\n"
                        + "Puedes continuar trabajando normalmente; al realizar una operación se guardará de nuevo.",
                        JOptionPane.WARNING_MESSAGE
                );
            } catch (RuntimeException ex) {
                mostrarBannerAdvertencia("Se inició la aplicación con inventario vacío.");
            }
        }
        refrescarVista(null);
    }

    private boolean guardarCambiosEnDisco() {
        if (gestor.getRepositorio() == null) {
            return true;
        }
        try {
            gestor.guardar();
            return true;
        } catch (PersistenciaException ex) {
            mostrarBannerAdvertencia("La operación se aplicó en pantalla, pero hubo un problema al guardar en disco.");
            mostrarAvisoAmigable(
                    "No se pudo guardar en el archivo",
                    "La operación se registró en memoria, pero ocurrió un inconveniente al escribir en el disco.\n"
                    + "Verifica que la carpeta de datos tenga permisos de escritura y que el archivo no esté abierto en otro programa.",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        } catch (RuntimeException ex) {
            mostrarAvisoAmigable(
                    "Aviso al guardar",
                    "No fue posible guardar los datos automáticamente en este momento.",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }
    }

    private void guardarSilenciosoAlCerrar() {
        if (sincronizadorNube != null) {
            sincronizadorNube.shutdownNow();
        }
        if (gestor.getRepositorio() != null) {
            try {
                gestor.guardar();
            } catch (RuntimeException ignored) {
                // Evita bloquear el cierre de la ventana
            }
        }
    }

    private void iniciarSincronizacionAutomaticaNube() {
        if (!(gestor.getRepositorio() instanceof FirebaseApretadosRepository firebaseRepo)) {
            return;
        }
        sincronizadorNube = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ui-cloud-poller");
            t.setDaemon(true);
            return t;
        });
        sincronizadorNube.scheduleWithFixedDelay(() -> {
            FirebaseApretadosRepository.EstadoSincronizado remoto = firebaseRepo.comprobarCambiosRemotos();
            if (remoto != null) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        gestor.cargarDatos(remoto.getInventario(), remoto.getMovimientos());
                        refrescarVista(null);
                        mostrarBannerExito("☁ Actualizado automáticamente desde otro dispositivo ("
                                + LocalTime.now().format(FORMATO_HORA) + ")");
                    } catch (RuntimeException ignored) {
                        // Conserva la vista estable ante datos remotos inesperados
                    }
                });
            }
        }, 1, 4, TimeUnit.SECONDS);
    }

    private void refrescarVista(String saborPreferido) {
        String saborASeleccionar = saborPreferido != null ? saborPreferido : obtenerNombreSaborSeleccionado();

        // 1. Actualizar tarjetas financieras delegando a negocio
        double ingresos = gestor.getTotalIngresos();
        double perdidas = gestor.getTotalPerdidas();
        double balance = gestor.getBalance();

        lblIngresosValor.setText(formatearMoneda(ingresos));
        lblPerdidasValor.setText(formatearMoneda(perdidas));
        lblBalanceValor.setText((balance < 0 ? "- " : "") + formatearMoneda(Math.abs(balance)));
        lblBalanceValor.setForeground(balance < 0 ? COLOR_ROJO_TEXTO : COLOR_AZUL_TEXTO);

        // 2. Actualizar etiqueta de regla de cobro
        ReglaCobro regla = gestor.getReglaCobro();
        if (regla instanceof CobroPromocion promo) {
            lblModoCobro.setText(String.format(
                    "Promoción activa: mín. %d uds a %s c/u",
                    promo.getCantidadPromo(),
                    formatearMoneda(promo.getPrecioPromo())
            ));
            lblModoCobro.setBackground(COLOR_VERDE_FONDO);
            lblModoCobro.setForeground(COLOR_VERDE_TEXTO);
        } else {
            lblModoCobro.setText("Cobro actual: Precio Normal");
            lblModoCobro.setBackground(COLOR_AZUL_FONDO);
            lblModoCobro.setForeground(COLOR_AZUL_TEXTO);
        }

        // 3. Actualizar tabla de inventario
        modeloInventario.setRowCount(0);
        List<Apretado> inventario = gestor.getInventario();
        int indiceSeleccion = -1;

        for (int i = 0; i < inventario.size(); i++) {
            Apretado ap = inventario.get(i);
            int disp = ap.getCantidadDisponible();
            String estado;
            if (disp == 0) {
                estado = "⛔ AGOTADO";
            } else if (disp <= UMBRAL_STOCK_BAJO) {
                estado = "⚠️ Queda poco (" + disp + ")";
            } else {
                estado = "✅ Disponible";
            }

            modeloInventario.addRow(new Object[]{
                ap.getSabor(),
                formatearMoneda(ap.getPrecioUnitario()),
                disp,
                estado
            });

            if (saborASeleccionar != null && ap.getSabor().equalsIgnoreCase(saborASeleccionar)) {
                indiceSeleccion = i;
            }
        }

        if (indiceSeleccion >= 0) {
            tablaInventario.setRowSelectionInterval(indiceSeleccion, indiceSeleccion);
        } else if (!inventario.isEmpty()) {
            tablaInventario.setRowSelectionInterval(0, 0);
        }

        // 4. Actualizar historial de movimientos (más reciente arriba)
        modeloHistorial.setRowCount(0);
        List<Movimiento> movimientos = gestor.getMovimientos();
        for (int i = movimientos.size() - 1; i >= 0; i--) {
            Movimiento mov = movimientos.get(i);
            boolean esVenta = mov instanceof IngresoVenta;
            String fecha = mov.getFechaHora() != null ? mov.getFechaHora().format(FORMATO_FECHA_TABLA) : "-";
            String tipo = esVenta ? "Venta" : "Pérdida";
            String impacto = (esVenta ? "+ " : "- ") + formatearMoneda(mov.getMonto());

            modeloHistorial.addRow(new Object[]{
                fecha,
                tipo,
                mov.getSabor(),
                mov.getCantidad(),
                impacto,
                mov.getResumen()
            });
        }

        if (btnLimpiarHistorial != null) {
            btnLimpiarHistorial.setEnabled(!movimientos.isEmpty());
        }
        if (btnEliminarMovimiento != null) {
            btnEliminarMovimiento.setEnabled(tablaHistorial.getSelectedRow() >= 0);
        }

        actualizarPanelSeleccion();
    }

    private void actualizarPanelSeleccion() {
        Apretado seleccionado = obtenerApretadoSeleccionado();
        boolean haySeleccion = seleccionado != null;

        btnVender.setEnabled(haySeleccion);
        btnReabastecer.setEnabled(haySeleccion);
        btnPerdida.setEnabled(haySeleccion);
        if (btnEliminarSabor != null) {
            btnEliminarSabor.setEnabled(haySeleccion);
        }

        if (!haySeleccion) {
            lblSaborSeleccionado.setText("Sin sabor seleccionado");
            lblDetalleSaborSeleccionado.setText(
                    gestor.getInventario().isEmpty()
                    ? "Agrega un sabor con '+ Nuevo Sabor' para comenzar"
                    : "Haz clic sobre un sabor en la tabla"
            );
            lblDetalleSaborSeleccionado.setForeground(COLOR_TEXTO_SECUNDARIO);
            lblTotalEstimado.setText("Total a cobrar: ₡ 0.00");
            return;
        }

        lblSaborSeleccionado.setText(seleccionado.getSabor());
        int disp = seleccionado.getCantidadDisponible();
        String textoDisp = disp == 0
                ? "⛔ Sin unidades disponibles (requiere reabastecer)"
                : (disp <= UMBRAL_STOCK_BAJO
                        ? "⚠️ Quedan pocas: " + disp + " uds • " + formatearMoneda(seleccionado.getPrecioUnitario()) + " c/u"
                        : "Disponibles: " + disp + " uds • " + formatearMoneda(seleccionado.getPrecioUnitario()) + " c/u");
        lblDetalleSaborSeleccionado.setText(textoDisp);
        lblDetalleSaborSeleccionado.setForeground(
                disp == 0 ? COLOR_ROJO_TEXTO : (disp <= UMBRAL_STOCK_BAJO ? COLOR_AMBAR_TEXTO : COLOR_TEXTO_SECUNDARIO)
        );

        actualizarTotalEstimado();
    }

    private void actualizarTotalEstimado() {
        Apretado seleccionado = obtenerApretadoSeleccionado();
        if (seleccionado == null) {
            lblTotalEstimado.setText("Total a cobrar: ₡ 0.00");
            lblTotalEstimado.setForeground(COLOR_TEXTO_SECUNDARIO);
            return;
        }

        Integer cantidad = leerCantidadSilenciosa();
        if (cantidad == null || cantidad <= 0) {
            lblTotalEstimado.setText("Ingresa una cantidad mayor a 0");
            lblTotalEstimado.setForeground(COLOR_AMBAR_TEXTO);
            return;
        }

        try {
            double estimado = gestor.getReglaCobro().calcularTotal(seleccionado, cantidad);
            lblTotalEstimado.setText("Total a cobrar: " + formatearMoneda(estimado));
            lblTotalEstimado.setForeground(COLOR_VERDE_TEXTO);
        } catch (IllegalArgumentException ex) {
            lblTotalEstimado.setText(ex.getMessage());
            lblTotalEstimado.setForeground(COLOR_AMBAR_TEXTO);
        }
    }

    // ======================== ACCIONES DE USUARIO ========================

    private void ejecutarVenta() {
        Apretado apretado = exigirSaborSeleccionado();
        if (apretado == null) {
            return;
        }
        Integer cantidad = exigirCantidadValida();
        if (cantidad == null) {
            return;
        }

        try {
            IngresoVenta venta = gestor.vender(apretado.getSabor(), cantidad);
            boolean guardado = guardarCambiosEnDisco();
            txtCantidad.setText("1");
            refrescarVista(apretado.getSabor());

            if (guardado) {
                mostrarBannerExito(String.format(
                        "✓ Venta lista: %d x %s — Cobrar %s (Guardado %s)",
                        venta.getCantidad(),
                        venta.getSabor(),
                        formatearMoneda(venta.getMonto()),
                        LocalTime.now().format(FORMATO_HORA)
                ));
            }
        } catch (IllegalArgumentException ex) {
            mostrarAvisoOperacionNoValida("No se pudo completar la venta", apretado, ex.getMessage());
        } catch (RuntimeException ex) {
            mostrarAvisoAmigable(
                    "No se pudo registrar la venta",
                    "Ocurrió un inconveniente inesperado al registrar la venta. Por favor verifica los datos e inténtalo de nuevo.",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }

    private void ejecutarReabastecimiento() {
        Apretado apretado = exigirSaborSeleccionado();
        if (apretado == null) {
            return;
        }
        Integer cantidad = exigirCantidadValida();
        if (cantidad == null) {
            return;
        }

        try {
            gestor.reabastecer(apretado.getSabor(), cantidad);
            boolean guardado = guardarCambiosEnDisco();
            txtCantidad.setText("1");
            refrescarVista(apretado.getSabor());

            if (guardado) {
                Apretado actualizado = gestor.buscarSabor(apretado.getSabor());
                int nuevoStock = actualizado != null ? actualizado.getCantidadDisponible() : cantidad;
                mostrarBannerInfo(String.format(
                        "✓ Stock actualizado: +%d en %s (Ahora hay %d disponibles)",
                        cantidad,
                        apretado.getSabor(),
                        nuevoStock
                ));
            }
        } catch (IllegalArgumentException ex) {
            mostrarAvisoAmigable("Revisa la cantidad", ex.getMessage(), JOptionPane.WARNING_MESSAGE);
        } catch (RuntimeException ex) {
            mostrarAvisoAmigable(
                    "No se pudo reabastecer",
                    "Ocurrió un inconveniente al actualizar el inventario. Verifica el número ingresado.",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }

    private void ejecutarRegistroPerdida() {
        Apretado apretado = exigirSaborSeleccionado();
        if (apretado == null) {
            return;
        }
        Integer cantidad = exigirCantidadValida();
        if (cantidad == null) {
            return;
        }

        if (!apretado.hayCantidad(cantidad)) {
            mostrarAvisoOperacionNoValida(
                    "Stock insuficiente para registrar la pérdida",
                    apretado,
                    "Intentaste dar de baja " + cantidad + " unidades, pero solo quedan "
                    + apretado.getCantidadDisponible() + " disponibles."
            );
            return;
        }

        String motivo = solicitarMotivoPerdida(apretado.getSabor(), cantidad);
        if (motivo == null) {
            return; // Usuario canceló
        }

        try {
            PerdidaMerma perdida = gestor.registrarPerdida(apretado.getSabor(), cantidad, motivo);
            boolean guardado = guardarCambiosEnDisco();
            txtCantidad.setText("1");
            refrescarVista(apretado.getSabor());

            if (guardado) {
                mostrarBannerAdvertencia(String.format(
                        "Pérdida registrada: %d x %s (-%s) • Motivo: %s",
                        perdida.getCantidad(),
                        perdida.getSabor(),
                        formatearMoneda(perdida.getMonto()),
                        perdida.getMotivo()
                ));
            }
        } catch (IllegalArgumentException ex) {
            mostrarAvisoOperacionNoValida("No se pudo registrar la pérdida", apretado, ex.getMessage());
        } catch (RuntimeException ex) {
            mostrarAvisoAmigable(
                    "No se pudo registrar la pérdida",
                    "Por favor revisa que el motivo y la cantidad sean válidos.",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }

    private void ejecutarEliminarSabor() {
        Apretado apretado = exigirSaborSeleccionado();
        if (apretado == null) {
            return;
        }

        String notaStock = apretado.getCantidadDisponible() > 0
                ? "\nActualmente tiene " + apretado.getCantidadDisponible() + " unidad(es) en stock."
                : "";
        Object[] opciones = {"Sí, eliminar", "Cancelar"};
        int decision = JOptionPane.showOptionDialog(
                this,
                "¿Seguro que deseas eliminar el sabor '" + apretado.getSabor() + "' del inventario?"
                + notaStock + "\n(El historial de ventas y pérdidas anteriores se conservará).",
                "Confirmar eliminación de sabor",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]
        );
        if (decision != 0) {
            return;
        }

        try {
            String nombre = apretado.getSabor();
            gestor.eliminarSabor(nombre);
            boolean guardado = guardarCambiosEnDisco();
            refrescarVista(null);
            if (guardado) {
                mostrarBannerAdvertencia("Sabor eliminado del inventario: " + nombre);
            }
        } catch (IllegalArgumentException ex) {
            mostrarAvisoAmigable("No se pudo eliminar", ex.getMessage(), JOptionPane.WARNING_MESSAGE);
        }
    }

    private void ejecutarEliminarMovimientoSeleccionado() {
        int filaTabla = tablaHistorial.getSelectedRow();
        List<Movimiento> movimientos = gestor.getMovimientos();
        if (filaTabla < 0 || filaTabla >= movimientos.size()) {
            mostrarAvisoAmigable(
                    "Selecciona un movimiento",
                    "Haz clic sobre un movimiento en la tabla de historial para eliminarlo.",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        int indiceReal = movimientos.size() - 1 - filaTabla;
        Movimiento objetivo = movimientos.get(indiceReal);

        Object[] opciones = {"Sí, eliminar", "Cancelar"};
        int decision = JOptionPane.showOptionDialog(
                this,
                "¿Deseas eliminar este movimiento del historial?\n\n"
                + objetivo.getResumen(),
                "Confirmar eliminación de movimiento",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]
        );
        if (decision != 0) {
            return;
        }

        try {
            gestor.eliminarMovimiento(indiceReal);
            boolean guardado = guardarCambiosEnDisco();
            refrescarVista(null);
            if (guardado) {
                mostrarBannerAdvertencia("Movimiento eliminado del historial.");
            }
        } catch (IllegalArgumentException ex) {
            mostrarAvisoAmigable("No se pudo eliminar", ex.getMessage(), JOptionPane.WARNING_MESSAGE);
        }
    }

    private void ejecutarLimpiarHistorial() {
        if (gestor.getMovimientos().isEmpty()) {
            return;
        }
        Object[] opciones = {"Sí, vaciar todo", "Cancelar"};
        int decision = JOptionPane.showOptionDialog(
                this,
                "¿Seguro que deseas borrar todos los movimientos registrados?\n"
                + "Ingresos, pérdidas y balance volverán a ₡ 0.00 (el inventario de sabores no cambia).",
                "Confirmar vaciado de historial",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]
        );
        if (decision != 0) {
            return;
        }

        gestor.limpiarMovimientos();
        boolean guardado = guardarCambiosEnDisco();
        refrescarVista(null);
        if (guardado) {
            mostrarBannerAdvertencia("Historial de movimientos vaciado.");
        }
    }

    private void mostrarDialogoAgregarSabor() {
        JDialog dialogo = new JDialog(this, "Agregar Nuevo Sabor", true);
        dialogo.setLayout(new BorderLayout(12, 12));
        dialogo.getContentPane().setBackground(COLOR_TARJETA);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(COLOR_TARJETA);
        form.setBorder(new EmptyBorder(18, 22, 10, 22));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JTextField txtSabor = crearCampoDialogo("");
        JTextField txtPrecio = crearCampoDialogo("500");
        JTextField txtInicial = crearCampoDialogo("10");

        agregarFilaFormulario(form, gbc, 0, "Nombre del sabor (ej. Coco, Mora, Maní):", txtSabor);
        agregarFilaFormulario(form, gbc, 1, "Precio unitario (₡):", txtPrecio);
        agregarFilaFormulario(form, gbc, 2, "Cantidad disponible inicial:", txtInicial);

        JPanel botonera = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        botonera.setBackground(COLOR_TARJETA);
        botonera.setBorder(new EmptyBorder(0, 16, 8, 16));

        BotonRedondeado btnCancelar = new BotonRedondeado("Cancelar", COLOR_GRIS_BOTON, COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
        BotonRedondeado btnGuardar = new BotonRedondeado("Guardar Sabor", COLOR_VERDE, Color.WHITE, COLOR_VERDE);

        btnCancelar.addActionListener(e -> dialogo.dispose());
        btnGuardar.addActionListener(e -> {
            String sabor = txtSabor.getText().trim();
            if (sabor.isEmpty()) {
                mostrarAvisoAmigable("Falta el nombre", "Por favor escribe el nombre del sabor.", JOptionPane.WARNING_MESSAGE);
                txtSabor.requestFocusInWindow();
                return;
            }

            double precio;
            try {
                precio = Double.parseDouble(txtPrecio.getText().trim().replace(",", "."));
            } catch (NumberFormatException ex) {
                mostrarAvisoAmigable("Precio inválido", "Escribe un precio numérico válido (por ejemplo: 500).", JOptionPane.WARNING_MESSAGE);
                txtPrecio.requestFocusInWindow();
                return;
            }

            int cantidadInicial;
            try {
                cantidadInicial = Integer.parseInt(txtInicial.getText().trim());
            } catch (NumberFormatException ex) {
                mostrarAvisoAmigable("Cantidad inválida", "La cantidad inicial debe ser un número entero (por ejemplo: 10).", JOptionPane.WARNING_MESSAGE);
                txtInicial.requestFocusInWindow();
                return;
            }

            try {
                gestor.agregarSabor(sabor, precio, cantidadInicial);
                boolean guardado = guardarCambiosEnDisco();
                refrescarVista(sabor);
                if (guardado) {
                    mostrarBannerExito("✓ Nuevo sabor agregado: " + sabor + " (" + cantidadInicial + " disponibles).");
                }
                dialogo.dispose();
            } catch (IllegalArgumentException ex) {
                mostrarAvisoAmigable("No se pudo agregar el sabor", ex.getMessage(), JOptionPane.WARNING_MESSAGE);
            }
        });

        botonera.add(btnCancelar);
        botonera.add(btnGuardar);

        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(botonera, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(btnGuardar);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(420, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(this);
        dialogo.setVisible(true);
    }

    private String solicitarMotivoPerdida(String sabor, int cantidad) {
        JDialog dialogo = new JDialog(this, "Registrar Pérdida / Merma", true);
        dialogo.setLayout(new BorderLayout(10, 10));
        dialogo.getContentPane().setBackground(COLOR_TARJETA);

        final String[] resultado = {null};

        JPanel contenido = new JPanel();
        contenido.setBackground(COLOR_TARJETA);
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.setBorder(new EmptyBorder(18, 22, 10, 22));

        JLabel lblInfo = new JLabel(String.format("Vas a dar de baja %d unidad(es) de %s.", cantidad, sabor));
        lblInfo.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblInfo.setForeground(COLOR_TEXTO_PRINCIPAL);
        lblInfo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblSub = new JLabel("Elige un motivo rápido o escríbelo abajo:");
        lblSub.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblSub.setForeground(COLOR_TEXTO_SECUNDARIO);
        lblSub.setAlignmentX(Component.LEFT_ALIGNMENT);

        JTextField txtMotivo = crearCampoDialogo("Bolsa rota");
        txtMotivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtMotivo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JPanel chips = new JPanel(new GridLayout(2, 2, 8, 8));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        chips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));

        String[] motivosComunes = {"Bolsa rota", "Derretido", "Derrame", "Mal estado"};
        for (String m : motivosComunes) {
            BotonRedondeado btnChip = new BotonRedondeado(m, new Color(241, 245, 249), COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
            btnChip.setFont(new Font("SansSerif", Font.BOLD, 13));
            btnChip.setPadding(new EmptyBorder(6, 10, 6, 10));
            btnChip.addActionListener(e -> txtMotivo.setText(m));
            chips.add(btnChip);
        }

        contenido.add(lblInfo);
        contenido.add(Box.createVerticalStrut(8));
        contenido.add(lblSub);
        contenido.add(Box.createVerticalStrut(8));
        contenido.add(chips);
        contenido.add(Box.createVerticalStrut(10));
        contenido.add(txtMotivo);

        JPanel botonera = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        botonera.setBackground(COLOR_TARJETA);
        botonera.setBorder(new EmptyBorder(0, 16, 8, 16));

        BotonRedondeado btnCancelar = new BotonRedondeado("Cancelar", COLOR_GRIS_BOTON, COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
        BotonRedondeado btnConfirmar = new BotonRedondeado("Confirmar Pérdida", COLOR_ROJO, Color.WHITE, COLOR_ROJO);

        btnCancelar.addActionListener(e -> dialogo.dispose());
        btnConfirmar.addActionListener(e -> {
            String texto = txtMotivo.getText().trim();
            if (texto.isEmpty()) {
                mostrarAvisoAmigable("Falta el motivo", "Indica brevemente el motivo de la pérdida (ej. Bolsa rota).", JOptionPane.WARNING_MESSAGE);
                txtMotivo.requestFocusInWindow();
                return;
            }
            resultado[0] = texto;
            dialogo.dispose();
        });

        botonera.add(btnCancelar);
        botonera.add(btnConfirmar);

        dialogo.add(contenido, BorderLayout.CENTER);
        dialogo.add(botonera, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(btnConfirmar);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(410, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(this);
        dialogo.setVisible(true);

        return resultado[0];
    }

    private void mostrarDialogoReglaCobro() {
        JDialog dialogo = new JDialog(this, "Configurar Regla de Cobro", true);
        dialogo.setLayout(new BorderLayout(10, 10));
        dialogo.getContentPane().setBackground(COLOR_TARJETA);

        JPanel panel = new JPanel();
        panel.setBackground(COLOR_TARJETA);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(18, 22, 10, 22));

        ReglaCobro actual = gestor.getReglaCobro();
        boolean esPromo = actual instanceof CobroPromocion;

        JRadioButton rbNormal = new JRadioButton("Cobro Normal (usa el precio unitario de cada sabor)", !esPromo);
        rbNormal.setFont(new Font("SansSerif", Font.BOLD, 14));
        rbNormal.setOpaque(false);

        JRadioButton rbPromo = new JRadioButton("Cobro en Promoción (precio especial a partir de cierta cantidad)", esPromo);
        rbPromo.setFont(new Font("SansSerif", Font.BOLD, 14));
        rbPromo.setOpaque(false);

        ButtonGroup grupo = new ButtonGroup();
        grupo.add(rbNormal);
        grupo.add(rbPromo);

        int cantInicial = esPromo ? ((CobroPromocion) actual).getCantidadPromo() : 3;
        double precioInicial = esPromo ? ((CobroPromocion) actual).getPrecioPromo() : 400.0;

        JPanel camposPromo = new JPanel(new GridBagLayout());
        camposPromo.setBackground(new Color(248, 250, 252));
        camposPromo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_BORDE, 1),
                new EmptyBorder(10, 14, 10, 14)
        ));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        JTextField txtCantMin = crearCampoDialogo(String.valueOf(cantInicial));
        JTextField txtPrecioPromo = crearCampoDialogo(String.valueOf(precioInicial));

        agregarFilaFormulario(camposPromo, gbc, 0, "Cantidad mínima de apretados:", txtCantMin);
        agregarFilaFormulario(camposPromo, gbc, 1, "Precio promocional por unidad (₡):", txtPrecioPromo);

        Runnable actualizarEstadoCampos = () -> {
            boolean habilitar = rbPromo.isSelected();
            txtCantMin.setEnabled(habilitar);
            txtPrecioPromo.setEnabled(habilitar);
        };
        rbNormal.addActionListener(e -> actualizarEstadoCampos.run());
        rbPromo.addActionListener(e -> actualizarEstadoCampos.run());
        actualizarEstadoCampos.run();

        rbNormal.setAlignmentX(Component.LEFT_ALIGNMENT);
        rbPromo.setAlignmentX(Component.LEFT_ALIGNMENT);
        camposPromo.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(rbNormal);
        panel.add(Box.createVerticalStrut(8));
        panel.add(rbPromo);
        panel.add(Box.createVerticalStrut(10));
        panel.add(camposPromo);

        JPanel botonera = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        botonera.setBackground(COLOR_TARJETA);
        botonera.setBorder(new EmptyBorder(0, 16, 8, 16));

        BotonRedondeado btnCancelar = new BotonRedondeado("Cancelar", COLOR_GRIS_BOTON, COLOR_TEXTO_PRINCIPAL, COLOR_BORDE);
        BotonRedondeado btnAplicar = new BotonRedondeado("Aplicar Regla", COLOR_AZUL, Color.WHITE, COLOR_AZUL);

        btnCancelar.addActionListener(e -> dialogo.dispose());
        btnAplicar.addActionListener(e -> {
            try {
                if (rbNormal.isSelected()) {
                    gestor.setReglaCobro(new CobroNormal());
                    mostrarBannerInfo("Modo de cobro cambiado a: Precio Normal.");
                } else {
                    int cant = Integer.parseInt(txtCantMin.getText().trim());
                    double precio = Double.parseDouble(txtPrecioPromo.getText().trim().replace(",", "."));
                    gestor.setReglaCobro(new CobroPromocion(cant, precio));
                    mostrarBannerExito(String.format(
                            "✓ Promoción activada: mínimo %d unidades a %s c/u.",
                            cant,
                            formatearMoneda(precio)
                    ));
                }
                refrescarVista(null);
                dialogo.dispose();
            } catch (NumberFormatException ex) {
                mostrarAvisoAmigable(
                        "Datos de promoción inválidos",
                        "Ingresa números válidos para la cantidad mínima y el precio promocional.",
                        JOptionPane.WARNING_MESSAGE
                );
            } catch (IllegalArgumentException ex) {
                mostrarAvisoAmigable("Revisa la promoción", ex.getMessage(), JOptionPane.WARNING_MESSAGE);
            }
        });

        botonera.add(btnCancelar);
        botonera.add(btnAplicar);

        dialogo.add(panel, BorderLayout.CENTER);
        dialogo.add(botonera, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(btnAplicar);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(460, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(this);
        dialogo.setVisible(true);
    }

    // ======================== UTILIDADES DE UI/UX ========================

    private void ajustarCantidad(int delta) {
        Integer actual = leerCantidadSilenciosa();
        int base = (actual == null || actual < 1) ? 1 : actual;
        int nueva = Math.max(1, base + delta);
        txtCantidad.setText(String.valueOf(nueva));
        actualizarTotalEstimado();
    }

    private Integer leerCantidadSilenciosa() {
        try {
            return Integer.parseInt(txtCantidad.getText().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer exigirCantidadValida() {
        Integer cantidad = leerCantidadSilenciosa();
        if (cantidad == null || cantidad <= 0) {
            mostrarAvisoAmigable(
                    "Cantidad no válida",
                    "Por favor escribe una cantidad entera mayor a 0 (por ejemplo: 1, 2 o 5).",
                    JOptionPane.WARNING_MESSAGE
            );
            txtCantidad.requestFocusInWindow();
            txtCantidad.selectAll();
            return null;
        }
        return cantidad;
    }

    private String obtenerNombreSaborSeleccionado() {
        int fila = tablaInventario.getSelectedRow();
        if (fila < 0 || fila >= modeloInventario.getRowCount()) {
            return null;
        }
        Object valor = modeloInventario.getValueAt(fila, 0);
        return valor != null ? valor.toString() : null;
    }

    private Apretado obtenerApretadoSeleccionado() {
        String sabor = obtenerNombreSaborSeleccionado();
        return sabor != null ? gestor.buscarSabor(sabor) : null;
    }

    private Apretado exigirSaborSeleccionado() {
        Apretado apretado = obtenerApretadoSeleccionado();
        if (apretado == null) {
            if (gestor.getInventario().isEmpty()) {
                mostrarAvisoAmigable(
                        "Aún no hay sabores",
                        "Primero agrega al menos un sabor usando el botón '+ Nuevo Sabor'.",
                        JOptionPane.INFORMATION_MESSAGE
                );
            } else {
                mostrarAvisoAmigable(
                        "Selecciona un sabor",
                        "Haz clic sobre un sabor en la tabla de inventario para realizar la operación.",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        }
        return apretado;
    }

    private void mostrarAvisoOperacionNoValida(String titulo, Apretado apretado, String detalle) {
        String mensajeAmigable = detalle;
        if (detalle != null && detalle.toLowerCase().contains("stock insuficiente")) {
            int disp = apretado.getCantidadDisponible();
            mensajeAmigable = disp == 0
                    ? "No quedan apretados de " + apretado.getSabor() + " en este momento.\n"
                    + "Usa 'Reabastecer Stock (+)' cuando ingresen más unidades."
                    : "Solo quedan " + disp + " apretado(s) de " + apretado.getSabor() + " disponibles.\n"
                    + "Ajusta la cantidad a " + disp + " o menos, o reabastece el inventario.";
        }
        mostrarBannerAdvertencia(titulo + ": " + detalle);
        mostrarAvisoAmigable(titulo, mensajeAmigable, JOptionPane.WARNING_MESSAGE);
    }

    private void mostrarAvisoAmigable(String titulo, String mensaje, int tipoIcono) {
        JOptionPane.showMessageDialog(this, mensaje, titulo, tipoIcono);
    }

    private void mostrarBannerExito(String texto) {
        panelBanner.setColores(COLOR_VERDE_FONDO, new Color(187, 247, 208));
        lblMensajeBanner.setForeground(COLOR_VERDE_TEXTO);
        lblMensajeBanner.setText(texto);
    }

    private void mostrarBannerInfo(String texto) {
        panelBanner.setColores(COLOR_AZUL_FONDO, new Color(191, 219, 254));
        lblMensajeBanner.setForeground(COLOR_AZUL_TEXTO);
        lblMensajeBanner.setText(texto);
    }

    private void mostrarBannerAdvertencia(String texto) {
        panelBanner.setColores(COLOR_AMBAR_FONDO, new Color(253, 230, 138));
        lblMensajeBanner.setForeground(COLOR_AMBAR_TEXTO);
        lblMensajeBanner.setText(texto);
    }

    private JTextField crearCampoDialogo(String valorInicial) {
        JTextField campo = new JTextField(valorInicial, 18);
        campo.setFont(new Font("SansSerif", Font.PLAIN, 15));
        campo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(COLOR_BORDE, 1),
                new EmptyBorder(7, 10, 7, 10)
        ));
        return campo;
    }

    private void agregarFilaFormulario(JPanel panel, GridBagConstraints gbc, int fila, String etiqueta, Component campo) {
        gbc.gridy = fila * 2;
        gbc.gridx = 0;
        gbc.insets = new Insets(fila == 0 ? 0 : 8, 2, 2, 2);
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 13));
        lbl.setForeground(COLOR_TEXTO_PRINCIPAL);
        panel.add(lbl, gbc);

        gbc.gridy = fila * 2 + 1;
        gbc.insets = new Insets(0, 2, 4, 2);
        panel.add(campo, gbc);
    }

    private String formatearMoneda(double monto) {
        return String.format("₡ %,.2f", monto);
    }

    // ======================== RENDERIZADORES Y CONTROLES PERSONALIZADOS ========================

    private class RenderizadorInventario extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column
        ) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setBorder(new EmptyBorder(0, 12, 0, 12));

            int disponibles = 0;
            Object valDisp = table.getModel().getValueAt(row, 2);
            if (valDisp instanceof Integer num) {
                disponibles = num;
            }

            setHorizontalAlignment(column == 2 ? SwingConstants.CENTER : SwingConstants.LEFT);

            if (isSelected) {
                c.setBackground(new Color(219, 234, 254));
                c.setForeground(COLOR_TEXTO_PRINCIPAL);
            } else if (disponibles == 0) {
                c.setBackground(COLOR_ROJO_FONDO);
                c.setForeground(column == 3 || column == 2 ? COLOR_ROJO_TEXTO : COLOR_TEXTO_PRINCIPAL);
            } else if (disponibles <= UMBRAL_STOCK_BAJO) {
                c.setBackground(COLOR_AMBAR_FONDO);
                c.setForeground(column == 3 || column == 2 ? COLOR_AMBAR_TEXTO : COLOR_TEXTO_PRINCIPAL);
            } else {
                c.setBackground(row % 2 == 0 ? Color.WHITE : new Color(249, 250, 252));
                c.setForeground(column == 3 ? COLOR_VERDE_TEXTO : COLOR_TEXTO_PRINCIPAL);
            }

            if (column == 0 || column == 2 || column == 3) {
                setFont(table.getFont().deriveFont(Font.BOLD));
            } else {
                setFont(table.getFont().deriveFont(Font.PLAIN));
            }

            return c;
        }
    }

    private static class PanelRedondeado extends JPanel {

        private final int radio;
        private Color colorFondo;
        private Color colorBorde;

        public PanelRedondeado(int radio, Color colorFondo, Color colorBorde) {
            this.radio = radio;
            this.colorFondo = colorFondo;
            this.colorBorde = colorBorde;
            setOpaque(false);
        }

        public void setColores(Color fondo, Color borde) {
            this.colorFondo = fondo;
            this.colorBorde = borde;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(colorFondo);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radio, radio);
            if (colorBorde != null) {
                g2.setColor(colorBorde);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radio, radio);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class BotonRedondeado extends JButton {

        private final Color colorBase;
        private final Color colorTexto;
        private final Color colorBorde;
        private boolean hover = false;

        public BotonRedondeado(String texto, Color colorBase, Color colorTexto, Color colorBorde) {
            super(texto);
            this.colorBase = colorBase;
            this.colorTexto = colorTexto;
            this.colorBorde = colorBorde;

            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setForeground(colorTexto);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 18, 10, 18));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        public void setPadding(EmptyBorder padding) {
            setBorder(padding);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color fondoActual;
            if (!isEnabled()) {
                fondoActual = new Color(203, 213, 225);
                setForeground(new Color(100, 116, 139));
            } else {
                setForeground(colorTexto);
                fondoActual = hover ? oscurecerSuave(colorBase, 0.92f) : colorBase;
            }

            g2.setColor(fondoActual);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);

            if (colorBorde != null && isEnabled()) {
                g2.setColor(colorBorde);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            }

            g2.dispose();
            super.paintComponent(g);
        }

        private static Color oscurecerSuave(Color c, float factor) {
            int r = Math.max(0, Math.min(255, Math.round(c.getRed() * factor)));
            int g = Math.max(0, Math.min(255, Math.round(c.getGreen() * factor)));
            int b = Math.max(0, Math.min(255, Math.round(c.getBlue() * factor)));
            return new Color(r, g, b);
        }
    }
}
