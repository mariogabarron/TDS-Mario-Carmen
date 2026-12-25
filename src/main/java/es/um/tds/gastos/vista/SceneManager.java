package es.um.tds.gastos.vista;

import java.io.IOException;
import java.net.URL;
import java.util.List;

import es.um.tds.gastos.Configuracion;
import es.um.tds.gastos.controlador.GestionGastos;
import es.um.tds.gastos.controlador.ObservadorAlertas;
import es.um.tds.gastos.modelo.Notificacion;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Alert;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

// BLOQUE 2. Arquitectura MVC, diap. 15-17.
// SceneManager ya gestiona las ventanas. Ahora también recibe los avisos.
public class SceneManager implements ObservadorAlertas {

    private Stage stage;
    private static final SceneManager instancia = new SceneManager();
    private static final Logger logger = LogManager.getLogger(SceneManager.class);

    private SceneManager() {
    }

    public static SceneManager getInstancia() {
        return instancia;
    }

    public void inicializar(Stage stage) {
        this.stage = stage;

        // BLOQUE 2. Observer, tema 08, diap. 53-54.
        // App llama a inicializar al arrancar JavaFX. Registramos este
        // SceneManager para que GestionGastos le avise al superar un límite.
        GestionGastos gestion = Configuracion.getInstancia().getGestionGastos();
        gestion.addObservadorAlertas(this);
    }

    // BLOQUE 2. En la diap. 54 se registra una lambda. Aquí el propio
    // SceneManager implementa la interfaz y se registra con this.
    // Implementamos el método de ObservadorAlertas.
    @Override
    public void avisar(List<Notificacion> nuevas) {

        // Boletín 02 de JavaFX, ejemplo de selección con StringBuilder.
        // Reunimos los avisos en una ventana. Cada Notificacion ya tiene
        // un toString() con las fechas, la categoría, el total y el límite.
        StringBuilder mensaje = new StringBuilder();
        for (Notificacion aviso : nuevas) {
            mensaje.append(aviso).append("\n");
        }

        // Boletín 02 de JavaFX con Scene Builder, paso 5 (lotería).
        // Usamos el mismo Alert de información y el mismo showAndWait().
        Alert ventana = new Alert(Alert.AlertType.INFORMATION);
        ventana.initOwner(stage);
        ventana.setTitle("Alertas de gasto");
        if (nuevas.size() == 1) {
            ventana.setHeaderText("Has superado un límite de gasto");
        } else {
            ventana.setHeaderText("Has superado varios límites de gasto");
        }
        ventana.setContentText(mensaje.toString());
        ventana.showAndWait();
    }

    public void mostrarGastos() throws IOException {

        String ruta = "/es/um/tds/gastos/vista/vista-gastos.fxml";
        URL recurso = SceneManager.class.getResource(ruta);

        if (recurso == null) {
            throw new IOException(
                "No se ha encontrado el recurso FXML: " + ruta
            );
        }

        FXMLLoader loader = new FXMLLoader(recurso);
        Parent raiz = loader.load();

        if (stage.getScene() == null) {
            stage.setScene(new Scene(raiz, 1000, 800));
        } else {
            stage.getScene().setRoot(raiz);
        }

        stage.setTitle("Gestión de Gastos - TDS");
        stage.setMinWidth(900);
        stage.setMinHeight(700);
        stage.show();
    }
    

	public void mostrarCuentas() {
        mostrarDialogo("cuentas-compartidas.fxml", "Cuentas compartidas");
    }

    public void mostrarConfiguracionAlertas() {
	    mostrarDialogo(
	        "configurar-alertas.fxml",
	        "Alertas de gasto"
	    );
	}
	
	public void mostrarHistorialAlertas() {
	    mostrarDialogo(
	        "historial-alertas.fxml",
	        "Historial de notificaciones"
	    );
	}
	
	private void mostrarDialogo(String fichero, String titulo) {
	
	    String ruta = "/es/um/tds/gastos/vista/" + fichero;
	
	    try {
	
	        URL recurso = SceneManager.class.getResource(ruta);
	
	        if (recurso == null) {
	            throw new IOException(
	                "No se ha encontrado el recurso FXML: " + ruta
	            );
	        }
	
	        FXMLLoader loader = new FXMLLoader(recurso);
	        DialogPane contenido = loader.load();
	
	        Dialog<Void> dialogo = new Dialog<>();
	
	        dialogo.initOwner(stage);
	        dialogo.setTitle(titulo);
	        dialogo.setDialogPane(contenido);
	
	        dialogo.showAndWait();
	
	    } catch (IOException e) {

	        logger.error("No se pudo cargar el FXML: {}", fichero, e);

	        Alert aviso = new Alert(Alert.AlertType.ERROR);

	        aviso.setTitle("Error");
	        aviso.setHeaderText("No se pudo abrir la ventana");
	        aviso.setContentText(
	            "Consulta el fichero de registro para más información."
	        );

	        aviso.showAndWait();
	    }
	}

}
