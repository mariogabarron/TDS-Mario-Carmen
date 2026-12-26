package es.um.tds.gastos.importacion;

import es.um.tds.gastos.modelo.CuentaCompartida;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Adaptador de objeto. La aplicación pide movimientos y el lector devuelve filas.
public final class AdaptadorCSV implements LectorMovimientos {
    private static final DateTimeFormatter FECHA = DateTimeFormatter
            .ofPattern("M/d/uuuu H:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    private final LectorCSV lector;

    public AdaptadorCSV(LectorCSV lector) {
        this.lector = lector;
    }

    @Override
    public List<Movimiento> leer(Path fichero) throws IOException {
        var filas = lector.leerFilas(fichero);
        if (filas.isEmpty()) throw new IllegalArgumentException("El fichero está vacío.");

        var cabecera = filas.getFirst().campos();
        Map<String, Integer> columnas = new HashMap<>();
        for (int i = 0; i < cabecera.size(); i++) {
            String nombre = cabecera.get(i).toLowerCase(Locale.ROOT);
            if (nombre.isEmpty() || columnas.put(nombre, i) != null) {
                throw new IllegalArgumentException("La cabecera tiene columnas vacías o repetidas.");
            }
        }
        for (String nombre : List.of("date", "account", "category", "subcategory", "payer", "amount", "currency")) {
            if (!columnas.containsKey(nombre)) {
                throw new IllegalArgumentException("Falta la columna " + nombre + " en la cabecera.");
            }
        }
        return filas.stream().skip(1).map(fila -> adaptar(fila, columnas)).toList();
    }

    private static String huella(String... campos) {
        var texto = new StringBuilder();
        for (String campo : campos) {
            texto.append(campo.length()).append(':').append(campo);
        }
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(texto.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Movimiento adaptar(LectorCSV.Fila fila, Map<String, Integer> columnas) {
        var datos = fila.campos();
        String error = "Fila " + fila.numero() + ": ";
        if (datos.size() != columnas.size()) {
            throw new IllegalArgumentException(error + "número de columnas incorrecto.");
        }
        String cuenta = datos.get(columnas.get("account"));
        String pagador = datos.get(columnas.get("payer"));
        // En el CSV de la UMU, Category suele ser el medio de pago.
        String categoria = datos.get(columnas.get("subcategory"));
        if (categoria.isBlank()) categoria = datos.get(columnas.get("category"));
        if (cuenta.isBlank() || categoria.isBlank() || pagador.isBlank()) {
            throw new IllegalArgumentException(error + "faltan cuenta, categoría o pagador.");
        }
        if (!"EUR".equalsIgnoreCase(datos.get(columnas.get("currency")))) {
            throw new IllegalArgumentException(error + "solo se admiten importes en EUR.");
        }
        try {
            var fecha = LocalDateTime.parse(datos.get(columnas.get("date")), FECHA);
            String texto = datos.get(columnas.get("amount"));
            if (!texto.matches("[0-9]+([.,][0-9]{1,2})?")) {
                throw new IllegalArgumentException(error + "importe incorrecto. Ejemplo: 12.50.");
            }
            var importe = new BigDecimal(texto.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY);
            if (importe.signum() <= 0) {
                throw new IllegalArgumentException(error + "el importe debe ser positivo.");
            }
            String nota = columnas.containsKey("note") ? datos.get(columnas.get("note")) : "";
            String huella = huella(fecha.toString(), CuentaCompartida.claveNombre(cuenta),
                    datos.get(columnas.get("category")), categoria.toUpperCase(Locale.ROOT),
                    pagador, importe.toPlainString(), nota);
            return new Movimiento(fila.numero(), fecha.toLocalDate(), cuenta, categoria, pagador, importe, huella);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(error + "fecha incorrecta. Usa mes/día/año hora:minuto.", e);
        }
    }
}
