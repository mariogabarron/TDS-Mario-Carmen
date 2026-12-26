package es.um.tds.gastos.controlador;

import es.um.tds.gastos.importacion.AdaptadorCSV;
import es.um.tds.gastos.importacion.LectorCSV;
import es.um.tds.gastos.importacion.LectorMovimientos;
import es.um.tds.gastos.persistencia.RepositorioImportaciones;

public final class ImportadorTSV extends Importador {
    public ImportadorTSV(GestionGastos gastos, GestionCuentas cuentas,
                         RepositorioImportaciones importaciones) {
        super(gastos, cuentas, importaciones);
    }

    @Override
    protected LectorMovimientos crearLector() {
        return new AdaptadorCSV(new LectorCSV('\t'));
    }
}
