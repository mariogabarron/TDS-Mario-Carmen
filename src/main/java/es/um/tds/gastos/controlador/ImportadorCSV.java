package es.um.tds.gastos.controlador;

import es.um.tds.gastos.importacion.AdaptadorCSV;
import es.um.tds.gastos.importacion.LectorCSV;
import es.um.tds.gastos.importacion.LectorMovimientos;

public final class ImportadorCSV extends Importador {
    public ImportadorCSV(GestionGastos gastos, GestionCuentas cuentas) {
        super(gastos, cuentas);
    }

    @Override
    protected LectorMovimientos crearLector() {
        return new AdaptadorCSV(new LectorCSV(','));
    }
}
