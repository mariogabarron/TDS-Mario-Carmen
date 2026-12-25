
package es.um.tds.gastos.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import es.um.tds.gastos.modelo.Categoria;

public final class CategoriasSQLite implements RepositorioCategorias {

    // JDBC, diap. 21. JavaFX y la consola utilizan el mismo fichero.
    // Al listar volvemos a leerlo para recoger también cambios hechos desde la otra interfaz.
    private final BaseDatos baseDatos;

    public CategoriasSQLite(BaseDatos baseDatos) {
        this.baseDatos = baseDatos;
    }

    @Override
    public List<Categoria> listar() {
        Connection conexion = baseDatos.abrirConexion();
        try {
            return cargarCategorias(conexion);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar las categorías.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 10 y 23. Cada fila de la consulta da lugar a una categoría.
    private List<Categoria> cargarCategorias(Connection conexion) throws SQLException {
        String consulta = "SELECT id, nombre FROM categorias ORDER BY rowid";
        List<Categoria> categorias = new ArrayList<>();

        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery(consulta)) {
            while (filas.next()) {
                UUID id = UUID.fromString(filas.getString("id"));
                String nombre = filas.getString("nombre");
                categorias.add(new Categoria(id, nombre));
            }
        }
        return List.copyOf(categorias);
    }

    // JDBC, diap. 24 y 25. Buscamos antes de escribir.
    // Al editar, la propia categoría puede conservar su nombre.
    private void comprobarNombre(Connection conexion, Categoria categoria) throws SQLException {
        String clave = categoria.getNombre().toUpperCase(Locale.ROOT);
        boolean existe = cargarCategorias(conexion).stream()
            .anyMatch(c -> !c.getId().equals(categoria.getId())
                && c.getNombre().toUpperCase(Locale.ROOT).equals(clave));

        if (existe) {
            throw new IllegalArgumentException("Ya existe una categoría con ese nombre.");
        }
    }

    @Override
    public void agregar(Categoria categoria) {
        Connection conexion = baseDatos.abrirConexion();
        try {
            comprobarNombre(conexion, categoria);
            insertar(conexion, categoria);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al crear la categoría.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 8. BaseDatos también usa este INSERT para las tres iniciales.
    static void insertar(Connection conexion, Categoria categoria) throws SQLException {
        String sql = "INSERT INTO categorias (id, nombre, clave) VALUES (?, ?, ?)";
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, categoria.getId().toString());
            sentencia.setString(2, categoria.getNombre());
            sentencia.setString(3, categoria.getNombre().toUpperCase(Locale.ROOT));
            sentencia.executeUpdate();
        }
    }

    // TPV de clase, updateProducto(). El identificador se conserva.
    @Override
    public void modificar(Categoria categoria) {
        String sql = "UPDATE categorias SET nombre = ?, clave = ? WHERE id = ?";
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            comprobarNombre(conexion, categoria);
            sentencia.setString(1, categoria.getNombre());
            sentencia.setString(2, categoria.getNombre().toUpperCase(Locale.ROOT));
            sentencia.setString(3, categoria.getId().toString());
            if (sentencia.executeUpdate() == 0) {
                throw new IllegalArgumentException("La categoría no está registrada.");
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al modificar la categoría.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // TPV de clase, removeProducto(). Las claves ajenas protegen los datos asociados.
    @Override
    public void eliminar(Categoria categoria) {
        String sql = "DELETE FROM categorias WHERE id = ?";
        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            String id = categoria.getId().toString();
            if (tieneDatos(conexion, "SELECT id FROM gastos WHERE categoria_id = ?", id)
                    || tieneDatos(conexion, "SELECT id FROM alertas WHERE categoria_id = ?", id)) {
                throw new IllegalArgumentException("La categoría tiene gastos o alertas asociados.");
            }
            sentencia.setString(1, id);
            if (sentencia.executeUpdate() == 0) {
                throw new IllegalArgumentException("La categoría no está registrada.");
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al eliminar la categoría.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 8 y 10. Basta con saber si existe al menos una fila.
    private boolean tieneDatos(Connection conexion, String consulta, String id)
            throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setString(1, id);
            try (ResultSet filas = sentencia.executeQuery()) {
                return filas.next();
            }
        }
    }
}
