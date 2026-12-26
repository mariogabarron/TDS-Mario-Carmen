package es.um.tds.gastos.controlador;

import es.um.tds.gastos.importacion.Movimiento;
import es.um.tds.gastos.modelo.CuentaCompartida;
import java.math.BigDecimal;
import java.util.List;

public record LoteImportacion(List<Movimiento> personales, List<Grupo> grupos) {
    public LoteImportacion {
        personales = List.copyOf(personales);
        grupos = List.copyOf(grupos);
    }

    public record Grupo(CuentaCompartida cuenta, boolean nueva, List<Movimiento> pagos) {
        public Grupo {
            pagos = List.copyOf(pagos);
        }

        public BigDecimal total() {
            return sumar(pagos);
        }
    }

    public int numeroPagos() {
        return grupos.stream().mapToInt(g -> g.pagos().size()).sum();
    }

    public BigDecimal totalPersonal() {
        return sumar(personales);
    }

    public BigDecimal total() {
        return grupos.stream().map(Grupo::total).reduce(totalPersonal(), BigDecimal::add);
    }

    private static BigDecimal sumar(List<Movimiento> lista) {
        return lista.stream().map(Movimiento::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
