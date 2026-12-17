package dev.carlosmoran.delifast.service;

import dev.carlosmoran.delifast.config.ClockConfig;
import dev.carlosmoran.delifast.domain.LineaPedido;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.Reparto;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Convierte pedidos del histórico en CSV o en hoja de cálculo (xlsx).
 * <ul>
 *   <li>CSV pensado para abrirlo con Excel en español: UTF-8 con BOM, separador punto y coma,
 *       decimales con coma y fechas dd/MM/yyyy HH:mm (Europe/Madrid). Los textos que Excel
 *       interpretaría como fórmula (=, @, +...) se escriben con un apóstrofo delante.</li>
 *   <li>xlsx con Apache POI en modo streaming (SXSSF): fechas e importes como valores de verdad
 *       (se pueden ordenar y sumar), cabecera fija y autofiltro.</li>
 * </ul>
 * Modo PEDIDO: una fila por pedido. Modo PRODUCTO: una fila por línea de cada pedido (producto,
 * precio, cantidad e importe), para sumar ventas por producto en la hoja de cálculo.
 * Las columnas Negocio y Localidad solo salen en la exportación de la administración.
 */
@Component
public class ExportadorPedidos {

    public static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    public static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final DateTimeFormatter FECHA_CSV = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Pattern TELEFONO = Pattern.compile("[+0-9 ()-]*");

    /** Tipo de cada columna en la hoja de cálculo. */
    private enum Tipo { TEXTO, FECHA, IMPORTE, ENTERO }

    /** Una fila del fichero: un pedido, o una línea de un pedido en el modo PRODUCTO. */
    private record Fila(Pedido pedido, LineaPedido linea) {
    }

    private record Columna(String titulo, Tipo tipo, int ancho, Function<Fila, Object> valor) {

        /** Columna que solo depende del pedido. */
        static Columna dePedido(String titulo, Tipo tipo, int ancho, Function<Pedido, Object> valor) {
            return new Columna(titulo, tipo, ancho, f -> valor.apply(f.pedido()));
        }

        static Columna deLinea(String titulo, Tipo tipo, int ancho, Function<LineaPedido, Object> valor) {
            return new Columna(titulo, tipo, ancho, f -> valor.apply(f.linea()));
        }
    }

    public FicheroExportado exportar(List<Pedido> pedidos, FormatoExportacion formato, ModoExportacion modo,
                                     boolean conNegocio, String nombreBase) {
        boolean porProducto = modo == ModoExportacion.PRODUCTO;
        List<Columna> columnas = porProducto ? columnasPorProducto(conNegocio) : columnasPorPedido(conNegocio);
        List<Fila> filas = porProducto
                ? pedidos.stream().flatMap(p -> p.getLineas().stream().map(l -> new Fila(p, l))).toList()
                : pedidos.stream().map(p -> new Fila(p, null)).toList();
        String nombre = porProducto ? nombreBase + "-productos" : nombreBase;
        return switch (formato) {
            case CSV -> new FicheroExportado(nombre + ".csv", CSV, csv(filas, columnas));
            case XLSX -> new FicheroExportado(nombre + ".xlsx", XLSX, xlsx(filas, columnas));
        };
    }

    /** Código, fecha y, en la administración, negocio y localidad: las primeras columnas de los dos modos. */
    private static List<Columna> inicio(boolean conNegocio) {
        List<Columna> c = new ArrayList<>();
        c.add(Columna.dePedido("Código", Tipo.TEXTO, 12, Pedido::getCodigo));
        c.add(Columna.dePedido("Fecha", Tipo.FECHA, 17, p -> local(p.getFechaCreacion())));
        if (conNegocio) {
            c.add(Columna.dePedido("Negocio", Tipo.TEXTO, 24, p -> p.getNegocio().getNombre()));
            c.add(Columna.dePedido("Localidad", Tipo.TEXTO, 16, p -> p.getNegocio().getLocalidad().getNombre()));
        }
        c.add(Columna.dePedido("Origen", Tipo.TEXTO, 9, p -> p.getOrigen().name()));
        c.add(Columna.dePedido("Estado", Tipo.TEXTO, 15, p -> p.getEstado().name()));
        c.add(Columna.dePedido("Cliente", Tipo.TEXTO, 22, Pedido::nombreParaMostrar));
        return c;
    }

    private static List<Columna> columnasPorPedido(boolean conNegocio) {
        List<Columna> c = inicio(conNegocio);
        c.add(Columna.dePedido("Teléfono", Tipo.TEXTO, 15, Pedido::getTelefonoContacto));
        c.add(Columna.dePedido("Dirección", Tipo.TEXTO, 34, Pedido::getDireccionEntrega));
        c.add(Columna.dePedido("Método de pago", Tipo.TEXTO, 15, p -> p.getMetodoPago().name()));
        c.add(Columna.dePedido("Productos", Tipo.TEXTO, 40, ExportadorPedidos::productos));
        c.add(Columna.dePedido("Unidades", Tipo.ENTERO, 10,
                p -> p.getLineas().stream().mapToInt(LineaPedido::getCantidad).sum()));
        c.add(Columna.dePedido("Subtotal", Tipo.IMPORTE, 11, Pedido::getSubtotal));
        c.add(Columna.dePedido("Gastos de envío", Tipo.IMPORTE, 11, Pedido::getGastosEnvio));
        c.add(Columna.dePedido("Total", Tipo.IMPORTE, 11, Pedido::getTotal));
        c.add(Columna.dePedido("Repartidor", Tipo.TEXTO, 20, ExportadorPedidos::repartidor));
        c.add(Columna.dePedido("Entregado", Tipo.FECHA, 17, p -> {
            Reparto r = p.getReparto();
            return r == null ? null : local(r.getFechaEntrega());
        }));
        c.add(Columna.dePedido("Creado por", Tipo.TEXTO, 18, p -> p.getCreadoPor() == null ? null
                : p.getCreadoPor().getNombre()));
        c.add(Columna.dePedido("Motivo de rechazo", Tipo.TEXTO, 28, Pedido::getMotivoRechazo));
        c.add(Columna.dePedido("Nota", Tipo.TEXTO, 28, Pedido::getNota));
        return c;
    }

    private static List<Columna> columnasPorProducto(boolean conNegocio) {
        List<Columna> c = inicio(conNegocio);
        c.add(Columna.dePedido("Método de pago", Tipo.TEXTO, 15, p -> p.getMetodoPago().name()));
        c.add(Columna.dePedido("Repartidor", Tipo.TEXTO, 20, ExportadorPedidos::repartidor));
        c.add(Columna.deLinea("Producto", Tipo.TEXTO, 28, LineaPedido::getNombreProducto));
        c.add(Columna.deLinea("Precio unitario", Tipo.IMPORTE, 11, LineaPedido::getPrecioUnitario));
        c.add(Columna.deLinea("Cantidad", Tipo.ENTERO, 10, LineaPedido::getCantidad));
        c.add(Columna.deLinea("Importe", Tipo.IMPORTE, 11, LineaPedido::getImporte));
        return c;
    }

    private static String repartidor(Pedido p) {
        return p.getReparto() == null ? null : p.getReparto().getRepartidor().getNombre();
    }

    private static String productos(Pedido p) {
        return p.getLineas().stream()
                .map(l -> l.getCantidad() + " x " + l.getNombreProducto())
                .collect(Collectors.joining(", "));
    }

    private static LocalDateTime local(OffsetDateTime fecha) {
        return fecha == null ? null : fecha.atZoneSameInstant(ClockConfig.ZONA).toLocalDateTime();
    }

    // ---- CSV ----

    byte[] csv(List<Fila> filas, List<Columna> columnas) {
        CSVFormat formato = CSVFormat.EXCEL.builder()
                .setDelimiter(';')
                .setHeader(columnas.stream().map(Columna::titulo).toArray(String[]::new))
                .get();
        DecimalFormat importe = new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.of("es", "ES")));
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (Writer writer = new OutputStreamWriter(salida, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF'); // BOM: Excel abre el fichero como UTF-8 (acentos y €)
            CSVPrinter csv = new CSVPrinter(writer, formato); // escribe ya la cabecera
            for (Fila f : filas) {
                List<String> fila = new ArrayList<>(columnas.size());
                for (Columna c : columnas) {
                    Object valor = c.valor().apply(f);
                    fila.add(switch (valor) {
                        case null -> "";
                        case LocalDateTime fecha -> FECHA_CSV.format(fecha);
                        case BigDecimal numero -> importe.format(numero);
                        case Integer entero -> entero.toString();
                        default -> sinFormula(valor.toString());
                    });
                }
                csv.printRecord(fila);
            }
            csv.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return salida.toByteArray();
    }

    /**
     * Evita la "inyección de fórmulas" en CSV: un texto que empieza por =, @, tabulador o
     * retorno, o por + o - sin ser un teléfono, se escribe con un apóstrofo delante.
     */
    static String sinFormula(String texto) {
        if (texto.isEmpty()) {
            return texto;
        }
        char primero = texto.charAt(0);
        boolean peligroso = primero == '=' || primero == '@' || primero == '\t' || primero == '\r'
                || ((primero == '+' || primero == '-') && !TELEFONO.matcher(texto).matches());
        return peligroso ? "'" + texto : texto;
    }

    // ---- xlsx ----

    byte[] xlsx(List<Fila> filas, List<Columna> columnas) {
        // Mantiene 100 filas en memoria y va pasando el resto a un fichero temporal.
        try (SXSSFWorkbook libro = new SXSSFWorkbook(100)) {
            SXSSFSheet hoja = libro.createSheet("Pedidos");
            var formatos = libro.createDataFormat();

            Font negrita = libro.createFont();
            negrita.setBold(true);
            CellStyle cabecera = libro.createCellStyle();
            cabecera.setFont(negrita);
            cabecera.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle fecha = libro.createCellStyle();
            fecha.setDataFormat(formatos.getFormat("dd/mm/yyyy hh:mm"));
            CellStyle dinero = libro.createCellStyle();
            dinero.setDataFormat(formatos.getFormat("#,##0.00 \"€\""));

            Row filaCabecera = hoja.createRow(0);
            for (int i = 0; i < columnas.size(); i++) {
                Cell celda = filaCabecera.createCell(i);
                celda.setCellValue(columnas.get(i).titulo());
                celda.setCellStyle(cabecera);
                hoja.setColumnWidth(i, columnas.get(i).ancho() * 256);
            }

            int numFila = 1;
            for (Fila f : filas) {
                Row fila = hoja.createRow(numFila++);
                for (int i = 0; i < columnas.size(); i++) {
                    Object valor = columnas.get(i).valor().apply(f);
                    if (valor == null) {
                        continue;
                    }
                    Cell celda = fila.createCell(i);
                    switch (valor) {
                        case LocalDateTime momento -> {
                            celda.setCellValue(momento);
                            celda.setCellStyle(fecha);
                        }
                        case BigDecimal numero -> {
                            celda.setCellValue(numero.doubleValue());
                            celda.setCellStyle(dinero);
                        }
                        case Integer entero -> celda.setCellValue(entero);
                        default -> celda.setCellValue(valor.toString());
                    }
                }
            }

            hoja.createFreezePane(0, 1);
            hoja.setAutoFilter(new CellRangeAddress(0, Math.max(0, numFila - 1), 0, columnas.size() - 1));

            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            libro.write(salida);
            return salida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
