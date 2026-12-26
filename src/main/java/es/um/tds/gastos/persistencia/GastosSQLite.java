package es.um.tds.gastos.persistencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.Gasto;

// JDBC, diap. 18 y 21. El controlador conoce RepositorioGastos.
public final class GastosSQLite implements RepositorioGastos {

    private static final String CONSULTA = """
        SELECT g.id, g.importe, g.fecha, c.id AS categoria_id, c.nombre
        FROM gastos g JOIN categorias c ON g.categoria_id = c.id
        """;

    private final BaseDatos baseDatos;

    public GastosSQLite(BaseDatos baseDatos) {
        this.baseDatos = baseDatos;
    }

    // JDBC, diap. 10 y 23. Como getLibros() de la biblioteca de clase,
    // con un JOIN reconstruimos dos objetos a partir de cada fila.
    @Override
    public List<Gasto> listar() {
        // Al evaluar una alerta tenemos que ver el gasto recién insertado,
        // aunque GestionGastos aún no haya terminado la transacción.
        String consulta = CONSULTA + "ORDER BY g.rowid";

        List<Gasto> gastos = new ArrayList<>();
        Connection conexion = baseDatos.abrirConexion();
        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery(consulta)) {
            while (filas.next()) {
                gastos.add(leerGasto(filas));
            }
            return List.copyOf(gastos);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar los gastos.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 24. Aplicamos filter y findFirst a la lista recién cargada.
    // La interfaz ya pide un Optional, que queda vacío si no hay coincidencia.
    @Override
    public Optional<Gasto> buscarPorId(UUID id) {
        if (id == null) return Optional.empty();
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(CONSULTA + "WHERE g.id = ?")) {
            sentencia.setString(1, id.toString());
            try (ResultSet filas = sentencia.executeQuery()) {
                return filas.next() ? Optional.of(leerGasto(filas)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar el gasto.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    private static Gasto leerGasto(ResultSet fila) throws SQLException {
        Categoria categoria = new Categoria(
            UUID.fromString(fila.getString("categoria_id")),
            fila.getString("nombre")
        );
        return new Gasto(
            UUID.fromString(fila.getString("id")),
            new BigDecimal(fila.getString("importe")),
            LocalDate.parse(fila.getString("fecha")),
            categoria
        );
    }

    // JDBC, diap. 8. El primer ? es el importe y el último es el id.
    @Override
    public void agregar(Gasto gasto) {
        String sql = """
            INSERT INTO gastos (importe, fecha, categoria_id, id)
            VALUES (?, ?, ?, ?)
            """;
        escribir(sql, gasto);
    }

    // Como updateProducto() del TPV. El id del WHERE identifica la fila.
    @Override
    public void modificar(Gasto gasto) {
        String sql = """
            UPDATE gastos SET importe = ?, fecha = ?, categoria_id = ?
            WHERE id = ?
            """;
        escribir(sql, gasto);
    }

    // JDBC, diap. 8. INSERT y UPDATE tienen los mismos cuatro parámetros.
    // El modelo ya crea el UUID al construir el gasto.
    private void escribir(String sql, Gasto gasto) {
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, gasto.getImporte().toPlainString());
            sentencia.setString(2, gasto.getFecha().toString());
            sentencia.setString(3, gasto.getCategoria().getId().toString());
            sentencia.setString(4, gasto.getId().toString());
            if (sentencia.executeUpdate() == 0) {
                throw new IllegalArgumentException("El gasto no está registrado.");
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar el gasto.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // TPV de clase, removeProducto(). Solo borramos el gasto del id indicado.
    @Override
    public void eliminar(Gasto gasto) {
        String sql = "DELETE FROM gastos WHERE id = ?";
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, gasto.getId().toString());
            if (sentencia.executeUpdate() == 0) {
                throw new IllegalArgumentException("El gasto no está registrado.");
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al eliminar el gasto.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }
}
