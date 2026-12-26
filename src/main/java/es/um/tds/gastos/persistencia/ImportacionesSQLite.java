package es.um.tds.gastos.persistencia;

import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ImportacionesSQLite implements RepositorioImportaciones {
    private final BaseDatos base;

    public ImportacionesSQLite(BaseDatos base) {
        this.base = base;
    }

    @Override
    public Map<String, UUID> registradas(Collection<String> huellas) {
        var conocidas = new HashMap<String, UUID>();
        var conexion = base.abrirConexion();
        String sql = "SELECT gasto_id FROM movimientos_importados WHERE huella = ?";
        try (var consulta = conexion.prepareStatement(sql)) {
            for (String huella : huellas) {
                consulta.setString(1, huella);
                try (var filas = consulta.executeQuery()) {
                    if (filas.next()) {
                        String id = filas.getString("gasto_id");
                        conocidas.put(huella, id == null ? null : UUID.fromString(id));
                    }
                }
            }
            return conocidas;
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar las importaciones.", e);
        } finally {
            base.cerrarConexion(conexion);
        }
    }

    @Override
    public void registrar(Collection<String> huellas, Map<String, UUID> gastos) {
        String sql = """
            INSERT INTO movimientos_importados (huella, gasto_id) VALUES (?, ?)
            ON CONFLICT(huella) DO UPDATE SET gasto_id = excluded.gasto_id
            WHERE movimientos_importados.gasto_id IS NULL AND excluded.gasto_id IS NOT NULL
            """;
        var conexion = base.abrirConexion();
        try (var alta = conexion.prepareStatement(sql)) {
            for (String huella : huellas) {
                alta.setString(1, huella);
                UUID id = gastos.get(huella);
                alta.setString(2, id == null ? null : id.toString());
                if (alta.executeUpdate() == 0) {
                    throw new IllegalArgumentException(
                            "Se han importado movimientos desde la vista previa. Vuelve a abrir el fichero.");
                }
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al registrar la importación.", e);
        } finally {
            base.cerrarConexion(conexion);
        }
    }
}
