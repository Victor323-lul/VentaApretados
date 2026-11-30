package heladeria.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import bussiness.GestorApretado;
import dominio.Apretado;
import dominio.CobroNormal;
import dominio.CobroPromocion;
import dominio.IngresoVenta;
import dominio.Movimiento;
import dominio.PerdidaMerma;
import dominio.ReglaCobro;
import java.io.File;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import persistencia.ArchivoApretadosRepository;
import persistencia.FirebaseApretadosRepository;
import persistencia.PersistenciaException;
import persistencia.RepositorioApretados;

/**
 * Capa 4 (UI Móvil Android) para Heladería Lorena.
 * Presenta una interfaz táctil rápida y delega toda la lógica a {@link GestorApretado}.
 */
public class MainActivity extends Activity {

    private static final int UMBRAL_STOCK_BAJO = 5;

    private static final int COLOR_FONDO = Color.parseColor("#F5F7FA");
    private static final int COLOR_BLANCO = Color.parseColor("#FFFFFF");
    private static final int COLOR_BORDE = Color.parseColor("#DCE2EB");
    private static final int COLOR_TEXTO = Color.parseColor("#17202A");
    private static final int COLOR_TEXTO_SEC = Color.parseColor("#5D6D7E");

    private static final int COLOR_VERDE = Color.parseColor("#16A34A");
    private static final int COLOR_VERDE_FONDO = Color.parseColor("#F0FDF4");
    private static final int COLOR_VERDE_BORDE = Color.parseColor("#BBF7D0");
    private static final int COLOR_VERDE_TEXTO = Color.parseColor("#15803D");

    private static final int COLOR_AZUL = Color.parseColor("#2563EB");
    private static final int COLOR_AZUL_FONDO = Color.parseColor("#EFF6FF");
    private static final int COLOR_AZUL_BORDE = Color.parseColor("#BFDBFE");
    private static final int COLOR_AZUL_TEXTO = Color.parseColor("#1D4ED8");

    private static final int COLOR_ROJO = Color.parseColor("#DC2626");
    private static final int COLOR_ROJO_FONDO = Color.parseColor("#FEF2F2");
    private static final int COLOR_ROJO_BORDE = Color.parseColor("#FECACA");
    private static final int COLOR_ROJO_TEXTO = Color.parseColor("#B91C1C");

    private static final int COLOR_AMBAR_FONDO = Color.parseColor("#FEF3C7");
    private static final int COLOR_AMBAR_BORDE = Color.parseColor("#FDE68A");
    private static final int COLOR_AMBAR_TEXTO = Color.parseColor("#92400E");

    private static final int COLOR_GRIS_SUAVE = Color.parseColor("#EEF2F6");

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yy HH:mm");

    private GestorApretado gestor;
    private FirebaseApretadosRepository repositorioNube;
    private ScheduledExecutorService sincronizadorNube;
    private String saborSeleccionado;

    // Vistas superiores
    private TextView txtModoCobro;
    private TextView txtIngresos;
    private TextView txtPerdidas;
    private TextView txtBalance;
    private LinearLayout cajaBanner;
    private TextView txtBanner;

    // Lista central de sabores
    private LinearLayout contenedorSabores;
    private Button btnVerHistorial;

    // Panel inferior de atención rápida
    private TextView txtSaborActivo;
    private TextView txtTotalEstimado;
    private EditText edtCantidad;
    private Button btnVender;
    private Button btnReabastecer;
    private Button btnPerdida;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        File archivoInv = new File(getFilesDir(), "inventario.csv");
        File archivoMov = new File(getFilesDir(), "movimientos.csv");
        ArchivoApretadosRepository respaldoLocal = new ArchivoApretadosRepository(
                archivoInv.toPath(),
                archivoMov.toPath()
        );
        repositorioNube = new FirebaseApretadosRepository(respaldoLocal);
        RepositorioApretados repositorio = repositorioNube;
        gestor = new GestorApretado(repositorio);

        setContentView(construirPantallaPrincipal());
        sincronizarAlAbrir();
    }

    @Override
    protected void onResume() {
        super.onResume();
        iniciarSincronizacionAutomatica();
    }

    @Override
    protected void onPause() {
        detenerSincronizacionAutomatica();
        super.onPause();
        try {
            gestor.guardar();
        } catch (RuntimeException ignored) {
            // Respaldo silencioso al minimizar la app
        }
    }

    private void iniciarSincronizacionAutomatica() {
        detenerSincronizacionAutomatica();
        sincronizadorNube = Executors.newSingleThreadScheduledExecutor();
        sincronizadorNube.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                final FirebaseApretadosRepository.EstadoSincronizado remoto =
                        repositorioNube.comprobarCambiosRemotos();
                if (remoto != null) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                gestor.cargarDatos(remoto.getInventario(), remoto.getMovimientos());
                                refrescarPantalla();
                                mostrarBannerExito("☁ Sincronizado desde otro dispositivo ("
                                        + LocalTime.now().format(FORMATO_HORA) + ")");
                            } catch (RuntimeException ignored) {
                                // Mantiene estabilidad ante respuestas parciales
                            }
                        }
                    });
                }
            }
        }, 1, 4, TimeUnit.SECONDS);
    }

    private void detenerSincronizacionAutomatica() {
        if (sincronizadorNube != null) {
            sincronizadorNube.shutdownNow();
            sincronizadorNube = null;
        }
    }

    private View construirPantallaPrincipal() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setFitsSystemWindows(true);
        raiz.setBackgroundColor(COLOR_FONDO);
        raiz.setPadding(dp(14), dp(12), dp(14), dp(12));

        // 1. Encabezado + Regla de Cobro
        raiz.addView(crearEncabezado());
        raiz.addView(espacioVertical(8));

        // 2. Tarjetas de Ingresos, Pérdidas y Balance
        raiz.addView(crearFilaResumen());
        raiz.addView(espacioVertical(8));

        // 3. Banner amigable de avisos
        raiz.addView(crearBanner());
        raiz.addView(espacioVertical(10));

        // 4. Barra de sección de Sabores + botones Historial y + Nuevo Sabor
        raiz.addView(crearBarraSabores());
        raiz.addView(espacioVertical(6));

        // 5. Lista deslizable de sabores (ocupa el espacio flexible central)
        ScrollView scrollSabores = new ScrollView(this);
        scrollSabores.setFillViewport(true);
        LinearLayout.LayoutParams paramsScroll = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f
        );
        scrollSabores.setLayoutParams(paramsScroll);

        contenedorSabores = new LinearLayout(this);
        contenedorSabores.setOrientation(LinearLayout.VERTICAL);
        scrollSabores.addView(contenedorSabores);
        raiz.addView(scrollSabores);

        raiz.addView(espacioVertical(8));

        // 6. Panel inferior fijo de Atención Rápida (cómodo para el pulgar)
        raiz.addView(crearPanelAtencionRapida());

        return raiz;
    }

    private View crearEncabezado() {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView titulo = new TextView(this);
        titulo.setText("Heladería Lorena");
        titulo.setTextColor(COLOR_TEXTO);
        titulo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        titulo.setTypeface(Typeface.DEFAULT_BOLD);

        TextView subtitulo = new TextView(this);
        subtitulo.setText("Venta y control rápido de apretados");
        subtitulo.setTextColor(COLOR_TEXTO_SEC);
        subtitulo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        textos.addView(titulo);
        textos.addView(subtitulo);

        txtModoCobro = new TextView(this);
        txtModoCobro.setText("Cobro Normal");
        txtModoCobro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txtModoCobro.setTypeface(Typeface.DEFAULT_BOLD);
        txtModoCobro.setTextColor(COLOR_AZUL_TEXTO);
        txtModoCobro.setPadding(dp(12), dp(8), dp(12), dp(8));
        txtModoCobro.setBackground(crearFondoRedondeado(COLOR_AZUL_FONDO, COLOR_AZUL_BORDE, 10));
        txtModoCobro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarDialogoReglaCobro();
            }
        });

        fila.addView(textos);
        fila.addView(txtModoCobro);
        return fila;
    }

    private View crearFilaResumen() {
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);

        txtIngresos = new TextView(this);
        txtPerdidas = new TextView(this);
        txtBalance = new TextView(this);

        View cardIngresos = crearTarjetaKpi("INGRESOS", txtIngresos, COLOR_VERDE_FONDO, COLOR_VERDE_BORDE, COLOR_VERDE_TEXTO);
        View cardPerdidas = crearTarjetaKpi("PÉRDIDAS", txtPerdidas, COLOR_ROJO_FONDO, COLOR_ROJO_BORDE, COLOR_ROJO_TEXTO);
        View cardBalance = crearTarjetaKpi("BALANCE", txtBalance, COLOR_AZUL_FONDO, COLOR_AZUL_BORDE, COLOR_AZUL_TEXTO);

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        p1.rightMargin = dp(6);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        p2.rightMargin = dp(6);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);

        fila.addView(cardIngresos, p1);
        fila.addView(cardPerdidas, p2);
        fila.addView(cardBalance, p3);
        return fila;
    }

    private View crearTarjetaKpi(String etiqueta, TextView valorView, int fondo, int borde, int colorValor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(8), dp(10), dp(8));
        card.setBackground(crearFondoRedondeado(fondo, borde, 12));

        TextView lbl = new TextView(this);
        lbl.setText(etiqueta);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(COLOR_TEXTO_SEC);

        valorView.setText("₡0");
        valorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        valorView.setTypeface(Typeface.DEFAULT_BOLD);
        valorView.setTextColor(colorValor);

        card.addView(lbl);
        card.addView(valorView);
        return card;
    }

    private View crearBanner() {
        cajaBanner = new LinearLayout(this);
        cajaBanner.setOrientation(LinearLayout.HORIZONTAL);
        cajaBanner.setPadding(dp(12), dp(8), dp(12), dp(8));
        cajaBanner.setBackground(crearFondoRedondeado(COLOR_AZUL_FONDO, COLOR_AZUL_BORDE, 10));

        txtBanner = new TextView(this);
        txtBanner.setText("Listo para atender.");
        txtBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        txtBanner.setTypeface(Typeface.DEFAULT_BOLD);
        txtBanner.setTextColor(COLOR_AZUL_TEXTO);

        cajaBanner.addView(txtBanner);
        return cajaBanner;
    }

    private View crearBarraSabores() {
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.HORIZONTAL);
        barra.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new TextView(this);
        lbl.setText("Inventario de Sabores");
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(COLOR_TEXTO);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        btnVerHistorial = crearBoton("Historial (0)", COLOR_BLANCO, COLOR_TEXTO, COLOR_BORDE, 12);
        btnVerHistorial.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams paramsHist = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)
        );
        paramsHist.rightMargin = dp(8);
        btnVerHistorial.setLayoutParams(paramsHist);
        btnVerHistorial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarDialogoHistorial();
            }
        });

        Button btnNuevoSabor = crearBoton("+ Nuevo Sabor", COLOR_AZUL, COLOR_BLANCO, COLOR_AZUL, 12.5f);
        btnNuevoSabor.setPadding(dp(12), dp(6), dp(12), dp(6));
        btnNuevoSabor.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)
        ));
        btnNuevoSabor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mostrarDialogoNuevoSabor();
            }
        });

        barra.addView(lbl);
        barra.addView(btnVerHistorial);
        barra.addView(btnNuevoSabor);
        return barra;
    }

    private View crearPanelAtencionRapida() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(12));
        panel.setBackground(crearFondoRedondeado(COLOR_BLANCO, COLOR_BORDE, 14));

        // Fila superior: sabor seleccionado + total estimado
        LinearLayout filaInfo = new LinearLayout(this);
        filaInfo.setOrientation(LinearLayout.HORIZONTAL);
        filaInfo.setGravity(Gravity.CENTER_VERTICAL);

        txtSaborActivo = new TextView(this);
        txtSaborActivo.setText("Toca un sabor arriba");
        txtSaborActivo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        txtSaborActivo.setTypeface(Typeface.DEFAULT_BOLD);
        txtSaborActivo.setTextColor(COLOR_TEXTO);
        txtSaborActivo.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        txtTotalEstimado = new TextView(this);
        txtTotalEstimado.setText("Total: ₡0.00");
        txtTotalEstimado.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        txtTotalEstimado.setTypeface(Typeface.DEFAULT_BOLD);
        txtTotalEstimado.setTextColor(COLOR_VERDE_TEXTO);

        filaInfo.addView(txtSaborActivo);
        filaInfo.addView(txtTotalEstimado);

        // Fila de cantidad: [-] [input] [+] + botones rápidos [1] [2] [3] [5] [10]
        LinearLayout filaCantidad = new LinearLayout(this);
        filaCantidad.setOrientation(LinearLayout.HORIZONTAL);
        filaCantidad.setGravity(Gravity.CENTER_VERTICAL);

        Button btnMenos = crearBoton("−", COLOR_GRIS_SUAVE, COLOR_TEXTO, COLOR_BORDE, 18);
        btnMenos.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(40)));
        btnMenos.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ajustarCantidad(-1);
            }
        });

        edtCantidad = new EditText(this);
        edtCantidad.setText("1");
        edtCantidad.setInputType(InputType.TYPE_CLASS_NUMBER);
        edtCantidad.setGravity(Gravity.CENTER);
        edtCantidad.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        edtCantidad.setTypeface(Typeface.DEFAULT_BOLD);
        edtCantidad.setTextColor(COLOR_TEXTO);
        edtCantidad.setPadding(dp(4), dp(4), dp(4), dp(4));
        edtCantidad.setBackground(crearFondoRedondeado(COLOR_BLANCO, COLOR_BORDE, 8));
        LinearLayout.LayoutParams paramsInput = new LinearLayout.LayoutParams(dp(58), dp(40));
        paramsInput.leftMargin = dp(6);
        paramsInput.rightMargin = dp(6);
        edtCantidad.setLayoutParams(paramsInput);
        edtCantidad.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                actualizarTotalEstimado();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        Button btnMas = crearBoton("+", COLOR_GRIS_SUAVE, COLOR_TEXTO, COLOR_BORDE, 18);
        LinearLayout.LayoutParams paramsMas = new LinearLayout.LayoutParams(dp(44), dp(40));
        paramsMas.rightMargin = dp(8);
        btnMas.setLayoutParams(paramsMas);
        btnMas.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ajustarCantidad(1);
            }
        });

        filaCantidad.addView(btnMenos);
        filaCantidad.addView(edtCantidad);
        filaCantidad.addView(btnMas);

        int[] presets = {1, 2, 3, 5};
        for (int i = 0; i < presets.length; i++) {
            final int valorPreset = presets[i];
            Button btnP = crearBoton(String.valueOf(valorPreset), COLOR_GRIS_SUAVE, COLOR_TEXTO, COLOR_BORDE, 12.5f);
            btnP.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
            if (i < presets.length - 1) {
                lp.rightMargin = dp(4);
            }
            btnP.setLayoutParams(lp);
            btnP.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    edtCantidad.setText(String.valueOf(valorPreset));
                    actualizarTotalEstimado();
                }
            });
            filaCantidad.addView(btnP);
        }

        // Botón principal grande: VENDER
        btnVender = crearBoton("REGISTRAR VENTA", COLOR_VERDE, COLOR_BLANCO, COLOR_VERDE, 15.5f);
        btnVender.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        btnVender.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ejecutarVenta();
            }
        });

        // Fila secundaria: Reabastecer y Registrar Pérdida
        LinearLayout filaSecundaria = new LinearLayout(this);
        filaSecundaria.setOrientation(LinearLayout.HORIZONTAL);

        btnReabastecer = crearBoton("+ Reabastecer", COLOR_AZUL, COLOR_BLANCO, COLOR_AZUL, 13.5f);
        LinearLayout.LayoutParams lpReab = new LinearLayout.LayoutParams(0, dp(42), 1.0f);
        lpReab.rightMargin = dp(8);
        btnReabastecer.setLayoutParams(lpReab);
        btnReabastecer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ejecutarReabastecimiento();
            }
        });

        btnPerdida = crearBoton("Pérdida / Merma", COLOR_ROJO, COLOR_BLANCO, COLOR_ROJO, 13.5f);
        btnPerdida.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1.0f));
        btnPerdida.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ejecutarPerdida();
            }
        });

        filaSecundaria.addView(btnReabastecer);
        filaSecundaria.addView(btnPerdida);

        panel.addView(filaInfo);
        panel.addView(espacioVertical(8));
        panel.addView(filaCantidad);
        panel.addView(espacioVertical(8));
        panel.addView(btnVender);
        panel.addView(espacioVertical(6));
        panel.addView(filaSecundaria);

        return panel;
    }

    // ======================== SINCRONIZACIÓN Y ACTUALIZACIÓN VISUAL ========================

    private void sincronizarAlAbrir() {
        try {
            gestor.cargar();
            if (gestor.getInventario().isEmpty()) {
                mostrarBannerInfo("Bienvenida. Toca '+ Nuevo Sabor' para registrar tus apretados.");
            } else {
                saborSeleccionado = gestor.getInventario().get(0).getSabor();
                mostrarBannerExito("Datos listos (" + gestor.getInventario().size() + " sabores cargados).");
            }
        } catch (PersistenciaException ex) {
            mostrarBannerAdvertencia("Se inició con datos nuevos. Tus próximas ventas se guardarán automáticamente.");
        } catch (RuntimeException ex) {
            mostrarBannerInfo("Listo para comenzar.");
        }
        refrescarPantalla();
    }

    private boolean guardarSincronizado() {
        try {
            gestor.guardar();
            return true;
        } catch (PersistenciaException ex) {
            mostrarAlertaAmigable(
                    "Problema al guardar",
                    "La operación se aplicó en pantalla, pero ocurrió un inconveniente al guardar en la memoria del teléfono."
            );
            return false;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void refrescarPantalla() {
        // 1. Resumen financiero
        double ingresos = gestor.getTotalIngresos();
        double perdidas = gestor.getTotalPerdidas();
        double balance = gestor.getBalance();

        txtIngresos.setText(formatearMoneda(ingresos));
        txtPerdidas.setText(formatearMoneda(perdidas));
        txtBalance.setText((balance < 0 ? "-" : "") + formatearMoneda(Math.abs(balance)));
        txtBalance.setTextColor(balance < 0 ? COLOR_ROJO_TEXTO : COLOR_AZUL_TEXTO);

        // 2. Regla de cobro activa
        ReglaCobro regla = gestor.getReglaCobro();
        if (regla instanceof CobroPromocion) {
            CobroPromocion promo = (CobroPromocion) regla;
            txtModoCobro.setText("Promo: " + promo.getCantidadPromo() + "+ a " + formatearMoneda(promo.getPrecioPromo()));
            txtModoCobro.setTextColor(COLOR_VERDE_TEXTO);
            txtModoCobro.setBackground(crearFondoRedondeado(COLOR_VERDE_FONDO, COLOR_VERDE_BORDE, 10));
        } else {
            txtModoCobro.setText("Cobro: Normal ▾");
            txtModoCobro.setTextColor(COLOR_AZUL_TEXTO);
            txtModoCobro.setBackground(crearFondoRedondeado(COLOR_AZUL_FONDO, COLOR_AZUL_BORDE, 10));
        }

        // 3. Contador de historial
        btnVerHistorial.setText("Historial (" + gestor.getMovimientos().size() + ")");

        // 4. Tarjetas táctiles de sabores
        contenedorSabores.removeAllViews();
        List<Apretado> inventario = gestor.getInventario();

        if (saborSeleccionado != null && gestor.buscarSabor(saborSeleccionado) == null) {
            saborSeleccionado = inventario.isEmpty() ? null : inventario.get(0).getSabor();
        } else if (saborSeleccionado == null && !inventario.isEmpty()) {
            saborSeleccionado = inventario.get(0).getSabor();
        }

        if (inventario.isEmpty()) {
            LinearLayout vacio = new LinearLayout(this);
            vacio.setOrientation(LinearLayout.VERTICAL);
            vacio.setGravity(Gravity.CENTER);
            vacio.setPadding(dp(20), dp(28), dp(20), dp(28));
            vacio.setBackground(crearFondoRedondeado(COLOR_BLANCO, COLOR_BORDE, 14));

            TextView msg = new TextView(this);
            msg.setText("Aún no hay sabores registrados.\nToca '+ Nuevo Sabor' arriba a la derecha para agregar Coco, Mora, Maní, etc.");
            msg.setGravity(Gravity.CENTER);
            msg.setTextColor(COLOR_TEXTO_SEC);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            vacio.addView(msg);
            contenedorSabores.addView(vacio);
        } else {
            for (int i = 0; i < inventario.size(); i++) {
                final Apretado ap = inventario.get(i);
                boolean activo = saborSeleccionado != null && ap.getSabor().equalsIgnoreCase(saborSeleccionado);
                View item = crearTarjetaSabor(ap, activo);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                );
                lp.bottomMargin = dp(8);
                contenedorSabores.addView(item, lp);
            }
        }

        actualizarPanelSeleccion();
    }

    private View crearTarjetaSabor(final Apretado ap, boolean seleccionado) {
        int disp = ap.getCantidadDisponible();

        int fondoCard = COLOR_BLANCO;
        int bordeCard = seleccionado ? COLOR_AZUL : COLOR_BORDE;
        int grosorBorde = seleccionado ? dp(2) : dp(1);

        String textoEstado;
        int fondoBadge;
        int textoBadge;

        if (disp == 0) {
            fondoCard = seleccionado ? COLOR_ROJO_FONDO : Color.parseColor("#FFF8F8");
            textoEstado = "⛔ Agotado (0)";
            fondoBadge = COLOR_ROJO_FONDO;
            textoBadge = COLOR_ROJO_TEXTO;
        } else if (disp <= UMBRAL_STOCK_BAJO) {
            fondoCard = seleccionado ? COLOR_AMBAR_FONDO : Color.parseColor("#FFFDF5");
            textoEstado = "⚠️ Queda poco: " + disp;
            fondoBadge = COLOR_AMBAR_FONDO;
            textoBadge = COLOR_AMBAR_TEXTO;
        } else {
            if (seleccionado) {
                fondoCard = COLOR_AZUL_FONDO;
            }
            textoEstado = "✅ Disp: " + disp;
            fondoBadge = COLOR_VERDE_FONDO;
            textoBadge = COLOR_VERDE_TEXTO;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fondoCard);
        drawable.setCornerRadius(dp(12));
        drawable.setStroke(grosorBorde, bordeCard);
        card.setBackground(drawable);

        LinearLayout colIzq = new LinearLayout(this);
        colIzq.setOrientation(LinearLayout.VERTICAL);
        colIzq.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView nombre = new TextView(this);
        nombre.setText((seleccionado ? "● " : "") + ap.getSabor());
        nombre.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        nombre.setTypeface(Typeface.DEFAULT_BOLD);
        nombre.setTextColor(seleccionado ? COLOR_AZUL_TEXTO : COLOR_TEXTO);

        TextView precio = new TextView(this);
        precio.setText("Precio unitario: " + formatearMoneda(ap.getPrecioUnitario()));
        precio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        precio.setTextColor(COLOR_TEXTO_SEC);

        colIzq.addView(nombre);
        colIzq.addView(precio);

        TextView badge = new TextView(this);
        badge.setText(textoEstado);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(textoBadge);
        badge.setPadding(dp(10), dp(6), dp(10), dp(6));
        badge.setBackground(crearFondoRedondeado(fondoBadge, textoBadge, 8));

        Button btnEliminar = crearBoton("✕", COLOR_ROJO_FONDO, COLOR_ROJO_TEXTO, COLOR_ROJO_BORDE, 13);
        btnEliminar.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams paramsElim = new LinearLayout.LayoutParams(dp(34), dp(34));
        paramsElim.leftMargin = dp(8);
        btnEliminar.setLayoutParams(paramsElim);
        btnEliminar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmarEliminarSabor(ap);
            }
        });

        card.addView(colIzq);
        card.addView(badge);
        card.addView(btnEliminar);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saborSeleccionado = ap.getSabor();
                refrescarPantalla();
            }
        });

        return card;
    }

    private void confirmarEliminarSabor(final Apretado ap) {
        String nota = ap.getCantidadDisponible() > 0
                ? "\nActualmente tiene " + ap.getCantidadDisponible() + " unidad(es) en stock."
                : "";
        new AlertDialog.Builder(this)
                .setTitle("Eliminar sabor")
                .setMessage("¿Deseas eliminar '" + ap.getSabor() + "' del inventario?"
                        + nota + "\n(El historial anterior se conservará).")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Sí, eliminar", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        try {
                            String eliminado = ap.getSabor();
                            gestor.eliminarSabor(eliminado);
                            guardarSincronizado();
                            if (saborSeleccionado != null && saborSeleccionado.equalsIgnoreCase(eliminado)) {
                                saborSeleccionado = null;
                            }
                            refrescarPantalla();
                            mostrarBannerAdvertencia("Sabor eliminado: " + eliminado);
                        } catch (IllegalArgumentException ex) {
                            mostrarAlertaAmigable("No se pudo eliminar", ex.getMessage());
                        }
                    }
                })
                .show();
    }

    private void actualizarPanelSeleccion() {
        Apretado ap = saborSeleccionado != null ? gestor.buscarSabor(saborSeleccionado) : null;
        boolean habilitado = ap != null;

        btnVender.setEnabled(habilitado);
        btnReabastecer.setEnabled(habilitado);
        btnPerdida.setEnabled(habilitado);
        btnVender.setAlpha(habilitado ? 1.0f : 0.45f);
        btnReabastecer.setAlpha(habilitado ? 1.0f : 0.45f);
        btnPerdida.setAlpha(habilitado ? 1.0f : 0.45f);

        if (!habilitado) {
            txtSaborActivo.setText("Agrega o elige un sabor");
            txtTotalEstimado.setText("Total: ₡0");
            return;
        }

        txtSaborActivo.setText(ap.getSabor() + " (" + ap.getCantidadDisponible() + " disp.)");
        actualizarTotalEstimado();
    }

    private void actualizarTotalEstimado() {
        Apretado ap = saborSeleccionado != null ? gestor.buscarSabor(saborSeleccionado) : null;
        if (ap == null) {
            txtTotalEstimado.setText("Total: ₡0");
            txtTotalEstimado.setTextColor(COLOR_TEXTO_SEC);
            return;
        }

        Integer cant = leerCantidad();
        if (cant == null || cant <= 0) {
            txtTotalEstimado.setText("Indica cant. > 0");
            txtTotalEstimado.setTextColor(COLOR_AMBAR_TEXTO);
            return;
        }

        try {
            double total = gestor.getReglaCobro().calcularTotal(ap, cant);
            txtTotalEstimado.setText("Cobrar: " + formatearMoneda(total));
            txtTotalEstimado.setTextColor(COLOR_VERDE_TEXTO);
        } catch (IllegalArgumentException ex) {
            txtTotalEstimado.setText("Mín. promo no alcanzado");
            txtTotalEstimado.setTextColor(COLOR_AMBAR_TEXTO);
        }
    }

    // ======================== OPERACIONES DELEGADAS A NEGOCIO ========================

    private void ejecutarVenta() {
        Apretado ap = exigirSabor();
        if (ap == null) {
            return;
        }
        Integer cant = exigirCantidad();
        if (cant == null) {
            return;
        }

        try {
            IngresoVenta venta = gestor.vender(ap.getSabor(), cant);
            guardarSincronizado();
            edtCantidad.setText("1");
            refrescarPantalla();
            mostrarBannerExito(String.format(
                    Locale.US,
                    "✓ Venta: %d x %s — Cobrar %s (%s)",
                    venta.getCantidad(),
                    venta.getSabor(),
                    formatearMoneda(venta.getMonto()),
                    LocalTime.now().format(FORMATO_HORA)
            ));
        } catch (IllegalArgumentException ex) {
            mostrarAvisoStockODatos("No se pudo realizar la venta", ap, ex.getMessage());
        } catch (RuntimeException ex) {
            mostrarAlertaAmigable("Aviso", "Por favor revisa la cantidad e inténtalo nuevamente.");
        }
    }

    private void ejecutarReabastecimiento() {
        Apretado ap = exigirSabor();
        if (ap == null) {
            return;
        }
        Integer cant = exigirCantidad();
        if (cant == null) {
            return;
        }

        try {
            gestor.reabastecer(ap.getSabor(), cant);
            guardarSincronizado();
            edtCantidad.setText("1");
            refrescarPantalla();
            Apretado actualizado = gestor.buscarSabor(ap.getSabor());
            int nuevoDisp = actualizado != null ? actualizado.getCantidadDisponible() : cant;
            mostrarBannerInfo("✓ Stock actualizado: +" + cant + " en " + ap.getSabor() + " (Total: " + nuevoDisp + ").");
        } catch (IllegalArgumentException ex) {
            mostrarAlertaAmigable("Cantidad no válida", ex.getMessage());
        }
    }

    private void ejecutarPerdida() {
        final Apretado ap = exigirSabor();
        if (ap == null) {
            return;
        }
        final Integer cant = exigirCantidad();
        if (cant == null) {
            return;
        }

        if (!ap.hayCantidad(cant)) {
            mostrarAvisoStockODatos(
                    "Stock insuficiente",
                    ap,
                    "Intentaste registrar " + cant + " unidad(es) de pérdida, pero solo hay " + ap.getCantidadDisponible() + "."
            );
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(14), dp(20), dp(8));

        TextView guia = new TextView(this);
        guia.setText("Baja de " + cant + " x " + ap.getSabor() + ".\nToca un motivo rápido o escríbelo:");
        guia.setTextColor(COLOR_TEXTO);
        guia.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        layout.addView(guia);
        layout.addView(espacioVertical(8));

        final EditText edtMotivo = crearCampoTexto("Bolsa rota", InputType.TYPE_CLASS_TEXT);

        LinearLayout filaChips1 = new LinearLayout(this);
        filaChips1.setOrientation(LinearLayout.HORIZONTAL);
        filaChips1.addView(crearChipMotivo("Bolsa rota", edtMotivo), new LinearLayout.LayoutParams(0, dp(38), 1f));
        filaChips1.addView(espacioHorizontal(6));
        filaChips1.addView(crearChipMotivo("Derretido", edtMotivo), new LinearLayout.LayoutParams(0, dp(38), 1f));

        LinearLayout filaChips2 = new LinearLayout(this);
        filaChips2.setOrientation(LinearLayout.HORIZONTAL);
        filaChips2.addView(crearChipMotivo("Derrame", edtMotivo), new LinearLayout.LayoutParams(0, dp(38), 1f));
        filaChips2.addView(espacioHorizontal(6));
        filaChips2.addView(crearChipMotivo("Mal estado", edtMotivo), new LinearLayout.LayoutParams(0, dp(38), 1f));

        layout.addView(filaChips1);
        layout.addView(espacioVertical(6));
        layout.addView(filaChips2);
        layout.addView(espacioVertical(10));
        layout.addView(edtMotivo);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Registrar Pérdida / Merma")
                .setView(layout)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Confirmar Pérdida", null)
                .create();

        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String motivo = edtMotivo.getText().toString().trim();
                if (motivo.isEmpty()) {
                    mostrarAlertaAmigable("Falta el motivo", "Indica brevemente el motivo de la pérdida (ej. Bolsa rota).");
                    return;
                }
                try {
                    PerdidaMerma perdida = gestor.registrarPerdida(ap.getSabor(), cant, motivo);
                    guardarSincronizado();
                    edtCantidad.setText("1");
                    refrescarPantalla();
                    mostrarBannerAdvertencia(
                            "Pérdida registrada: " + perdida.getCantidad() + " x " + perdida.getSabor()
                            + " (-" + formatearMoneda(perdida.getMonto()) + ") • " + perdida.getMotivo()
                    );
                    dialog.dismiss();
                } catch (IllegalArgumentException ex) {
                    mostrarAvisoStockODatos("No se pudo registrar la pérdida", ap, ex.getMessage());
                }
            }
        });
    }

    private Button crearChipMotivo(final String texto, final EditText destino) {
        Button b = crearBoton(texto, COLOR_GRIS_SUAVE, COLOR_TEXTO, COLOR_BORDE, 12.5f);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                destino.setText(texto);
            }
        });
        return b;
    }

    private void mostrarDialogoNuevoSabor() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(6));

        final EditText edtNombre = crearCampoTexto("", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        edtNombre.setHint("Ej. Coco, Mora en leche, Maní");

        final EditText edtPrecio = crearCampoTexto("500", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final EditText edtStock = crearCampoTexto("10", InputType.TYPE_CLASS_NUMBER);

        form.addView(crearEtiquetaCampo("Nombre del sabor:"));
        form.addView(edtNombre);
        form.addView(espacioVertical(10));
        form.addView(crearEtiquetaCampo("Precio unitario (₡):"));
        form.addView(edtPrecio);
        form.addView(espacioVertical(10));
        form.addView(crearEtiquetaCampo("Cantidad inicial disponible:"));
        form.addView(edtStock);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Agregar Nuevo Sabor")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null)
                .create();

        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String sabor = edtNombre.getText().toString().trim();
                if (sabor.isEmpty()) {
                    mostrarAlertaAmigable("Falta el nombre", "Escribe el nombre del sabor.");
                    return;
                }
                double precio;
                try {
                    precio = Double.parseDouble(edtPrecio.getText().toString().trim().replace(",", "."));
                } catch (NumberFormatException ex) {
                    mostrarAlertaAmigable("Precio inválido", "Ingresa un número válido para el precio (ej. 500).");
                    return;
                }
                int inicial;
                try {
                    inicial = Integer.parseInt(edtStock.getText().toString().trim());
                } catch (NumberFormatException ex) {
                    mostrarAlertaAmigable("Cantidad inválida", "Ingresa un número entero para la cantidad inicial.");
                    return;
                }

                try {
                    gestor.agregarSabor(sabor, precio, inicial);
                    guardarSincronizado();
                    saborSeleccionado = sabor;
                    refrescarPantalla();
                    mostrarBannerExito("✓ Sabor agregado: " + sabor + " (" + inicial + " disponibles).");
                    dialog.dismiss();
                } catch (IllegalArgumentException ex) {
                    mostrarAlertaAmigable("No se pudo agregar", ex.getMessage());
                }
            }
        });
    }

    private void mostrarDialogoReglaCobro() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(14), dp(20), dp(6));

        ReglaCobro actual = gestor.getReglaCobro();
        boolean esPromo = actual instanceof CobroPromocion;

        RadioGroup grupo = new RadioGroup(this);
        final RadioButton rbNormal = new RadioButton(this);
        rbNormal.setText("Cobro Normal (precio unitario de cada sabor)");
        rbNormal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);

        final RadioButton rbPromo = new RadioButton(this);
        rbPromo.setText("Promoción por cantidad");
        rbPromo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);

        grupo.addView(rbNormal);
        grupo.addView(rbPromo);
        if (esPromo) {
            rbPromo.setChecked(true);
        } else {
            rbNormal.setChecked(true);
        }

        int cantDef = esPromo ? ((CobroPromocion) actual).getCantidadPromo() : 3;
        double precioDef = esPromo ? ((CobroPromocion) actual).getPrecioPromo() : 400.0;

        final EditText edtCantMin = crearCampoTexto(String.valueOf(cantDef), InputType.TYPE_CLASS_NUMBER);
        final EditText edtPrecioPromo = crearCampoTexto(String.valueOf(precioDef), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        panel.addView(grupo);
        panel.addView(espacioVertical(10));
        panel.addView(crearEtiquetaCampo("Cantidad mínima para promoción:"));
        panel.addView(edtCantMin);
        panel.addView(espacioVertical(8));
        panel.addView(crearEtiquetaCampo("Precio promocional por unidad (₡):"));
        panel.addView(edtPrecioPromo);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Modo de Cobro")
                .setView(panel)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Aplicar", null)
                .create();

        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    if (rbNormal.isChecked()) {
                        gestor.setReglaCobro(new CobroNormal());
                        mostrarBannerInfo("Modo cambiado a Cobro Normal.");
                    } else {
                        int cant = Integer.parseInt(edtCantMin.getText().toString().trim());
                        double precio = Double.parseDouble(edtPrecioPromo.getText().toString().trim().replace(",", "."));
                        gestor.setReglaCobro(new CobroPromocion(cant, precio));
                        mostrarBannerExito("✓ Promoción activa: " + cant + "+ uds a " + formatearMoneda(precio) + " c/u.");
                    }
                    refrescarPantalla();
                    dialog.dismiss();
                } catch (NumberFormatException ex) {
                    mostrarAlertaAmigable("Datos inválidos", "Verifica los números de la promoción.");
                } catch (IllegalArgumentException ex) {
                    mostrarAlertaAmigable("Revisa los datos", ex.getMessage());
                }
            }
        });
    }

    private void mostrarDialogoHistorial() {
        final List<Movimiento> movs = gestor.getMovimientos();
        ScrollView scroll = new ScrollView(this);
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        lista.setPadding(dp(18), dp(12), dp(18), dp(12));

        final AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Historial de Movimientos")
                .setView(scroll)
                .setPositiveButton("Cerrar", null);

        if (!movs.isEmpty()) {
            builder.setNeutralButton("Vaciar Todo", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface d, int which) {
                    confirmarLimpiarMovimientos();
                }
            });
        }

        final AlertDialog dialog = builder.create();

        if (movs.isEmpty()) {
            TextView vacio = new TextView(this);
            vacio.setText("Todavía no hay ventas ni pérdidas registradas.");
            vacio.setTextColor(COLOR_TEXTO_SEC);
            vacio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            lista.addView(vacio);
        } else {
            for (int i = movs.size() - 1; i >= 0; i--) {
                final int indiceReal = i;
                final Movimiento m = movs.get(i);
                boolean esVenta = m instanceof IngresoVenta;

                LinearLayout filaItem = new LinearLayout(this);
                filaItem.setOrientation(LinearLayout.HORIZONTAL);
                filaItem.setGravity(Gravity.CENTER_VERTICAL);
                filaItem.setPadding(dp(12), dp(8), dp(10), dp(8));
                filaItem.setBackground(crearFondoRedondeado(
                        esVenta ? COLOR_VERDE_FONDO : COLOR_ROJO_FONDO,
                        esVenta ? COLOR_VERDE_BORDE : COLOR_ROJO_BORDE,
                        10
                ));

                LinearLayout textos = new LinearLayout(this);
                textos.setOrientation(LinearLayout.VERTICAL);
                textos.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

                TextView linea1 = new TextView(this);
                linea1.setText(m.getResumen());
                linea1.setTypeface(Typeface.DEFAULT_BOLD);
                linea1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                linea1.setTextColor(esVenta ? COLOR_VERDE_TEXTO : COLOR_ROJO_TEXTO);

                TextView linea2 = new TextView(this);
                String fecha = m.getFechaHora() != null ? m.getFechaHora().format(FORMATO_FECHA) : "";
                linea2.setText(fecha);
                linea2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                linea2.setTextColor(COLOR_TEXTO_SEC);

                textos.addView(linea1);
                textos.addView(linea2);

                Button btnBorrarMov = crearBoton("✕", COLOR_BLANCO, COLOR_ROJO_TEXTO, COLOR_ROJO_BORDE, 12.5f);
                btnBorrarMov.setPadding(0, 0, 0, 0);
                LinearLayout.LayoutParams paramsBtn = new LinearLayout.LayoutParams(dp(34), dp(34));
                paramsBtn.leftMargin = dp(8);
                btnBorrarMov.setLayoutParams(paramsBtn);
                btnBorrarMov.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        confirmarEliminarMovimiento(indiceReal, m);
                    }
                });

                filaItem.addView(textos);
                filaItem.addView(btnBorrarMov);

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                );
                lp.bottomMargin = dp(8);
                lista.addView(filaItem, lp);
            }
        }

        scroll.addView(lista);
        dialog.show();
    }

    private void confirmarEliminarMovimiento(final int indiceReal, final Movimiento m) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar movimiento")
                .setMessage("¿Deseas eliminar este movimiento?\n\n" + m.getResumen())
                .setNegativeButton("Cancelar", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        mostrarDialogoHistorial();
                    }
                })
                .setPositiveButton("Sí, eliminar", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            gestor.eliminarMovimiento(indiceReal);
                            guardarSincronizado();
                            refrescarPantalla();
                            mostrarBannerAdvertencia("Movimiento eliminado del historial.");
                            if (!gestor.getMovimientos().isEmpty()) {
                                mostrarDialogoHistorial();
                            }
                        } catch (IllegalArgumentException ex) {
                            mostrarAlertaAmigable("No se pudo eliminar", ex.getMessage());
                        }
                    }
                })
                .show();
    }

    private void confirmarLimpiarMovimientos() {
        new AlertDialog.Builder(this)
                .setTitle("Vaciar historial")
                .setMessage("¿Seguro que deseas borrar todos los movimientos?\nIngresos, pérdidas y balance volverán a ₡0.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Sí, vaciar todo", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int w) {
                        gestor.limpiarMovimientos();
                        guardarSincronizado();
                        refrescarPantalla();
                        mostrarBannerAdvertencia("Historial de movimientos vaciado.");
                    }
                })
                .show();
    }

    // ======================== UTILIDADES Y MENSAJES AMIGABLES ========================

    private void ajustarCantidad(int delta) {
        Integer actual = leerCantidad();
        int base = (actual == null || actual < 1) ? 1 : actual;
        int nueva = Math.max(1, base + delta);
        edtCantidad.setText(String.valueOf(nueva));
        actualizarTotalEstimado();
    }

    private Integer leerCantidad() {
        try {
            return Integer.parseInt(edtCantidad.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer exigirCantidad() {
        Integer cant = leerCantidad();
        if (cant == null || cant <= 0) {
            mostrarAlertaAmigable("Cantidad inválida", "Escribe una cantidad mayor a 0 (por ejemplo 1, 2 o 3).");
            return null;
        }
        return cant;
    }

    private Apretado exigirSabor() {
        Apretado ap = saborSeleccionado != null ? gestor.buscarSabor(saborSeleccionado) : null;
        if (ap == null) {
            mostrarAlertaAmigable(
                    "Selecciona un sabor",
                    gestor.getInventario().isEmpty()
                            ? "Primero agrega un sabor tocando '+ Nuevo Sabor'."
                            : "Toca uno de los sabores de la lista para seleccionarlo."
            );
        }
        return ap;
    }

    private void mostrarAvisoStockODatos(String titulo, Apretado ap, String detalle) {
        String mensaje = detalle;
        if (detalle != null && detalle.toLowerCase(Locale.ROOT).contains("stock insuficiente")) {
            int disp = ap.getCantidadDisponible();
            mensaje = disp == 0
                    ? "Ya no quedan apretados de " + ap.getSabor() + ".\nToca '+ Reabastecer' cuando ingresen más unidades."
                    : "Solo quedan " + disp + " apretado(s) de " + ap.getSabor() + " disponibles.\nAjusta la cantidad a " + disp + " o menos.";
        }
        mostrarBannerAdvertencia(titulo + ": " + detalle);
        mostrarAlertaAmigable(titulo, mensaje);
    }

    private void mostrarAlertaAmigable(String titulo, String mensaje) {
        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setPositiveButton("Entendido", null)
                .show();
    }

    private void mostrarBannerExito(String msg) {
        cajaBanner.setBackground(crearFondoRedondeado(COLOR_VERDE_FONDO, COLOR_VERDE_BORDE, 10));
        txtBanner.setTextColor(COLOR_VERDE_TEXTO);
        txtBanner.setText(msg);
    }

    private void mostrarBannerInfo(String msg) {
        cajaBanner.setBackground(crearFondoRedondeado(COLOR_AZUL_FONDO, COLOR_AZUL_BORDE, 10));
        txtBanner.setTextColor(COLOR_AZUL_TEXTO);
        txtBanner.setText(msg);
    }

    private void mostrarBannerAdvertencia(String msg) {
        cajaBanner.setBackground(crearFondoRedondeado(COLOR_AMBAR_FONDO, COLOR_AMBAR_BORDE, 10));
        txtBanner.setTextColor(COLOR_AMBAR_TEXTO);
        txtBanner.setText(msg);
    }

    private Button crearBoton(String texto, int fondo, int colorTexto, int borde, float tamanoSp) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextColor(colorTexto);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, tamanoSp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(crearFondoRedondeado(fondo, borde, 10));
        b.setStateListAnimator(null);
        return b;
    }

    private EditText crearCampoTexto(String inicial, int inputType) {
        EditText e = new EditText(this);
        e.setText(inicial);
        e.setInputType(inputType);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        e.setTextColor(COLOR_TEXTO);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(crearFondoRedondeado(COLOR_BLANCO, COLOR_BORDE, 8));
        return e;
    }

    private TextView crearEtiquetaCampo(String texto) {
        TextView t = new TextView(this);
        t.setText(texto);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(COLOR_TEXTO);
        t.setPadding(0, 0, 0, dp(4));
        return t;
    }

    private GradientDrawable crearFondoRedondeado(int colorFondo, int colorBorde, int radioDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorFondo);
        gd.setCornerRadius(dp(radioDp));
        gd.setStroke(dp(1), colorBorde);
        return gd;
    }

    private View espacioVertical(int altoDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(altoDp)));
        return v;
    }

    private View espacioHorizontal(int anchoDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(anchoDp), 1));
        return v;
    }

    private int dp(float valor) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                valor,
                getResources().getDisplayMetrics()
        ));
    }

    private String formatearMoneda(double monto) {
        if (monto == Math.rint(monto)) {
            return String.format(Locale.US, "₡%,.0f", monto);
        }
        return String.format(Locale.US, "₡%,.2f", monto);
    }
}
