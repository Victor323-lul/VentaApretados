/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package persistencia;

import dominio.Apretado;
import dominio.IngresoVenta;
import dominio.Movimiento;
import dominio.PerdidaMerma;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Repositorio híbrido que sincroniza automáticamente con Firebase Realtime Database
 * y mantiene respaldo local en CSV ({@link ArchivoApretadosRepository}) para funcionar
 * sin bloqueos e incluso cuando temporalmente no hay internet.
 *
 * @author victor
 */
public class FirebaseApretadosRepository implements RepositorioApretados {

    public static final String URL_FIREBASE_POR_DEFECTO =
            "https://heladeria-lorena-default-rtdb.firebaseio.com";

    private static final int TIMEOUT_MS = 4500;
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /**
     * Contenedor inmutable con una instantánea descargada desde la nube.
     */
    public static class EstadoSincronizado {
        private final List<Apretado> inventario;
        private final List<Movimiento> movimientos;

        public EstadoSincronizado(List<Apretado> inventario, List<Movimiento> movimientos) {
            this.inventario = inventario;
            this.movimientos = movimientos;
        }

        public List<Apretado> getInventario() {
            return inventario;
        }

        public List<Movimiento> getMovimientos() {
            return movimientos;
        }
    }

    private final ArchivoApretadosRepository respaldoLocal;
    private volatile String urlEndpointJson;
    private volatile String ultimaHuellaSincronizada = "";
    private volatile boolean conectadoNube = false;
    private final AtomicBoolean subidaEnCurso = new AtomicBoolean(false);

    private final ExecutorService ejecutorEscritura = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "firebase-sync-writer");
            t.setDaemon(true);
            return t;
        }
    });

    public FirebaseApretadosRepository() {
        this(URL_FIREBASE_POR_DEFECTO, new ArchivoApretadosRepository());
    }

    public FirebaseApretadosRepository(ArchivoApretadosRepository respaldoLocal) {
        this(URL_FIREBASE_POR_DEFECTO, respaldoLocal);
    }

    public FirebaseApretadosRepository(String urlBaseFirebase, ArchivoApretadosRepository respaldoLocal) {
        if (respaldoLocal == null) {
            throw new IllegalArgumentException("El repositorio de respaldo local es obligatorio.");
        }
        this.respaldoLocal = respaldoLocal;
        setUrlBaseFirebase(urlBaseFirebase);
    }

    public final void setUrlBaseFirebase(String urlBase) {
        if (urlBase == null || urlBase.trim().isEmpty()) {
            throw new IllegalArgumentException("La URL de Firebase no puede estar vacía.");
        }
        String limpia = urlBase.trim();
        while (limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        if (limpia.endsWith(".json")) {
            this.urlEndpointJson = limpia;
        } else {
            this.urlEndpointJson = limpia + "/heladeria.json";
        }
    }

    public String getUrlEndpointJson() {
        return urlEndpointJson;
    }

    public boolean isConectadoNube() {
        return conectadoNube;
    }

    @Override
    public void guardar(List<Apretado> inventario, List<Movimiento> movimientos) {
        if (inventario == null || movimientos == null) {
            throw new IllegalArgumentException("Las listas a guardar no pueden ser nulas.");
        }

        // Copia defensiva inmediata para guardar en disco local y subir en segundo plano
        final List<Apretado> copiaInv = copiarInventario(inventario);
        final List<Movimiento> copiaMov = copiarMovimientos(movimientos);

        respaldoLocal.guardar(copiaInv, copiaMov);

        final String huella = calcularHuellaEstado(copiaInv, copiaMov);
        this.ultimaHuellaSincronizada = huella;
        final String jsonPayload = serializarEstadoJson(copiaInv, copiaMov);

        subidaEnCurso.set(true);
        ejecutorEscritura.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    enviarPutJson(jsonPayload);
                    conectadoNube = true;
                } catch (IOException ignored) {
                    conectadoNube = false;
                } finally {
                    subidaEnCurso.set(false);
                }
            }
        });
    }

    @Override
    public List<Apretado> cargarInventario() {
        List<Apretado> local = respaldoLocal.cargarInventario();
        if (ultimaHuellaSincronizada.isEmpty()) {
            List<Movimiento> movLocal = respaldoLocal.cargarMovimientos();
            ultimaHuellaSincronizada = calcularHuellaEstado(local, movLocal);
        }
        return local;
    }

    @Override
    public List<Movimiento> cargarMovimientos() {
        return respaldoLocal.cargarMovimientos();
    }

    /**
     * Consulta Firebase en segundo plano (llamar fuera del hilo gráfico).
     * Retorna un nuevo {@link EstadoSincronizado} únicamente cuando hay cambios remotos nuevos;
     * retorna {@code null} si no hubo cambios o si temporalmente no hay conexión.
     */
    public EstadoSincronizado comprobarCambiosRemotos() {
        if (subidaEnCurso.get()) {
            return null;
        }

        try {
            String respuesta = hacerGetJson();
            if (respuesta == null) {
                conectadoNube = false;
                return null;
            }

            String limpia = respuesta.trim();
            conectadoNube = true;

            if ("null".equals(limpia) || limpia.isEmpty()) {
                // La base en Firebase está recién creada: si tenemos datos locales, los subimos inicialmente
                List<Apretado> invLocal = respaldoLocal.cargarInventario();
                List<Movimiento> movLocal = respaldoLocal.cargarMovimientos();
                if (!invLocal.isEmpty() || !movLocal.isEmpty()) {
                    enviarPutJson(serializarEstadoJson(invLocal, movLocal));
                    ultimaHuellaSincronizada = calcularHuellaEstado(invLocal, movLocal);
                }
                return null;
            }

            EstadoSincronizado remoto = deserializarEstadoJson(limpia);
            if (remoto == null) {
                return null;
            }

            String huellaRemota = calcularHuellaEstado(remoto.getInventario(), remoto.getMovimientos());
            if (huellaRemota.equals(ultimaHuellaSincronizada)) {
                return null; // Ya estamos al día
            }

            ultimaHuellaSincronizada = huellaRemota;
            respaldoLocal.guardar(remoto.getInventario(), remoto.getMovimientos());
            return remoto;
        } catch (Exception ignored) {
            conectadoNube = false;
            return null;
        }
    }

    // ======================== RED HTTP ========================

    private String hacerGetJson() throws IOException {
        URL url = URI.create(urlEndpointJson).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setRequestProperty("Accept", "application/json");
        conn.setUseCaches(false);

        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                return null;
            }
            try (InputStream in = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String linea;
                while ((linea = reader.readLine()) != null) {
                    sb.append(linea);
                }
                return sb.toString();
            }
        } finally {
            conn.disconnect();
        }
    }

    private void enviarPutJson(String json) throws IOException {
        URL url = URI.create(urlEndpointJson).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

        try {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(bytes);
                out.flush();
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("Respuesta HTTP no exitosa de Firebase: " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    // ======================== SERIALIZACIÓN Y PARSEO JSON PURO ========================

    static String serializarEstadoJson(List<Apretado> inventario, List<Movimiento> movimientos) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"actualizadoEn\":\"").append(LocalDateTime.now().format(FORMATO_FECHA)).append("\",");

        sb.append("\"inventario\":[");
        for (int i = 0; i < inventario.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            Apretado a = inventario.get(i);
            sb.append("{\"sabor\":\"").append(escaparJson(a.getSabor())).append("\",")
              .append("\"precioUnitario\":").append(a.getPrecioUnitario()).append(',')
              .append("\"cantidadDisponible\":").append(a.getCantidadDisponible()).append('}');
        }
        sb.append("],");

        sb.append("\"movimientos\":[");
        for (int i = 0; i < movimientos.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            Movimiento m = movimientos.get(i);
            boolean esVenta = m instanceof IngresoVenta;
            String tipo = esVenta ? "VENTA" : "PERDIDA";
            String motivo = (m instanceof PerdidaMerma) ? ((PerdidaMerma) m).getMotivo() : "";
            String fecha = m.getFechaHora() != null
                    ? m.getFechaHora().format(FORMATO_FECHA)
                    : LocalDateTime.now().format(FORMATO_FECHA);

            sb.append("{\"tipo\":\"").append(tipo).append("\",")
              .append("\"sabor\":\"").append(escaparJson(m.getSabor())).append("\",")
              .append("\"cantidad\":").append(m.getCantidad()).append(',')
              .append("\"monto\":").append(m.getMonto()).append(',')
              .append("\"fechaHora\":\"").append(escaparJson(fecha)).append("\",")
              .append("\"motivo\":\"").append(escaparJson(motivo)).append("\"}");
        }
        sb.append("]}");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    static EstadoSincronizado deserializarEstadoJson(String json) {
        Object raizObj = new MiniJsonParser(json).parse();
        if (!(raizObj instanceof Map)) {
            return null;
        }
        Map<String, Object> mapa = (Map<String, Object>) raizObj;

        List<Apretado> inventario = new ArrayList<>();
        Object invRaw = mapa.get("inventario");
        for (Map<String, Object> item : extraerListaMapas(invRaw)) {
            String sabor = comoTexto(item.get("sabor"));
            double precio = comoDouble(item.get("precioUnitario"));
            int cantidad = comoEntero(item.get("cantidadDisponible"));
            if (!sabor.isEmpty() && precio > 0 && cantidad >= 0) {
                inventario.add(new Apretado(sabor, precio, cantidad));
            }
        }

        List<Movimiento> movimientos = new ArrayList<>();
        Object movRaw = mapa.get("movimientos");
        for (Map<String, Object> item : extraerListaMapas(movRaw)) {
            String tipo = comoTexto(item.get("tipo"));
            String sabor = comoTexto(item.get("sabor"));
            int cantidad = comoEntero(item.get("cantidad"));
            double monto = comoDouble(item.get("monto"));
            String fechaTxt = comoTexto(item.get("fechaHora"));
            String motivo = comoTexto(item.get("motivo"));

            if (sabor.isEmpty() || cantidad <= 0 || monto <= 0) {
                continue;
            }
            Movimiento mov;
            if ("VENTA".equalsIgnoreCase(tipo)) {
                mov = new IngresoVenta(sabor, cantidad, monto);
            } else {
                mov = new PerdidaMerma(sabor, cantidad, monto, motivo.isEmpty() ? "Merma" : motivo);
            }
            mov.setFechaHora(parsearFechaFlexible(fechaTxt));
            movimientos.add(mov);
        }

        return new EstadoSincronizado(inventario, movimientos);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extraerListaMapas(Object nodo) {
        List<Map<String, Object>> salida = new ArrayList<>();
        if (nodo instanceof List) {
            for (Object elem : (List<?>) nodo) {
                if (elem instanceof Map) {
                    salida.add((Map<String, Object>) elem);
                }
            }
        } else if (nodo instanceof Map) {
            // Firebase a veces devuelve arreglos dispersos como objeto {"0": {...}, "1": {...}}
            for (Object elem : ((Map<?, ?>) nodo).values()) {
                if (elem instanceof Map) {
                    salida.add((Map<String, Object>) elem);
                }
            }
        }
        return salida;
    }

    private static LocalDateTime parsearFechaFlexible(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            return LocalDateTime.now();
        }
        String t = texto.trim();
        try {
            return LocalDateTime.parse(t);
        } catch (Exception ignored) {
            try {
                return OffsetDateTime.parse(t).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
            } catch (Exception ignored2) {
                return LocalDateTime.now();
            }
        }
    }

    private static String comoTexto(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static double comoDouble(Object o) {
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        try {
            return o == null ? 0.0 : Double.parseDouble(o.toString().trim());
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    private static int comoEntero(Object o) {
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return o == null ? 0 : (int) Math.round(Double.parseDouble(o.toString().trim()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String calcularHuellaEstado(List<Apretado> inv, List<Movimiento> movs) {
        StringBuilder sb = new StringBuilder();
        for (Apretado a : inv) {
            sb.append(a.getSabor()).append('|')
              .append(a.getPrecioUnitario()).append('|')
              .append(a.getCantidadDisponible()).append(';');
        }
        sb.append('#');
        for (Movimiento m : movs) {
            sb.append(m instanceof IngresoVenta ? 'V' : 'P').append('|')
              .append(m.getSabor()).append('|')
              .append(m.getCantidad()).append('|')
              .append(m.getMonto()).append(';');
        }
        return sb.toString();
    }

    private static List<Apretado> copiarInventario(List<Apretado> origen) {
        List<Apretado> copia = new ArrayList<>(origen.size());
        for (Apretado a : origen) {
            copia.add(new Apretado(a.getSabor(), a.getPrecioUnitario(), a.getCantidadDisponible()));
        }
        return copia;
    }

    private static List<Movimiento> copiarMovimientos(List<Movimiento> origen) {
        List<Movimiento> copia = new ArrayList<>(origen.size());
        for (Movimiento m : origen) {
            Movimiento clon;
            if (m instanceof IngresoVenta) {
                clon = new IngresoVenta(m.getSabor(), m.getCantidad(), m.getMonto());
            } else if (m instanceof PerdidaMerma) {
                clon = new PerdidaMerma(m.getSabor(), m.getCantidad(), m.getMonto(), ((PerdidaMerma) m).getMotivo());
            } else {
                continue;
            }
            clon.setFechaHora(m.getFechaHora());
            copia.add(clon);
        }
        return copia;
    }

    private static String escaparJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /**
     * Lector JSON ligero compatible con Java estándar y Android sin librerías externas.
     */
    private static final class MiniJsonParser {
        private final String src;
        private int pos = 0;

        MiniJsonParser(String src) {
            this.src = src;
        }

        Object parse() {
            saltarEspacios();
            if (pos >= src.length()) {
                return null;
            }
            return leerValor();
        }

        private Object leerValor() {
            saltarEspacios();
            char c = src.charAt(pos);
            if (c == '{') return leerObjeto();
            if (c == '[') return leerArreglo();
            if (c == '"') return leerCadena();
            if (c == 't' || c == 'f') return leerBooleano();
            if (c == 'n') return leerNull();
            return leerNumero();
        }

        private Map<String, Object> leerObjeto() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // '{'
            saltarEspacios();
            if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < src.length()) {
                saltarEspacios();
                String clave = leerCadena();
                saltarEspacios();
                if (pos < src.length() && src.charAt(pos) == ':') {
                    pos++;
                }
                Object valor = leerValor();
                map.put(clave, valor);
                saltarEspacios();
                if (pos < src.length() && src.charAt(pos) == ',') {
                    pos++;
                } else if (pos < src.length() && src.charAt(pos) == '}') {
                    pos++;
                    break;
                } else {
                    break;
                }
            }
            return map;
        }

        private List<Object> leerArreglo() {
            List<Object> list = new ArrayList<>();
            pos++; // '['
            saltarEspacios();
            if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < src.length()) {
                list.add(leerValor());
                saltarEspacios();
                if (pos < src.length() && src.charAt(pos) == ',') {
                    pos++;
                } else if (pos < src.length() && src.charAt(pos) == ']') {
                    pos++;
                    break;
                } else {
                    break;
                }
            }
            return list;
        }

        private String leerCadena() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    break;
                }
                if (c == '\\' && pos < src.length()) {
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 <= src.length()) {
                                sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                                pos += 4;
                            }
                            break;
                        default: sb.append(esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Boolean leerBooleano() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            pos += 5;
            return Boolean.FALSE;
        }

        private Object leerNull() {
            pos += 4;
            return null;
        }

        private Number leerNumero() {
            int inicio = pos;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            String texto = src.substring(inicio, pos);
            return Double.valueOf(texto);
        }

        private void saltarEspacios() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }
    }
}
