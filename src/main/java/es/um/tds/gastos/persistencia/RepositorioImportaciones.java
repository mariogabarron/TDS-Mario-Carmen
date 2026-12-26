package es.um.tds.gastos.persistencia;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface RepositorioImportaciones {
    Map<String, UUID> registradas(Collection<String> huellas);
    void registrar(Collection<String> huellas, Map<String, UUID> gastos);
}
