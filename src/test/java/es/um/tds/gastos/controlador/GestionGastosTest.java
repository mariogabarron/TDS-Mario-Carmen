
package es.um.tds.gastos.controlador;

import static org.junit.jupiter.api.Assertions.*;

import es.um.tds.gastos.ConfiguracionMemoria;
import es.um.tds.gastos.ConfiguracionSQLite;
import es.um.tds.gastos.modelo.FiltroGastos;
import es.um.tds.gastos.modelo.Gasto;
import java.time.Month;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.nio.file.Path;

import es.um.tds.gastos.persistencia.AlertasSQLite;
import es.um.tds.gastos.persistencia.BaseDatos;
import es.um.tds.gastos.persistencia.CategoriasSQLite;
import es.um.tds.gastos.persistencia.GastosSQLite;

class GestionGastosTest {

    @TempDir
    Path directorio;

    @Test
    void registrarGasto() {

        BaseDatos base = new BaseDatos(
            directorio.resolve("prueba.db")
        );

        GestionGastos gestion = new GestionGastos(
            new GastosSQLite(base),
            new CategoriasSQLite(base),
            new AlertasSQLite(base),
            base
        );

        var categoria = gestion.crearCategoria("Viajes");

        gestion.registrarGasto(
            new BigDecimal("15.00"),
            LocalDate.now(),
            categoria
        );

        assertEquals(1, gestion.getGastos().size());

        assertEquals(
            new BigDecimal("15.00"),
            gestion.calcularTotal()
        );
    }

    @Test
    void combinaCategoriasMesesYFechasInclusivas() {
        var gestion = new ConfiguracionMemoria().getGestionGastos();
        var viajes = gestion.crearCategoria("Viajes");
        var ocio = gestion.crearCategoria("Ocio");
        var desde = LocalDate.of(2026, 7, 10);
        var hasta = LocalDate.of(2026, 9, 20);
        var primero = gestion.registrarGasto(BigDecimal.ONE, desde, viajes);
        gestion.registrarGasto(BigDecimal.TEN, desde.minusDays(1), viajes);
        gestion.registrarGasto(BigDecimal.TEN, desde.plusMonths(1), viajes);
        gestion.registrarGasto(BigDecimal.TEN, hasta, gestion.getCategorias().getFirst());
        gestion.registrarGasto(BigDecimal.TEN, hasta.plusDays(1), ocio);
        var ultimo = gestion.registrarGasto(BigDecimal.ONE, hasta, ocio);
        var filtro = new FiltroGastos(Set.of(Month.JULY, Month.SEPTEMBER), Set.of(viajes, ocio), desde, hasta);
        assertEquals(List.of(primero.getId(), ultimo.getId()),
                gestion.filtrarGastos(filtro).stream().map(Gasto::getId).toList());
        assertThrows(IllegalArgumentException.class, () -> new FiltroGastos(Set.of(), Set.of(), hasta, desde));
    }

    @Test
    void rechazaCategoriasRepetidasEImportesInvalidos() {
        var gestion = new ConfiguracionMemoria().getGestionGastos();
        var categoria = gestion.crearCategoria("Viajes");
        assertThrows(IllegalArgumentException.class, () -> gestion.crearCategoria(" viajes "));
        assertThrows(IllegalArgumentException.class, () -> gestion.crearCategoria("  "));
        for (String importe : List.of("0", "-1", "3.456")) {
            assertThrows(IllegalArgumentException.class, () ->
                    gestion.registrarGasto(new BigDecimal(importe), LocalDate.of(2026, 7, 1), categoria));
        }
        assertEquals(4, gestion.getCategorias().size());
        assertTrue(gestion.getGastos().isEmpty());
    }

    @Test
    void buscarPorIdNoLeeLosDemasGastos() throws Exception {
        var db = directorio.resolve("consulta.db");
        var base = new BaseDatos(db);
        var repo = new GastosSQLite(base);
        var categoria = new CategoriasSQLite(base).listar().getFirst();
        var gasto = new Gasto(BigDecimal.ONE, LocalDate.of(2026, 7, 1), categoria);
        try (var conexion = java.sql.DriverManager.getConnection("jdbc:sqlite:" + db);
             var orden = conexion.prepareStatement(
                     "INSERT INTO gastos (id, importe, fecha, categoria_id) VALUES (?, '3.50', 'sin fecha', ?)")) {
            orden.setString(1, java.util.UUID.randomUUID().toString());
            orden.setString(2, categoria.getId().toString());
            orden.executeUpdate();
        }
        base.ejecutar(() -> {
            repo.agregar(gasto);
            assertEquals(gasto.getId(), repo.buscarPorId(gasto.getId()).orElseThrow().getId());
            assertTrue(repo.buscarPorId(java.util.UUID.randomUUID()).isEmpty());
        });
    }

    @Test
    void buscarPorIdTrasEditarReabrirYBorrar() {
        var db = directorio.resolve("identidad.db");
        var gestion = new ConfiguracionSQLite(db).getGestionGastos();
        var categoria = gestion.crearCategoria("Viajes");
        var fecha = LocalDate.of(2026, 7, 1);
        var gasto = gestion.registrarGasto(BigDecimal.ONE, fecha, categoria);
        gestion.modificarGasto(gasto, BigDecimal.TEN, fecha.plusDays(1), categoria);
        var repo = new GastosSQLite(new BaseDatos(db));
        var leido = repo.buscarPorId(gasto.getId()).orElseThrow();
        assertEquals(new BigDecimal("10.00"), leido.getImporte());
        assertEquals(fecha.plusDays(1), leido.getFecha());
        assertEquals(categoria, leido.getCategoria());
        gestion.eliminarGasto(leido);
        assertTrue(repo.buscarPorId(gasto.getId()).isEmpty());
    }
}
