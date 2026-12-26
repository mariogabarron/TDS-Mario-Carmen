package es.um.tds.gastos;

import java.util.Objects;
import java.util.Locale;
import java.nio.file.Path;
import es.um.tds.gastos.controlador.Importador;
import es.um.tds.gastos.persistencia.RepositorioImportaciones;
import es.um.tds.gastos.controlador.ImportadorCSV;
import es.um.tds.gastos.controlador.ImportadorTSV;

import es.um.tds.gastos.controlador.GestionGastos;
import es.um.tds.gastos.controlador.GestionCuentas;
import es.um.tds.gastos.vista.SceneManager;

public abstract class Configuracion {

    private static Configuracion instancia;

    static void setInstancia(Configuracion impl) {
        if (instancia != null) {
            throw new IllegalStateException(
                "La configuración ya está inicializada."
            );
        }
        instancia = Objects.requireNonNull(impl);
    }

    public static Configuracion getInstancia() {
        if (instancia == null) {
            throw new IllegalStateException(
                "La configuración no está inicializada."
            );
        }
        return instancia;
    }

    public abstract GestionCuentas getGestionCuentas();

    public abstract GestionGastos getGestionGastos();

    protected abstract RepositorioImportaciones getRepositorioImportaciones();

    public Importador getImportador(Path fichero) {
        String nombre = fichero.getFileName().toString().toLowerCase(Locale.ROOT);
        if (nombre.endsWith(".csv")) {
            return new ImportadorCSV(getGestionGastos(), getGestionCuentas(), getRepositorioImportaciones());
        }
        if (nombre.endsWith(".tsv")) {
            return new ImportadorTSV(getGestionGastos(), getGestionCuentas(), getRepositorioImportaciones());
        }
        throw new IllegalArgumentException("Selecciona un fichero CSV o TSV.");
    }

    public SceneManager getViewController() {
        return SceneManager.getInstancia();
    }
}