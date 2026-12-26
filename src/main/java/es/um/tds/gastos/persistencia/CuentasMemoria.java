package es.um.tds.gastos.persistencia;

import es.um.tds.gastos.modelo.CuentaCompartida;
import es.um.tds.gastos.modelo.PagoCompartido;
import java.util.*;

public final class CuentasMemoria implements RepositorioCuentas, GestorTransacciones {
    private final Map<UUID, CuentaCompartida> cuentas = new LinkedHashMap<>();
    private final Map<UUID, List<PagoCompartido>> pagos = new HashMap<>();

    @Override
    public synchronized void ejecutar(Runnable operacion) {
        var originales = new LinkedHashMap<>(cuentas);
        Map<UUID, List<PagoCompartido>> copia = new HashMap<>();
        pagos.forEach((id, lista) -> copia.put(id, new ArrayList<>(lista)));
        try {
            operacion.run();
        } catch (RuntimeException | Error e) {
            cuentas.clear();
            cuentas.putAll(originales);
            pagos.clear();
            pagos.putAll(copia);
            throw e;
        }
    }

    public synchronized void agregar(CuentaCompartida cuenta) {
        String clave = cuenta.claveParaAlta();
        if (cuentas.values().stream().anyMatch(c -> CuentaCompartida.claveNombre(c.nombre()).equals(clave))) {
            throw new IllegalArgumentException("Ya existe una cuenta con ese nombre.");
        }
        if (cuentas.putIfAbsent(cuenta.id(), cuenta) != null) {
            throw new IllegalArgumentException("La cuenta ya existe.");
        }
        pagos.put(cuenta.id(), new ArrayList<>());
    }

    public synchronized List<CuentaCompartida> listar() {
        return List.copyOf(cuentas.values());
    }

    public synchronized void guardarPago(UUID id, PagoCompartido pago) {
        var cuenta = cuentas.get(id);
        if (cuenta == null) throw new IllegalArgumentException("La cuenta no existe.");
        cuenta.comprobarPagador(pago.pagador());
        pagos.get(id).add(pago);
    }

    public synchronized List<PagoCompartido> pagos(UUID id) {
        return List.copyOf(pagos.getOrDefault(id, List.of()));
    }
}
