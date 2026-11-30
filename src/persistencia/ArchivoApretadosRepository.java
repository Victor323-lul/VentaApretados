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
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementación de {@link RepositorioApretados} que persiste los datos en archivos CSV
 * con manejo controlado de errores de entrada/salida y de formato.
 *
 * @author victor
 */
public class ArchivoApretadosRepository implements RepositorioApretados {

    private static final String ENCABEZADO_INVENTARIO = "sabor,precioUnitario,cantidadDisponible";
    private static final String ENCABEZADO_MOVIMIENTOS = "tipo,sabor,cantidad,monto,fechaHora,motivo";
    private static final String TIPO_VENTA = "VENTA";
    private static final String TIPO_PERDIDA = "PERDIDA";
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final Path rutaInventario;
    private final Path rutaMovimientos;

    public ArchivoApretadosRepository() {
        this(Paths.get("datos", "inventario.csv"), Paths.get("datos", "movimientos.csv"));
    }

    public ArchivoApretadosRepository(String rutaInventario, String rutaMovimientos) {
        this(
                rutaInventario == null ? null : Paths.get(rutaInventario),
                rutaMovimientos == null ? null : Paths.get(rutaMovimientos)
        );
    }

    public ArchivoApretadosRepository(Path rutaInventario, Path rutaMovimientos) {
        if (rutaInventario == null || rutaMovimientos == null) {
            throw new IllegalArgumentException("Las rutas de los archivos no pueden ser nulas.");
        }
        this.rutaInventario = rutaInventario;
        this.rutaMovimientos = rutaMovimientos;
    }

    public Path getRutaInventario() {
        return rutaInventario;
    }

    public Path getRutaMovimientos() {
        return rutaMovimientos;
    }

    @Override
    public void guardar(List<Apretado> inventario, List<Movimiento> movimientos) {
        if (inventario == null) {
            throw new IllegalArgumentException("La lista de inventario no puede ser nula.");
        }
        if (movimientos == null) {
            throw new IllegalArgumentException("La lista de movimientos no puede ser nula.");
        }
        guardarInventarioEnDisco(inventario);
        guardarMovimientosEnDisco(movimientos);
    }

    private void guardarInventarioEnDisco(List<Apretado> inventario) {
        crearDirectorioPadreSiNoExiste(rutaInventario);
        try (BufferedWriter writer = Files.newBufferedWriter(rutaInventario, StandardCharsets.UTF_8)) {
            writer.write(ENCABEZADO_INVENTARIO);
            writer.newLine();
            for (Apretado apretado : inventario) {
                String linea = escaparCsv(apretado.getSabor())
                        + "," + apretado.getPrecioUnitario()
                        + "," + apretado.getCantidadDisponible();
                writer.write(linea);
                writer.newLine();
            }
        } catch (IOException ex) {
            throw new PersistenciaException(
                    "No se pudo guardar el inventario en el archivo: " + rutaInventario, ex
            );
        }
    }

    private void guardarMovimientosEnDisco(List<Movimiento> movimientos) {
        crearDirectorioPadreSiNoExiste(rutaMovimientos);
        try (BufferedWriter writer = Files.newBufferedWriter(rutaMovimientos, StandardCharsets.UTF_8)) {
            writer.write(ENCABEZADO_MOVIMIENTOS);
            writer.newLine();
            for (Movimiento mov : movimientos) {
                String tipo;
                String motivo = "";
                if (mov instanceof IngresoVenta) {
                    tipo = TIPO_VENTA;
                } else if (mov instanceof PerdidaMerma) {
                    tipo = TIPO_PERDIDA;
                    motivo = ((PerdidaMerma) mov).getMotivo();
                } else {
                    throw new PersistenciaException(
                            "Tipo de movimiento no soportado: " + mov.getClass().getSimpleName()
                    );
                }

                String fechaTexto = mov.getFechaHora() != null
                        ? mov.getFechaHora().format(FORMATO_FECHA)
                        : LocalDateTime.now().format(FORMATO_FECHA);

                String linea = tipo
                        + "," + escaparCsv(mov.getSabor())
                        + "," + mov.getCantidad()
                        + "," + mov.getMonto()
                        + "," + fechaTexto
                        + "," + escaparCsv(motivo);
                writer.write(linea);
                writer.newLine();
            }
        } catch (IOException ex) {
            throw new PersistenciaException(
                    "No se pudo guardar el historial de movimientos en el archivo: " + rutaMovimientos, ex
            );
        }
    }

    @Override
    public List<Apretado> cargarInventario() {
        List<Apretado> resultado = new ArrayList<>();
        if (!Files.exists(rutaInventario)) {
            return resultado;
        }

        try (BufferedReader reader = Files.newBufferedReader(rutaInventario, StandardCharsets.UTF_8)) {
            String linea;
            int numeroLinea = 0;
            while ((linea = reader.readLine()) != null) {
                numeroLinea++;
                if (linea.trim().isEmpty()) {
                    continue;
                }
                if (numeroLinea == 1 && linea.trim().equalsIgnoreCase(ENCABEZADO_INVENTARIO)) {
                    continue;
                }

                List<String> columnas = parsearLineaCsv(linea);
                if (columnas.size() != 3) {
                    throw new PersistenciaException(
                            "Formato inválido en " + rutaInventario + " (línea " + numeroLinea + "): se esperaban 3 columnas."
                    );
                }

                try {
                    String sabor = columnas.get(0).trim();
                    double precio = Double.parseDouble(columnas.get(1).trim());
                    int cantidad = Integer.parseInt(columnas.get(2).trim());
                    if (sabor.isEmpty() || precio <= 0 || cantidad < 0) {
                        throw new IllegalArgumentException("Datos de inventario fuera de rango.");
                    }
                    resultado.add(new Apretado(sabor, precio, cantidad));
                } catch (IllegalArgumentException ex) {
                    throw new PersistenciaException(
                            "Datos inválidos en " + rutaInventario + " (línea " + numeroLinea + "): " + ex.getMessage(),
                            ex
                    );
                }
            }
        } catch (IOException ex) {
            throw new PersistenciaException(
                    "Error al leer el archivo de inventario: " + rutaInventario, ex
            );
        }

        return resultado;
    }

    @Override
    public List<Movimiento> cargarMovimientos() {
        List<Movimiento> resultado = new ArrayList<>();
        if (!Files.exists(rutaMovimientos)) {
            return resultado;
        }

        try (BufferedReader reader = Files.newBufferedReader(rutaMovimientos, StandardCharsets.UTF_8)) {
            String linea;
            int numeroLinea = 0;
            while ((linea = reader.readLine()) != null) {
                numeroLinea++;
                if (linea.trim().isEmpty()) {
                    continue;
                }
                if (numeroLinea == 1 && linea.trim().equalsIgnoreCase(ENCABEZADO_MOVIMIENTOS)) {
                    continue;
                }

                List<String> columnas = parsearLineaCsv(linea);
                if (columnas.size() != 6) {
                    throw new PersistenciaException(
                            "Formato inválido en " + rutaMovimientos + " (línea " + numeroLinea + "): se esperaban 6 columnas."
                    );
                }

                try {
                    String tipo = columnas.get(0).trim();
                    String sabor = columnas.get(1).trim();
                    int cantidad = Integer.parseInt(columnas.get(2).trim());
                    double monto = Double.parseDouble(columnas.get(3).trim());
                    LocalDateTime fechaHora = LocalDateTime.parse(columnas.get(4).trim(), FORMATO_FECHA);
                    String motivo = columnas.get(5).trim();

                    Movimiento mov;
                    if (TIPO_VENTA.equalsIgnoreCase(tipo)) {
                        mov = new IngresoVenta(sabor, cantidad, monto);
                    } else if (TIPO_PERDIDA.equalsIgnoreCase(tipo)) {
                        mov = new PerdidaMerma(sabor, cantidad, monto, motivo);
                    } else {
                        throw new PersistenciaException(
                                "Tipo de movimiento desconocido '" + tipo + "' en " + rutaMovimientos + " (línea " + numeroLinea + ")."
                        );
                    }
                    mov.setFechaHora(fechaHora);
                    resultado.add(mov);
                } catch (DateTimeParseException | IllegalArgumentException ex) {
                    throw new PersistenciaException(
                            "Datos inválidos en " + rutaMovimientos + " (línea " + numeroLinea + "): " + ex.getMessage(),
                            ex
                    );
                }
            }
        } catch (IOException ex) {
            throw new PersistenciaException(
                    "Error al leer el archivo de movimientos: " + rutaMovimientos, ex
            );
        }

        return resultado;
    }

    private void crearDirectorioPadreSiNoExiste(Path ruta) {
        Path padre = ruta.toAbsolutePath().getParent();
        if (padre != null && !Files.exists(padre)) {
            try {
                Files.createDirectories(padre);
            } catch (IOException ex) {
                throw new PersistenciaException(
                        "No se pudo crear el directorio de datos: " + padre, ex
                );
            }
        }
    }

    private String escaparCsv(String valor) {
        if (valor == null) {
            return "";
        }
        boolean requiereComillas = valor.contains(",") || valor.contains("\"")
                || valor.contains("\n") || valor.contains("\r");
        if (!requiereComillas) {
            return valor;
        }
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }

    private List<String> parsearLineaCsv(String linea) {
        List<String> campos = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean enComillas = false;

        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (enComillas) {
                if (c == '"') {
                    if (i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                        actual.append('"');
                        i++;
                    } else {
                        enComillas = false;
                    }
                } else {
                    actual.append(c);
                }
            } else {
                if (c == '"') {
                    enComillas = true;
                } else if (c == ',') {
                    campos.add(actual.toString());
                    actual.setLength(0);
                } else {
                    actual.append(c);
                }
            }
        }

        if (enComillas) {
            throw new PersistenciaException("Comillas sin cerrar en línea CSV: " + linea);
        }

        campos.add(actual.toString());
        return campos;
    }
}
