package es.um.tds.gastos.vista;

import es.um.tds.gastos.modelo.Gasto;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NavigableMap;
import java.util.TreeMap;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

final class CalendarioGastos extends BorderPane {
    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MMMM uuuu", ES);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d 'de' MMMM", ES);
    private final NumberFormat euros = NumberFormat.getCurrencyInstance(ES);
    private final NavigableMap<LocalDate, List<Gasto>> gastos = new TreeMap<>();
    private final Label titulo = new Label();
    private final Label resumen = new Label();
    private final Label fecha = new Label();
    private final ListView<String> detalle = new ListView<>();
    private final GridPane dias = new GridPane();
    private LocalDate seleccion = LocalDate.now();

    CalendarioGastos() {
        getStyleClass().add("panel");
        Button anterior = new Button("‹ Anterior");
        Button siguiente = new Button("Siguiente ›");
        Button hoy = new Button("Hoy");
        anterior.setOnAction(e -> mostrar(seleccion.minusMonths(1)));
        siguiente.setOnAction(e -> mostrar(seleccion.plusMonths(1)));
        hoy.setOnAction(e -> mostrar(LocalDate.now()));
        titulo.getStyleClass().add("seccion");
        titulo.setMinWidth(165);
        titulo.setAlignment(Pos.CENTER);
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        resumen.getStyleClass().add("total");
        HBox barra = new HBox(8, anterior, titulo, siguiente, hoy, espacio, resumen);
        barra.setAlignment(Pos.CENTER_LEFT);
        setTop(barra);

        dias.setHgap(4);
        dias.setVgap(3);
        for (int i = 0; i < 7; i++) {
            ColumnConstraints columna = new ColumnConstraints();
            columna.setPercentWidth(100.0 / 7);
            dias.getColumnConstraints().add(columna);
        }
        dias.getRowConstraints().add(new RowConstraints(20));
        for (int i = 0; i < 6; i++) {
            dias.getRowConstraints().add(new RowConstraints(0, 30, Double.MAX_VALUE,
                    Priority.ALWAYS, null, true));
        }
        detalle.setPlaceholder(new Label("Sin gastos este día"));
        detalle.setMinHeight(0);
        VBox.setVgrow(detalle, Priority.ALWAYS);
        VBox lateral = new VBox(6, fecha, detalle);
        lateral.setPrefWidth(235);
        BorderPane.setMargin(lateral, new javafx.geometry.Insets(6, 0, 0, 12));
        setCenter(dias);
        setRight(lateral);
    }

    void actualizar(List<Gasto> consulta) {
        gastos.clear();
        for (Gasto gasto : consulta) {
            gastos.computeIfAbsent(gasto.getFecha(), f -> new ArrayList<>()).add(gasto);
        }
        mostrar(gastos.isEmpty() || gastos.containsKey(seleccion) ? seleccion : gastos.lastKey());
    }

    private BigDecimal total(LocalDate dia) {
        return gastos.getOrDefault(dia, List.of()).stream()
                .map(Gasto::getImporte).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void mostrar(LocalDate dia) {
        seleccion = dia;
        YearMonth mes = YearMonth.from(dia);
        titulo.setText(MES.format(mes));
        dias.getChildren().clear();
        for (String nombre : List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")) {
            Label cabecera = new Label(nombre);
            cabecera.setAlignment(Pos.CENTER);
            cabecera.setMaxWidth(Double.MAX_VALUE);
            dias.add(cabecera, dias.getChildren().size(), 0);
        }
        int inicio = mes.atDay(1).getDayOfWeek().getValue() - 1;
        BigDecimal suma = BigDecimal.ZERO;
        for (int i = 1; i <= mes.lengthOfMonth(); i++) {
            LocalDate actual = mes.atDay(i);
            BigDecimal importe = total(actual);
            suma = suma.add(importe);
            Button celda = new Button(String.valueOf(i));
            celda.getStyleClass().add("dia");
            if (gastos.containsKey(actual)) {
                celda.setText(i + " · " + euros.format(importe));
                celda.setTooltip(new Tooltip(DIA.format(actual) + " · " + euros.format(importe)));
                celda.getStyleClass().add("con-gastos");
            }
            if (actual.equals(dia)) celda.getStyleClass().add("elegido");
            celda.setMinSize(0, 0);
            celda.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            celda.setOnAction(e -> mostrar(actual));
            int posicion = inicio + i - 1;
            dias.add(celda, posicion % 7, 1 + posicion / 7);
        }
        resumen.setText("Total del mes · " + euros.format(suma));
        fecha.setText(DIA.format(dia) + " · " + euros.format(total(dia)));
        detalle.getItems().setAll(gastos.getOrDefault(dia, List.of()).stream()
                .map(g -> g.getCategoria().getNombre() + " · " + euros.format(g.getImporte())).toList());
    }
}
