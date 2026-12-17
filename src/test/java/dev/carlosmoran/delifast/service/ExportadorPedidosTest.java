package dev.carlosmoran.delifast.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.carlosmoran.delifast.domain.Cliente;
import dev.carlosmoran.delifast.domain.GestorNegocio;
import dev.carlosmoran.delifast.domain.Localidad;
import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.domain.Negocio;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.Producto;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ExportadorPedidosTest {

    private final ExportadorPedidos exportador = new ExportadorPedidos();
    private Pedido app;
    private Pedido telefono;

    @BeforeEach
    void preparar() {
        Negocio sirena = new Negocio(new Localidad("Osuna", "Sevilla"), "La Sirena", "955000000", "C/ A");
        ReflectionTestUtils.setField(sirena, "gastosEnvio", new BigDecimal("2.00"));
        Producto helado = mock(Producto.class);
        when(helado.getNombre()).thenReturn("Helado de turrón");
        when(helado.getPrecio()).thenReturn(new BigDecimal("3.50"));

        Cliente antonio = mock(Cliente.class);
        when(antonio.getNombre()).thenReturn("Antonio");
        app = new Pedido(antonio, sirena, MetodoPago.EFECTIVO, "Av. Constitución 8; 2ºB", "+34 612 345 678");
        app.anadirLinea(helado, 3);
        app.calcularTotal();
        ReflectionTestUtils.setField(app, "codigo", "DF-001043");
        // 13:10 en Madrid (UTC+1 en diciembre)
        ReflectionTestUtils.setField(app, "fechaCreacion", OffsetDateTime.parse("2026-12-01T12:10:00Z"));

        GestorNegocio lola = mock(GestorNegocio.class);
        when(lola.getNombre()).thenReturn("Lola");
        telefono = Pedido.delNegocio(sirena, lola, "=SUMA(A1)", "612000000", "C/ B 1", MetodoPago.TARJETA);
        telefono.anadirLinea(helado, 1);
        telefono.calcularTotal();
        ReflectionTestUtils.setField(telefono, "codigo", "DF-001044");
        ReflectionTestUtils.setField(telefono, "fechaCreacion", OffsetDateTime.parse("2026-12-01T13:00:00Z"));
    }

    @Test
    void csvParaExcelEnEspanol() {
        FicheroExportado f = exportador.exportar(List.of(app, telefono), FormatoExportacion.CSV, ModoExportacion.PEDIDO, false,
                "pedidos-la-sirena");

        assertThat(f.nombre()).isEqualTo("pedidos-la-sirena.csv");
        assertThat(f.tipo()).isEqualTo(ExportadorPedidos.CSV);
        String texto = new String(f.contenido(), StandardCharsets.UTF_8);
        assertThat(texto).startsWith("\uFEFFCódigo;Fecha;Origen;Estado;Cliente;");
        assertThat(texto).doesNotContain("Negocio;Localidad");
        String[] filas = texto.split("\r\n");
        assertThat(filas).hasSize(3);
        assertThat(filas[1]).startsWith("DF-001043;01/12/2026 13:10;APP;RECIBIDO;Antonio;+34 612 345 678;"
                + "\"Av. Constitución 8; 2ºB\";EFECTIVO;3 x Helado de turrón;3;10,50;2,00;12,50;");
        assertThat(filas[2]).contains(";NEGOCIO;EN_PREPARACION;'=SUMA(A1);").contains(";Lola;");
    }

    @Test
    void csvConUnaFilaPorProducto() {
        Producto cucurucho = mock(Producto.class);
        when(cucurucho.getNombre()).thenReturn("Cucurucho");
        when(cucurucho.getPrecio()).thenReturn(new BigDecimal("1.20"));
        app.anadirLinea(cucurucho, 2);

        FicheroExportado f = exportador.exportar(List.of(app), FormatoExportacion.CSV, ModoExportacion.PRODUCTO, false,
                "pedidos-la-sirena");

        assertThat(f.nombre()).isEqualTo("pedidos-la-sirena-productos.csv");
        String[] filas = new String(f.contenido(), StandardCharsets.UTF_8).split("\r\n");
        assertThat(filas[0]).isEqualTo("\uFEFFCódigo;Fecha;Origen;Estado;Cliente;Método de pago;Repartidor;"
                + "Producto;Precio unitario;Cantidad;Importe");
        assertThat(filas).hasSize(3);
        assertThat(filas[1]).endsWith(";EFECTIVO;;Helado de turrón;3,50;3;10,50");
        assertThat(filas[2]).endsWith(";EFECTIVO;;Cucurucho;1,20;2;2,40");
    }

    @Test
    void sinFormulaSoloTocaLoPeligroso() {
        assertThat(ExportadorPedidos.sinFormula("=1+1")).isEqualTo("'=1+1");
        assertThat(ExportadorPedidos.sinFormula("@SUMA")).isEqualTo("'@SUMA");
        assertThat(ExportadorPedidos.sinFormula("+34 600 000 000")).isEqualTo("+34 600 000 000");
        assertThat(ExportadorPedidos.sinFormula("-2+3*cmd")).isEqualTo("'-2+3*cmd");
        assertThat(ExportadorPedidos.sinFormula("Calle Mayor")).isEqualTo("Calle Mayor");
    }

    @Test
    void xlsxConFechasEImportesDeVerdadYColumnasDeNegocio() throws Exception {
        FicheroExportado f = exportador.exportar(List.of(app), FormatoExportacion.XLSX, ModoExportacion.PEDIDO, true,
                "pedidos-delifast");

        assertThat(f.nombre()).isEqualTo("pedidos-delifast.xlsx");
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(f.contenido()))) {
            Sheet hoja = libro.getSheet("Pedidos");
            assertThat(hoja.getRow(0).getCell(2).getStringCellValue()).isEqualTo("Negocio");
            assertThat(hoja.getRow(1).getCell(0).getStringCellValue()).isEqualTo("DF-001043");
            assertThat(hoja.getRow(1).getCell(1).getLocalDateTimeCellValue())
                    .isEqualTo(LocalDateTime.of(2026, 12, 1, 13, 10));
            assertThat(hoja.getRow(1).getCell(2).getStringCellValue()).isEqualTo("La Sirena");
            assertThat(hoja.getRow(1).getCell(3).getStringCellValue()).isEqualTo("Osuna");
            int total = 14; // Código, Fecha, Negocio, Localidad, Origen, Estado, Cliente, Teléfono, Dirección, Pago, Productos, Unidades, Subtotal, Envío, Total
            assertThat(hoja.getRow(0).getCell(total).getStringCellValue()).isEqualTo("Total");
            assertThat(hoja.getRow(1).getCell(total).getNumericCellValue()).isEqualTo(12.5);
            assertThat(hoja.getPaneInformation().getHorizontalSplitPosition()).isEqualTo((short) 1);
        }
    }
}
