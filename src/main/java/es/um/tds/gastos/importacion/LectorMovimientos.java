package es.um.tds.gastos.importacion;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface LectorMovimientos {
    List<Movimiento> leer(Path fichero) throws IOException;
}
