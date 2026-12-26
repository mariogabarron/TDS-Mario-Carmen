package es.um.tds.gastos.controlador;

import es.um.tds.gastos.Configuracion;
import es.um.tds.gastos.ConfiguracionMemoria;
import es.um.tds.gastos.ConfiguracionSQLite;
import es.um.tds.gastos.modelo.*;
import es.um.tds.gastos.persistencia.BaseDatos;
import es.um.tds.gastos.persistencia.CuentasSQLite;
import es.um.tds.gastos.persistencia.ErrorPersistenciaException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ImportacionTest {
    @TempDir Path carpeta;

    private static final String CABECERA = "Date,Account,Category,Subcategory,Note,Payer,Amount,Currency\n";
    private static final String PERSONAL = "2/28/2022 1:39,Personal,tarjeta,Comida,Café,Me,4.50,EUR\n";
    private static final String PAGO = "3/2/2022 10:11,Piso,efectivo,Comida,Pizza,Ana,30,EUR\n";

    private Path csv(String filas) throws Exception {
        return Files.writeString(carpeta.resolve("datos.csv"), CABECERA + filas);
    }

    private void importar(Configuracion config, Path fichero) throws Exception {
        Importador importador = config.getImportador(fichero);
        importador.confirmar(importador.preparar(fichero));
    }

    @Test
    void ejemploOficialSeparaCuentasYConservaDatosAlReabrir() throws Exception {
        Path fichero = Path.of(getClass().getResource("/tds-ejemplo-datos-gastos.csv").toURI());
        Path db = carpeta.resolve("oficial.db");
        var config = new ConfiguracionSQLite(db);
        var importador = config.getImportador(fichero);
        var lote = importador.preparar(fichero);
        assertEquals(11, lote.personales().size());
        assertEquals(18, lote.numeroPagos());
        assertEquals(new BigDecimal("410.76"), lote.total());
        assertEquals(new BigDecimal("119.68"), lote.totalPersonal());
        assertTrue(config.getGestionGastos().getGastos().isEmpty());
        assertTrue(config.getGestionCuentas().listar().isEmpty());
        importador.confirmar(lote);

        var reabierta = new ConfiguracionSQLite(db);
        var gastos = reabierta.getGestionGastos();
        assertEquals(11, gastos.getGastos().size());
        assertEquals(new BigDecimal("119.68"), gastos.calcularTotal());
        assertEquals(1, gastos.getCategorias().stream().filter(c -> c.getNombre().equals("Comida")).count());

        var repo = new CuentasSQLite(new BaseDatos(db));
        var grupos = repo.listar();
        assertEquals(2, grupos.size());
        for (int i = 0; i < 2; i++) {
            var cuenta = grupos.get(i);
            assertEquals("Compartida " + (i + 1), cuenta.nombre());
            assertEquals(i == 0 ? 3 : 5, cuenta.integrantes().size());
            var pagos = repo.pagos(cuenta.id());
            assertEquals(9, pagos.size());
            assertEquals(new BigDecimal(i == 0 ? "158.80" : "132.28"),
                    pagos.stream().map(PagoCompartido::importe).reduce(BigDecimal.ZERO, BigDecimal::add));
            assertEquals(new BigDecimal("0.00"), cuenta.saldos(pagos).values().stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        var metro = repo.pagos(grupos.getFirst().id()).getFirst();
        assertEquals("Anthony", metro.pagador());
        assertEquals("Transporte Público", metro.categoria());
        assertEquals(LocalDate.of(2022, 3, 2), metro.fecha());
        assertTrue(grupos.getLast().integrantes().containsKey("Me"));
    }

    @Test
    void conservaRepartoExistenteEIntegranteQueNoPago() throws Exception {
        var config = new ConfiguracionMemoria();
        var cuentas = config.getGestionCuentas();
        var piso = cuentas.crearCuenta("Piso", Reparto.PORCENTUAL,
                Map.of("Ana", new BigDecimal("40"), "Luis", new BigDecimal("60")));
        importar(config, csv(PAGO));
        assertEquals(1, cuentas.listar().size());
        assertEquals(new BigDecimal("18.00"), cuentas.saldos(piso).get("Ana"));
        assertTrue(config.getGestionGastos().getGastos().isEmpty());
        var fallo = assertThrows(IllegalArgumentException.class,
                () -> importar(config, csv(PERSONAL + PAGO.replace("Ana", "Eva"))));
        assertTrue(fallo.getMessage().contains("Fila 3"));
        assertEquals(new BigDecimal("18.00"), cuentas.saldos(piso).get("Ana"));
        assertTrue(config.getGestionGastos().getGastos().isEmpty());
    }

    @Test
    void csvConComillasSaltosDeLineaYCabeceraReordenada() throws Exception {
        var config = new ConfiguracionMemoria();
        Path ruta = Files.writeString(carpeta.resolve("banco.CSV"),
                "\uFEFFNote,Subcategory,Amount,Currency,Date,Account,Category,Payer\r\n"
                + "\"Café, \"\"té\"\"\ny pan\",\"Pan, café\",\"5,20\",EUR,2/28/2022 1:39,Personal,tarjeta,Me\r\n");
        importar(config, ruta);
        var gasto = config.getGestionGastos().getGastos().getFirst();
        assertEquals(new BigDecimal("5.20"), gasto.getImporte());
        assertEquals("Pan, café", gasto.getCategoria().getNombre());
        assertEquals(LocalDate.of(2022, 2, 28), gasto.getFecha());
    }

    @Test
    void admiteTsvYReutilizaLaCategoriaSinDistinguirMayusculas() throws Exception {
        var config = new ConfiguracionMemoria();
        var anterior = config.getGestionGastos().crearCategoria("COMIDA");
        Path ruta = Files.writeString(carpeta.resolve("otro.tsv"), (CABECERA + PERSONAL).replace(',', '\t'));
        assertInstanceOf(ImportadorTSV.class, config.getImportador(ruta));
        importar(config, ruta);
        assertEquals(anterior, config.getGestionGastos().getGastos().getFirst().getCategoria());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2/29/2022 1:39,Personal,tarjeta,Comida,Café,Me,4.50,EUR",
            "2/28/2022 1:39,Personal,tarjeta,Comida,Café,Me,4.50,USD",
            "2/28/2022 1:39,Personal,tarjeta,Comida,Café,Me,0.001,EUR",
            "2/28/2022 1:39,Personal,tarjeta,Comida,Café,Me,-5,EUR",
            "2/28/2022 1:39,Piso,tarjeta,Comida,Café,,5,EUR", "datos,incompletos", "\"sin cerrar"})
    void filaInvalidaIndicaLineaYNoGuardaNada(String mala) throws Exception {
        var config = new ConfiguracionMemoria();
        Path fichero = csv(PERSONAL + PAGO + mala + "\n" + PERSONAL);
        var error = assertThrows(IllegalArgumentException.class, () -> importar(config, fichero));
        assertTrue(error.getMessage().contains("Fila 4"));
        assertTrue(config.getGestionGastos().getGastos().isEmpty());
        assertEquals(3, config.getGestionGastos().getCategorias().size());
        assertTrue(config.getGestionCuentas().listar().isEmpty());
    }

    @Test
    void rechazaArchivoVacioCabeceraInvalidaYFormatoDesconocido() throws Exception {
        var config = new ConfiguracionMemoria();
        Path ruta = csv("");
        for (String texto : List.of("", CABECERA, "Date,Payer\n", CABECERA.replace("Date", "Payer"))) {
            Files.writeString(ruta, texto);
            assertThrows(IllegalArgumentException.class, () -> importar(config, ruta));
        }
        assertThrows(IllegalArgumentException.class, () -> config.getImportador(Path.of("datos.pdf")));
    }

    @Test
    void revierteTodoSiFallaSQLiteYNotificaSoloTrasConfirmar() throws Exception {
        var db = carpeta.resolve("fallo.db");
        var config = new ConfiguracionSQLite(db);
        var gestion = config.getGestionGastos();
        gestion.crearAlerta(BigDecimal.ONE, PeriodoAlerta.MENSUAL, null);
        var avisos = new ArrayList<Notificacion>();
        gestion.addObservadorAlertas(nuevas -> {
            assertEquals(2, new ConfiguracionSQLite(db).getGestionGastos().getGastos().size());
            avisos.addAll(nuevas);
        });
        var fichero = csv(PAGO + PERSONAL + PERSONAL.replace("4.50", "8.00"));
        try (var con = DriverManager.getConnection("jdbc:sqlite:" + db);
             var orden = con.createStatement()) {
            orden.execute("CREATE TRIGGER rechazo BEFORE INSERT ON gastos WHEN NEW.importe = '8.00' "
                    + "BEGIN SELECT RAISE(ABORT, 'Fallo simulado'); END");
            assertThrows(ErrorPersistenciaException.class, () -> importar(config, fichero));
            orden.execute("DROP TRIGGER rechazo");
        }
        assertTrue(gestion.getGastos().isEmpty());
        assertTrue(gestion.getHistorial().isEmpty());
        assertEquals(3, gestion.getCategorias().size());
        assertTrue(config.getGestionCuentas().listar().isEmpty());
        assertTrue(avisos.isEmpty());
        importar(config, fichero);
        assertEquals(1, avisos.size());
        assertEquals(1, gestion.getHistorial().size());
        assertEquals(1, config.getGestionCuentas().listar().size());
    }

    @Test
    void conservaPagosAnterioresSinFechaNiCategoria() throws Exception {
        Path db = carpeta.resolve("anterior.db");
        try (var con = DriverManager.getConnection("jdbc:sqlite:" + db);
             var orden = con.createStatement()) {
            orden.execute("CREATE TABLE pagos (id INTEGER PRIMARY KEY, cuenta_id TEXT NOT NULL, "
                    + "pagador TEXT NOT NULL, importe TEXT NOT NULL)");
            orden.execute("INSERT INTO pagos VALUES (1, '00000000-0000-0000-0000-000000000001', 'Ana', '3.50')");
        }
        var repo = new CuentasSQLite(new BaseDatos(db));
        var anterior = repo.pagos(new java.util.UUID(0, 1)).getFirst();
        assertEquals(new PagoCompartido("Ana", new BigDecimal("3.50")), anterior);
    }

    @Test
    void rechazaCuentaAmbiguaAntesDeRegistrarPagos() throws Exception {
        var config = new ConfiguracionMemoria();
        for (String nombre : List.of("Piso", "PISO")) {
            config.getGestionCuentas().crearCuenta(nombre, Reparto.EQUITATIVO,
                    Map.of("Ana", BigDecimal.ONE, "Luis", BigDecimal.ONE));
        }
        var error = assertThrows(IllegalArgumentException.class, () -> importar(config, csv(PAGO)));
        assertTrue(error.getMessage().contains("varias cuentas"));
    }
}
