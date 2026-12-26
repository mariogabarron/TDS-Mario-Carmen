package es.um.tds.gastos.importacion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Lector de texto delimitado. Desconoce las cuentas y las columnas del banco.
public final class LectorCSV {
    public record Fila(int numero, List<String> campos) {}

    private final char separador;

    public LectorCSV(char separador) {
        this.separador = separador;
    }

    public List<Fila> leerFilas(Path fichero) throws IOException {
        var filas = new ArrayList<Fila>();
        try (var entrada = Files.newBufferedReader(fichero)) {
            String linea;
            int numero = 0;
            while ((linea = entrada.readLine()) != null) {
                numero++;
                if (numero == 1 && linea.startsWith("\uFEFF")) {
                    linea = linea.substring(1);
                }
                if (linea.isBlank()) continue;

                int inicio = numero;
                var campos = new ArrayList<String>();
                var campo = new StringBuilder();
                boolean entreComillas = false;
                boolean cerrado = false;
                do {
                    for (int i = 0; i < linea.length(); i++) {
                        char c = linea.charAt(i);
                        if (entreComillas) {
                            if (c != '"') {
                                campo.append(c);
                            } else if (i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                                campo.append('"');
                                i++;
                            } else {
                                entreComillas = false;
                                cerrado = true;
                            }
                        } else if (c == separador) {
                            campos.add(campo.toString().strip());
                            campo.setLength(0);
                            cerrado = false;
                        } else if (cerrado && Character.isWhitespace(c)) {
                            continue;
                        } else if (c == '"' && campo.isEmpty() && !cerrado) {
                            entreComillas = true;
                        } else if (cerrado || c == '"') {
                            throw new IllegalArgumentException("Fila " + inicio + ": comillas incorrectas.");
                        } else {
                            campo.append(c);
                        }
                    }
                    if (entreComillas) {
                        linea = entrada.readLine();
                        if (linea == null) {
                            throw new IllegalArgumentException("Fila " + inicio + ": faltan comillas de cierre.");
                        }
                        numero++;
                        campo.append('\n');
                    }
                } while (entreComillas);
                campos.add(campo.toString().strip());
                filas.add(new Fila(inicio, List.copyOf(campos)));
            }
        }
        return filas;
    }
}
