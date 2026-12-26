package es.um.tds.gastos.persistencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import es.um.tds.gastos.modelo.CuentaCompartida;
import es.um.tds.gastos.modelo.PagoCompartido;
import es.um.tds.gastos.modelo.Reparto;

public final class CuentasSQLite implements RepositorioCuentas {

    private final BaseDatos baseDatos;
    private List<CuentaCompartida> cuentas;

    // JDBC, diap. 22. Cargamos el catálogo al construir el repositorio.
    public CuentasSQLite(BaseDatos baseDatos) {
        this.baseDatos = baseDatos;
        cuentas = cargarCuentas();
    }

    @Override
    public List<CuentaCompartida> listar() {
        // Si hay una transacción en curso, sus cuentas aún son provisionales.
        if (baseDatos.hayTransaccion()) {
            return cargarCuentas();
        }
        if (cuentas == null) {
            cuentas = cargarCuentas();
        }
        return List.copyOf(cuentas);
    }

    // JDBC, diap. 23. Reconstruimos cada cuenta con sus integrantes.
    private List<CuentaCompartida> cargarCuentas() {
        List<CuentaCompartida> resultado = new ArrayList<>();
        String consulta = "SELECT id, nombre, reparto FROM cuentas ORDER BY rowid";
        Connection conexion = baseDatos.abrirConexion();
        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery(consulta)) {
            while (filas.next()) {
                String id = filas.getString("id");
                String nombre = filas.getString("nombre");
                Reparto reparto = Reparto.valueOf(filas.getString("reparto"));
                resultado.add(new CuentaCompartida(UUID.fromString(id), nombre,
                    reparto, cargarIntegrantes(conexion, id)));
            }
            return resultado;
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al cargar las cuentas.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // Del proyecto. El orden de alta determina el reparto de céntimos sobrantes.
    private Map<String, BigDecimal> cargarIntegrantes(Connection conexion, String id)
            throws SQLException {
        String sql = "SELECT nombre, peso FROM integrantes WHERE cuenta_id = ? ORDER BY posicion";
        Map<String, BigDecimal> integrantes = new LinkedHashMap<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, id);
            try (ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    String nombre = filas.getString("nombre");
                    BigDecimal peso = new BigDecimal(filas.getString("peso"));
                    integrantes.put(nombre, peso);
                }
            }
        }
        return integrantes;
    }

    // JDBC, diap. 25. La cuenta equivale a la compra y sus integrantes a los ítems.
    @Override
    public void agregar(CuentaCompartida cuenta) {
        String clave = cuenta.claveParaAlta();
        if (listar().stream().anyMatch(c -> c.id().equals(cuenta.id()))) {
            throw new IllegalArgumentException("La cuenta ya existe.");
        }

        String sql = """
            INSERT INTO cuentas (id, nombre, reparto, clave) VALUES (?, ?, ?, ?)
            ON CONFLICT(clave) DO NOTHING
            """;
        // Si el controlador ha iniciado una transacción, él decide cuándo confirmar.
        boolean transaccionPropia = !baseDatos.hayTransaccion();
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement insercion = conexion.prepareStatement(sql)) {
            if (transaccionPropia) {
                conexion.setAutoCommit(false);
            }
            insercion.setString(1, cuenta.id().toString());
            insercion.setString(2, cuenta.nombre());
            insercion.setString(3, cuenta.reparto().name());
            insercion.setString(4, clave);
            if (insercion.executeUpdate() == 0) {
                cuentas = null;
                throw new IllegalArgumentException("Ya existe una cuenta con ese nombre.");
            }
            insertarIntegrantes(conexion, cuenta);
            if (transaccionPropia) {
                conexion.commit();
                // JDBC, diap. 25. Actualizamos la lista después de confirmar.
                cuentas.add(cuenta);
            } else {
                // Si la transacción es compartida, aún podría deshacerse.
                // La siguiente consulta cargará el resultado definitivo.
                cuentas = null;
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar la cuenta.", e);
        } finally {
            // Como en el TPV de clase, al cerrar una conexión SQLite sin
            // confirmar se descartan sus escrituras pendientes.
            baseDatos.cerrarConexion(conexion);
        }
    }

    // TPV de clase, insertarItems(). Reutilizamos la sentencia dentro del for.
    private void insertarIntegrantes(Connection conexion, CuentaCompartida cuenta)
            throws SQLException {
        String sql = """
            INSERT INTO integrantes (cuenta_id, nombre, peso, posicion)
            VALUES (?, ?, ?, ?)
            """;
        try (PreparedStatement insercion = conexion.prepareStatement(sql)) {
            int posicion = 0;
            for (Map.Entry<String, BigDecimal> persona : cuenta.integrantes().entrySet()) {
                insercion.setString(1, cuenta.id().toString());
                insercion.setString(2, persona.getKey());
                insercion.setString(3, persona.getValue().toPlainString());
                insercion.setInt(4, posicion);
                insercion.executeUpdate();
                posicion++;
            }
        }
    }

    // JDBC, diap. 8. Guardamos el pago de una persona de la cuenta.
    @Override
    public void guardarPago(UUID cuenta, PagoCompartido pago) {
        String sql = "INSERT INTO pagos (cuenta_id, pagador, importe, fecha, categoria) VALUES (?, ?, ?, ?, ?)";
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement insercion = conexion.prepareStatement(sql)) {
            insercion.setString(1, cuenta.toString());
            insercion.setString(2, pago.pagador());
            insercion.setString(3, pago.importe().toPlainString());
            insercion.setString(4, pago.fecha() == null ? null : pago.fecha().toString());
            insercion.setString(5, pago.categoria());
            insercion.executeUpdate();
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar el pago.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 8 y 10. Filtramos por cuenta y leemos las filas con next().
    @Override
    public List<PagoCompartido> pagos(UUID cuenta) {
        String sql = "SELECT pagador, importe, fecha, categoria FROM pagos WHERE cuenta_id = ? ORDER BY id";
        List<PagoCompartido> pagos = new ArrayList<>();
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, cuenta.toString());
            try (ResultSet filas = sentencia.executeQuery()) {
                while (filas.next()) {
                    String pagador = filas.getString("pagador");
                    BigDecimal importe = new BigDecimal(filas.getString("importe"));
                    String fecha = filas.getString("fecha");
                    pagos.add(new PagoCompartido(pagador, importe,
                            fecha == null ? null : LocalDate.parse(fecha), filas.getString("categoria")));
                }
            }
            return pagos;
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar los pagos.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }
}
