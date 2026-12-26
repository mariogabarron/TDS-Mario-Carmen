package es.um.tds.gastos.controlador;

import es.um.tds.gastos.importacion.LectorMovimientos;
import es.um.tds.gastos.importacion.Movimiento;
import es.um.tds.gastos.modelo.*;
import es.um.tds.gastos.persistencia.RepositorioImportaciones;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

public abstract class Importador {
    private final GestionGastos gastos;
    private final GestionCuentas cuentas;
    private final RepositorioImportaciones importaciones;

    protected Importador(GestionGastos gastos, GestionCuentas cuentas,
                         RepositorioImportaciones importaciones) {
        this.importaciones = importaciones;
        this.gastos = gastos;
        this.cuentas = cuentas;
    }

    // Método Factoría. Cada subclase decide qué lector se instancia.
    protected abstract LectorMovimientos crearLector();

    public final LoteImportacion preparar(Path fichero) throws IOException {
        var filasLeidas = crearLector().leer(fichero);
        if (filasLeidas.isEmpty()) {
            throw new IllegalArgumentException("El fichero no contiene movimientos.");
        }
        var nuevos = new LinkedHashMap<String, Movimiento>();
        for (Movimiento fila : filasLeidas) {
            nuevos.putIfAbsent(fila.huella(), fila);
        }
        excluirRegistrados(nuevos);
        int omitidos = filasLeidas.size() - nuevos.size();
        var movimientos = nuevos.values();
        var compartidos = movimientos.stream()
                .filter(m -> !m.esPersonal())
                .collect(Collectors.groupingBy(m -> CuentaCompartida.claveNombre(m.cuenta()),
                        LinkedHashMap::new, Collectors.toList()));

        var existentes = cuentas.listar();
        var grupos = new ArrayList<LoteImportacion.Grupo>();
        for (var grupo : compartidos.entrySet()) {
            var filas = grupo.getValue();
            String nombre = filas.getFirst().cuenta();
            var coincidencias = existentes.stream()
                    .filter(c -> CuentaCompartida.claveNombre(c.nombre()).equals(grupo.getKey())).toList();
            if (coincidencias.size() > 1) {
                throw new IllegalArgumentException("Hay varias cuentas llamadas «" + nombre
                        + "». No se puede determinar el destino de los pagos.");
            }
            boolean nueva = coincidencias.isEmpty();
            CuentaCompartida cuenta;
            if (nueva) {
                var pesos = new LinkedHashMap<String, BigDecimal>();
                filas.forEach(m -> pesos.put(m.pagador(), BigDecimal.ONE));
                cuenta = new CuentaCompartida(UUID.randomUUID(), nombre, Reparto.EQUITATIVO, pesos);
            } else {
                cuenta = coincidencias.getFirst();
                for (Movimiento fila : filas) {
                    if (!cuenta.integrantes().containsKey(fila.pagador())) {
                        throw new IllegalArgumentException("Fila " + fila.fila() + ": "
                                + fila.pagador() + " no pertenece a la cuenta «" + nombre + "».");
                    }
                }
            }
            grupos.add(new LoteImportacion.Grupo(cuenta, nueva, filas));
        }
        var personales = movimientos.stream().filter(Movimiento::esPersonal)
                .sorted(Comparator.comparing(Movimiento::fecha)).toList();
        return new LoteImportacion(personales, grupos, omitidos);
    }

    private record DatosAnteriores(LocalDate fecha, BigDecimal importe, String categoria) {}

    private void excluirRegistrados(Map<String, Movimiento> nuevos) {
        var conocidas = importaciones.registradas(nuevos.keySet());
        Set<DatosAnteriores> anteriores = null;
        for (var entrada : conocidas.entrySet()) {
            Movimiento m = nuevos.get(entrada.getKey());
            if (m.esPersonal() && entrada.getValue() == null) {
                if (anteriores == null) {
                    anteriores = gastos.getGastos().stream()
                            .map(g -> new DatosAnteriores(g.getFecha(), g.getImporte(), clave(g.getCategoria().getNombre())))
                            .collect(Collectors.toSet());
                }
                if (!anteriores.contains(new DatosAnteriores(m.fecha(), m.importe(), clave(m.categoria())))) {
                    continue;
                }
            }
            nuevos.remove(m.huella());
        }
    }

    public final void confirmar(LoteImportacion lote) {
        // La vista confirma exactamente los datos revisados, sin volver a abrir el fichero.
        if (lote.vacio()) return;
        gastos.importarLote(() -> {
            var ids = new HashMap<String, UUID>();
            for (Movimiento m : lote.personales()) {
                ids.put(m.huella(), UUID.randomUUID());
            }
            importaciones.registrar(lote.huellas(), ids);
            for (var grupo : lote.grupos()) {
                if (grupo.nueva()) cuentas.agregarCuenta(grupo.cuenta());
                for (Movimiento m : grupo.pagos()) {
                    cuentas.registrarPago(grupo.cuenta(),
                            new PagoCompartido(m.pagador(), m.importe(), m.fecha(), m.categoria()));
                }
            }
            var categorias = new HashMap<String, Categoria>();
            gastos.getCategorias().forEach(c -> categorias.put(clave(c.getNombre()), c));
            var apuntes = new ArrayList<Gasto>();
            for (Movimiento m : lote.personales()) {
                Categoria categoria = categorias.computeIfAbsent(clave(m.categoria()),
                        nombre -> gastos.crearCategoria(m.categoria()));
                apuntes.add(new Gasto(ids.get(m.huella()), m.importe(), m.fecha(), categoria));
            }
            return apuntes;
        });
    }

    private static String clave(String nombre) {
        return nombre.strip().toUpperCase(Locale.ROOT);
    }
}
