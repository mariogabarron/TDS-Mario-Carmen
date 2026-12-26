package es.um.tds.gastos.vista;

import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.Gasto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

final class FormularioGastoView {

    record Datos(Gasto original, BigDecimal importe, LocalDate fecha, Categoria categoria) {}

    private final TextField campoImporte;
    private final DatePicker campoFecha;
    private final ComboBox<Categoria> campoCategoria;
    private final Label modoFormulario;
    private final Button botonGuardar;
    private Gasto gastoEnEdicion;

    FormularioGastoView(TextField campoImporte, DatePicker campoFecha,
                        ComboBox<Categoria> campoCategoria, Label modoFormulario,
                        Button botonGuardar) {
        this.campoImporte = campoImporte;
        this.campoFecha = campoFecha;
        this.campoCategoria = campoCategoria;
        this.modoFormulario = modoFormulario;
        this.botonGuardar = botonGuardar;
    }

    void nuevo() {
        gastoEnEdicion = null;
        campoImporte.clear();
        campoFecha.setValue(LocalDate.now());
        campoCategoria.getSelectionModel().selectFirst();
        modoFormulario.setText("Nuevo gasto");
        botonGuardar.setText("Añadir gasto");
    }

    void editar(Gasto gasto) {
        gastoEnEdicion = gasto;
        campoImporte.setText(gasto.getImporte().toPlainString());
        campoFecha.setValue(gasto.getFecha());
        campoCategoria.setValue(gasto.getCategoria());
        modoFormulario.setText("Editando gasto seleccionado");
        botonGuardar.setText("Guardar cambios");
    }

    Datos leer() {
        String texto = campoImporte.getText().strip().replace(',', '.');
        try {
            return new Datos(gastoEnEdicion, new BigDecimal(texto),
                    campoFecha.getValue(), campoCategoria.getValue());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Introduce un importe válido, por ejemplo 23,50.", e);
        }
    }

    boolean actualizarCategorias(List<Categoria> categorias) {
        return SelectorCategorias.actualizar(campoCategoria, categorias);
    }

    void seleccionarCategoria(Categoria categoria) {
        campoCategoria.setValue(categoria);
    }
}
