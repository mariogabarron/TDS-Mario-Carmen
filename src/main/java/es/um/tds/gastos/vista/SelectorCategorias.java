package es.um.tds.gastos.vista;

import es.um.tds.gastos.modelo.Categoria;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.stage.Window;

final class SelectorCategorias {
    private SelectorCategorias() {}

    static void configurar(ComboBox<Categoria> selector, Runnable recargar) {
        selector.setOnShowing(evento -> recargar.run());
        selector.sceneProperty()
            .flatMap(Scene::windowProperty)
            .flatMap(Window::focusedProperty)
            .addListener((observable, antes, ahora) -> {
                if (Boolean.TRUE.equals(ahora)) recargar.run();
            });
    }

    static boolean actualizar(ComboBox<Categoria> selector, List<Categoria> categorias) {
        if (mismasCategorias(selector.getItems(), categorias)) return false;

        Categoria actual = selector.getValue();
        int indice = actual == null ? -1 : categorias.indexOf(actual);
        selector.getItems().setAll(categorias);
        if (categorias.isEmpty()) {
            selector.setValue(null);
        } else {
            selector.getSelectionModel().select(Math.max(0, indice));
        }
        return true;
    }

    private static boolean mismasCategorias(List<Categoria> actuales, List<Categoria> nuevas) {
        if (actuales.size() != nuevas.size()) return false;
        for (int i = 0; i < nuevas.size(); i++) {
            var actual = actuales.get(i);
            var nueva = nuevas.get(i);
            if (!actual.equals(nueva) || !actual.getNombre().equals(nueva.getNombre())) return false;
        }
        return true;
    }
}
