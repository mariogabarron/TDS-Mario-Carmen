
package es.um.tds.gastos.vista;

import java.math.BigDecimal;

import javafx.fxml.FXML;
import javafx.scene.control.*;

import es.um.tds.gastos.Configuracion;
import es.um.tds.gastos.controlador.GestionGastos;
import es.um.tds.gastos.modelo.Alerta;
import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.PeriodoAlerta;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import es.um.tds.gastos.persistencia.ErrorPersistenciaException;

public class ConfigurarAlertasController {

    private GestionGastos gestion;
    private static final Logger logger = LogManager.getLogger(ConfigurarAlertasController.class);

    @FXML private TextField limite;
    @FXML private ComboBox<PeriodoAlerta> periodo;
    @FXML private CheckBox todas;
    @FXML private ComboBox<Categoria> categoria;
    @FXML private ListView<Alerta> lista;
    @FXML private Label mensaje;

    @FXML
    private void initialize() {

        gestion = Configuracion.getInstancia()
            .getGestionGastos();

        periodo.getItems().setAll(PeriodoAlerta.values());
        periodo.setValue(PeriodoAlerta.MENSUAL);

        SelectorCategorias.actualizar(categoria, gestion.getCategorias());
        SelectorCategorias.configurar(categoria, () -> {
            try {
                SelectorCategorias.actualizar(categoria, gestion.getCategorias());
            } catch (ErrorPersistenciaException e) {
                logger.error("Error al actualizar las categorías de alerta", e);
                mensaje.setText(e.getMessage());
            }
        });

        categoria.disableProperty().bind(
            todas.selectedProperty()
        );

        actualizarAlertas();
    }

    @FXML
    private void crearAlerta() {

        try {

            if (!todas.isSelected()
                    && categoria.getValue() == null) {

                throw new IllegalArgumentException(
                    "Selecciona una categoría."
                );
            }

            BigDecimal cantidad = new BigDecimal(
                limite.getText().strip().replace(',', '.')
            );

            gestion.crearAlerta(
                cantidad,
                periodo.getValue(),
                todas.isSelected() ? null : categoria.getValue()
            );

            actualizarAlertas();

            limite.clear();
            mensaje.setText("Alerta guardada.");

        } catch (NumberFormatException e) {
            mensaje.setText(
                "Introduce un límite numérico en euros."
            );

        } catch (IllegalArgumentException e) {
            mensaje.setText(e.getMessage());

        } catch (ErrorPersistenciaException e) {
            logger.error("Error al guardar una alerta", e);
            mensaje.setText(e.getMessage());
        }
    }

    private void actualizarAlertas() {
        lista.getItems().setAll(gestion.getAlertas());
    }
}
