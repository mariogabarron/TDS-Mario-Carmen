package es.um.tds.gastos.vista;

import es.um.tds.gastos.controlador.LoteImportacion;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.text.NumberFormat;
import java.util.Locale;

final class ImportacionView {
    private final Window ventana;
    private final NumberFormat euros = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-ES"));

    ImportacionView(Window ventana) {
        this.ventana = ventana;
    }

    File elegirFichero() {
        var selector = new FileChooser();
        selector.setTitle("Importar gastos");
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "Movimientos bancarios (CSV o TSV)", "*.csv", "*.CSV", "*.tsv", "*.TSV"));
        return selector.showOpenDialog(ventana);
    }

    boolean confirmar(LoteImportacion lote) {
        if (lote.vacio()) {
            var aviso = new Alert(Alert.AlertType.INFORMATION);
            aviso.initOwner(ventana);
            aviso.setTitle("Importar gastos");
            aviso.setHeaderText("No hay movimientos nuevos");
            aviso.setContentText("Todos los movimientos ya se habían importado. Filas omitidas: " + lote.omitidos());
            aviso.showAndWait();
            return false;
        }
        var resumen = new StringBuilder();
        if (lote.omitidos() > 0) {
            resumen.append("Filas repetidas omitidas: ").append(lote.omitidos())
                    .append(". El resumen incluye solo movimientos nuevos.\n\n");
        }
        resumen.append("Personal · ").append(lote.personales().size()).append(" gastos · ")
                .append(euros.format(lote.totalPersonal())).append("\n");
        for (var grupo : lote.grupos()) {
            var cuenta = grupo.cuenta();
            resumen.append("\n").append(cuenta.nombre())
                    .append(grupo.nueva() ? " (nueva)" : " (existente)")
                    .append(" · ").append(grupo.pagos().size()).append(" pagos · ")
                    .append(euros.format(grupo.total())).append("\n")
                    .append(cuenta.reparto()).append(" · ")
                    .append(String.join(", ", cuenta.integrantes().keySet())).append("\n");
        }
        if (lote.grupos().stream().anyMatch(LoteImportacion.Grupo::nueva)) {
            resumen.append("\nLas cuentas nuevas se crean con los pagadores del fichero y reparto ")
                    .append("equitativo. El grupo quedará fijo. Si falta alguien o quieres porcentajes, ")
                    .append("cancela y crea antes la cuenta con el mismo nombre.\n");
        }
        resumen.append("\nSe omiten las filas idénticas. Si ya importaste estos datos con una versión "
                + "sin control de duplicados, cancela para evitar repetirlos.");
        var detalle = new TextArea(resumen.toString());
        detalle.setEditable(false);
        detalle.setWrapText(true);
        detalle.setPrefRowCount(13);
        detalle.setPrefColumnCount(48);

        var dialogo = new Alert(Alert.AlertType.CONFIRMATION);
        dialogo.initOwner(ventana);
        dialogo.setTitle("Importar gastos");
        dialogo.setHeaderText("¿Importar " + (lote.personales().size() + lote.numeroPagos())
                + " movimientos por " + euros.format(lote.total()) + "?");
        dialogo.getDialogPane().setContent(detalle);
        return dialogo.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    void mostrarResultado(LoteImportacion lote) {
        var aviso = new Alert(Alert.AlertType.INFORMATION);
        aviso.initOwner(ventana);
        aviso.setTitle("Importación completada");
        aviso.setHeaderText("Se han guardado los movimientos");
        aviso.setContentText("Gastos personales: " + lote.personales().size()
                + "\nPagos en cuentas compartidas: " + lote.numeroPagos()
                + "\nFilas repetidas omitidas: " + lote.omitidos()
                + "\nTotal importado: " + euros.format(lote.total()));
        aviso.showAndWait();
    }
}
