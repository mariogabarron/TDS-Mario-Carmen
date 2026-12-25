package es.um.tds.gastos.controlador;

import java.util.List;
import es.um.tds.gastos.modelo.Notificacion;

// PATRÓN OBSERVERRRRR. 

public interface ObservadorAlertas {

    // Método que recibe las nuevas notificaciones.
    void avisar(List<Notificacion> nuevas);
}