package es.um.tds.gastos.importacion;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Movimiento(int fila, LocalDate fecha, String cuenta, String categoria,
                         String pagador, BigDecimal importe, String huella) {
    public boolean esPersonal() {
        return cuenta.equalsIgnoreCase("Personal");
    }
}
