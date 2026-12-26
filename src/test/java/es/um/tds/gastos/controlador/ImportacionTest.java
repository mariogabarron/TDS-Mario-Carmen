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
        Path db = carpeta.resolve("cuentas-antiguas.db");
        try (var con = DriverManager.getConnection("jdbc:sqlite:" + db);
             var orden = con.createStatement()) {
            orden.execute("CREATE TABLE cuentas (id TEXT PRIMARY KEY, nombre TEXT NOT NULL, reparto TEXT NOT NULL)");
            orden.execute("CREATE TABLE integrantes (cuenta_id TEXT, nombre TEXT, peso TEXT, posicion INTEGER, "
                    + "PRIMARY KEY (cuenta_id, nombre))");
            orden.execute("""
                INSERT INTO cuentas VALUES
                ('00000000-0000-0000-0000-000000000001', 'Piso', 'EQUITATIVO'),
                ('00000000-0000-0000-0000-000000000002', 'PISO', 'EQUITATIVO'),
                ('00000000-0000-0000-0000-000000000003', 'Personal', 'EQUITATIVO')
                """);
            orden.execute("INSERT INTO integrantes SELECT id, 'Ana', '1', 0 FROM cuentas");
        }
        var config = new ConfiguracionSQLite(db);
        var cuentas = config.getGestionCuentas();
        assertEquals(3, cuentas.listar().size());
        assertThrows(IllegalArgumentException.class,
                () -> cuentas.crearCuenta(" piso ", Reparto.EQUITATIVO, Map.of("Ana", BigDecimal.ONE)));
        var error = assertThrows(IllegalArgumentException.class, () -> importar(config, csv(PAGO)));
        assertTrue(error.getMessage().contains("varias cuentas"));
        var repo = new CuentasSQLite(new BaseDatos(db));
        assertEquals(3, repo.listar().size());
        for (var cuenta : repo.listar()) assertTrue(repo.pagos(cuenta.id()).isEmpty());
    }

    @Test
    void cuentaCreadaDespuesDeLaVistaPreviaSeReutilizaAlReintentar() throws Exception {
        Path db = carpeta.resolve("dos-ventanas.db");
        var primera = new ConfiguracionSQLite(db);
        var segunda = new ConfiguracionSQLite(db);
        var fichero = csv(PERSONAL + PAGO);
        var lector = primera.getImportador(fichero);
        var pendiente = lector.preparar(fichero);
        var piso = segunda.getGestionCuentas().crearCuenta(" PISO ", Reparto.EQUITATIVO,
                Map.of("Ana", BigDecimal.ONE, "Luis", BigDecimal.ONE));

        assertThrows(IllegalArgumentException.class, () -> lector.confirmar(pendiente));
        assertTrue(primera.getGestionGastos().getGastos().isEmpty());
        var actualizado = lector.preparar(fichero);
        assertEquals(0, actualizado.omitidos());
        assertFalse(actualizado.grupos().getFirst().nueva());
        assertEquals(piso.id(), actualizado.grupos().getFirst().cuenta().id());
        lector.confirmar(actualizado);
        var repo = new CuentasSQLite(new BaseDatos(db));
        assertEquals(1, repo.listar().size());
        assertEquals(1, repo.pagos(piso.id()).size());
        assertEquals(1, primera.getGestionGastos().getGastos().size());
    }

    @Test
    void repetirEjemploConOtroNombreTrasReabrirNoDuplicaNada() throws Exception {
        Path original = Path.of(getClass().getResource("/tds-ejemplo-datos-gastos.csv").toURI());
        Path copia = Files.copy(original, carpeta.resolve("copia.csv"));
        Path db = carpeta.resolve("repetido.db");
        var config = new ConfiguracionSQLite(db);
        config.getGestionGastos().crearAlerta(BigDecimal.ONE, PeriodoAlerta.MENSUAL, null);
        importar(config, original);
        var avisos = config.getGestionGastos().getHistorial();
        assertFalse(avisos.isEmpty());

        var otra = new ConfiguracionSQLite(db);
        otra.getGestionGastos().addObservadorAlertas(nuevas -> fail("Aviso duplicado"));
        var importador = otra.getImportador(copia);
        var lote = importador.preparar(copia);
        assertTrue(lote.vacio());
        assertEquals(29, lote.omitidos());
        importador.confirmar(lote);
        assertEquals(11, otra.getGestionGastos().getGastos().size());
        assertEquals(new BigDecimal("119.68"), otra.getGestionGastos().calcularTotal());
        assertEquals(avisos, otra.getGestionGastos().getHistorial());
        var repo = new CuentasSQLite(new BaseDatos(db));
        assertEquals(2, repo.listar().size());
        for (var cuenta : repo.listar()) assertEquals(9, repo.pagos(cuenta.id()).size());
    }

    @Test
    void omiteFilasRepetidasYConservaHoraONotaDistintas() throws Exception {
        var config = new ConfiguracionMemoria();
        Path ruta = csv(PERSONAL + PERSONAL + PAGO + PAGO);
        var importador = config.getImportador(ruta);
        var lote = importador.preparar(ruta);
        assertEquals(2, lote.omitidos());
        assertEquals(1, lote.numeroPagos());
        assertEquals(1, lote.personales().size());
        assertEquals(2, importador.preparar(ruta).omitidos());
        importador.confirmar(lote);
        var tsv = Files.writeString(carpeta.resolve("otro.tsv"),
                (CABECERA + PAGO.replace("30,", "30.00,") + PERSONAL
                        + PERSONAL.replace("1:39", "1:40") + PERSONAL.replace("Café", "Té")
                        + PAGO.replace("Pizza", "Cena")).replace(',', '\t'));
        var segundo = config.getImportador(tsv);
        var parcial = segundo.preparar(tsv);
        assertEquals(2, parcial.omitidos());
        assertEquals(2, parcial.personales().size());
        assertEquals(1, parcial.numeroPagos());
        assertEquals(new BigDecimal("39.00"), parcial.total());
        segundo.confirmar(parcial);
        assertEquals(3, config.getGestionGastos().getGastos().size());
        assertTrue(segundo.preparar(tsv).vacio());
    }

    @Test
    void unaVistaPreviaDesactualizadaNoEscribeNiBloqueaLasFilasNuevas() throws Exception {
        Path db = carpeta.resolve("dos.db");
        var primero = new ConfiguracionSQLite(db);
        var segundo = new ConfiguracionSQLite(db);
        Path nuevo = csv(PERSONAL.replace("Café", "Pan") + PERSONAL + PAGO);
        var lector = primero.getImportador(nuevo);
        var pendiente = lector.preparar(nuevo);
        Path otro = Files.writeString(carpeta.resolve("solo.csv"), CABECERA + PERSONAL);
        importar(segundo, otro);
        assertThrows(IllegalArgumentException.class, () -> lector.confirmar(pendiente));
        assertEquals(1, primero.getGestionGastos().getGastos().size());
        assertTrue(primero.getGestionCuentas().listar().isEmpty());
        var actualizado = lector.preparar(nuevo);
        assertEquals(1, actualizado.omitidos());
        assertEquals(1, actualizado.personales().size());
        assertEquals(1, actualizado.numeroPagos());
        lector.confirmar(actualizado);
        assertEquals(2, primero.getGestionGastos().getGastos().size());
    }

    @Test
    void noConfundeUnAltaManualConUnaImportacion() throws Exception {
        var config = new ConfiguracionMemoria();
        var gastos = config.getGestionGastos();
        gastos.registrarGasto(new BigDecimal("4.50"), LocalDate.of(2022, 2, 28), gastos.crearCategoria("Comida"));
        Path ruta = csv(PERSONAL);
        importar(config, ruta);
        importar(config, ruta);
        assertEquals(2, gastos.getGastos().size());
    }

    @Test
    void recuperarSoloElGastoEliminadoConservaLasEdiciones() throws Exception {
        for (Configuracion config : List.of(new ConfiguracionMemoria(),
                new ConfiguracionSQLite(carpeta.resolve("editar.db")))) {
            var ruta = csv(PERSONAL + PERSONAL.replace("1:39", "1:42") + PAGO);
            var lector = config.getImportador(ruta);
            var gestion = config.getGestionGastos();
            importar(config, ruta);
            var primero = gestion.getGastos().getFirst();
            gestion.modificarGasto(primero, BigDecimal.TEN, primero.getFecha(), primero.getCategoria());
            assertTrue(lector.preparar(ruta).vacio());
            gestion.eliminarGasto(gestion.getGastos().getLast());
            var recuperar = lector.preparar(ruta);
            assertEquals(1, recuperar.personales().size());
            assertEquals(3, recuperar.personales().getFirst().fila());
            assertEquals(2, recuperar.omitidos());
            assertEquals(0, recuperar.numeroPagos());
            lector.confirmar(recuperar);
            assertEquals(new BigDecimal("14.50"), gestion.calcularTotal());
            assertTrue(lector.preparar(ruta).vacio());
        }
    }

    @Test
    void recuperaGastosBorradosConHuellasAntiguasSinDuplicarPagos() throws Exception {
        Path ruta = Path.of(getClass().getResource("/tds-ejemplo-datos-gastos.csv").toURI());
        Path db = carpeta.resolve("huellas.db");
        var inicial = new ConfiguracionSQLite(db);
        importar(inicial, ruta);
        try (var con = DriverManager.getConnection("jdbc:sqlite:" + db);
             var orden = con.createStatement()) {
            orden.execute("CREATE TABLE antiguas (huella TEXT PRIMARY KEY NOT NULL)");
            orden.execute("INSERT INTO antiguas SELECT huella FROM movimientos_importados");
            orden.execute("DROP TABLE movimientos_importados");
            orden.execute("ALTER TABLE antiguas RENAME TO movimientos_importados");
        }
        var gestion = inicial.getGestionGastos();
        gestion.getGastos().forEach(gestion::eliminarGasto);

        var lector = new ConfiguracionSQLite(db).getImportador(ruta);
        var lote = lector.preparar(ruta);
        assertEquals(11, lote.personales().size());
        assertEquals(new BigDecimal("119.68"), lote.total());
        assertEquals(18, lote.omitidos());
        assertEquals(0, lote.numeroPagos());
        assertTrue(gestion.getGastos().isEmpty());
        lector.confirmar(lote);
        var otra = new ConfiguracionSQLite(db);
        assertTrue(otra.getImportador(ruta).preparar(ruta).vacio());
        var repo = new CuentasSQLite(new BaseDatos(db));
        for (var cuenta : repo.listar()) assertEquals(9, repo.pagos(cuenta.id()).size());
        gestion.eliminarGasto(gestion.getGastos().getFirst());
        assertEquals(1, otra.getImportador(ruta).preparar(ruta).personales().size());
    }
}
