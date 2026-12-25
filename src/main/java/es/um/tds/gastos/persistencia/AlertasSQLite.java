package es.um.tds.gastos.persistencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import es.um.tds.gastos.modelo.Alerta;
import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.Notificacion;
import es.um.tds.gastos.modelo.PeriodoAlerta;

public final class AlertasSQLite implements RepositorioAlertas {

    // JDBC, diap. 21. Una misma base permite guardar gastos y avisos juntos.
    private final BaseDatos baseDatos;

    public AlertasSQLite(BaseDatos baseDatos) {
        this.baseDatos = baseDatos;
    }

    // JDBC, diap. 8. La categoría puede ser nula si la alerta es general.
    @Override
    public void agregar(Alerta alerta) {
        String sql = """
            INSERT INTO alertas (id, limite, periodo, categoria_id)
            VALUES (?, ?, ?, ?)
            """;

        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, alerta.id().toString());
            sentencia.setString(2, alerta.limite().toPlainString());
            sentencia.setString(3, alerta.periodo().codigo());
            String categoria = null;
            if (alerta.categoria() != null) {
                categoria = alerta.categoria().getId().toString();
            }
            sentencia.setString(4, categoria);
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar la alerta.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 10 y 23. El LEFT JOIN del proyecto incluye las alertas
    // generales, que no tienen una fila asociada en la tabla de categorías.
    @Override
    public List<Alerta> listar() {
        String consulta = """
            SELECT a.id, a.limite, a.periodo, a.categoria_id, c.nombre
            FROM alertas a LEFT JOIN categorias c ON a.categoria_id = c.id
            ORDER BY a.rowid
            """;

        List<Alerta> alertas = new ArrayList<>();
        Connection conexion = baseDatos.abrirConexion();
        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery(consulta)) {
            while (filas.next()) {
                String idCategoria = filas.getString("categoria_id");
                Categoria categoria = null;
                if (idCategoria != null) {
                    categoria = new Categoria(
                        UUID.fromString(idCategoria), filas.getString("nombre"));
                }

                UUID id = UUID.fromString(filas.getString("id"));
                BigDecimal limite = new BigDecimal(filas.getString("limite"));
                PeriodoAlerta periodo = PeriodoAlerta.valueOf(filas.getString("periodo"));
                alertas.add(new Alerta(id, limite, periodo.estrategia(), categoria));
            }
            return List.copyOf(alertas);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar las alertas.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 8 y 25. El gasto y las notificaciones se guardan juntos.
    @Override
    public void guardarNotificacion(Alerta alerta, Notificacion aviso) {
        String sql = """
            INSERT INTO notificaciones
                (alerta_id, creada, inicio, fin, ambito, limite, total)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        Connection conexion = baseDatos.abrirConexion();
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, alerta.id().toString());
            sentencia.setString(2, aviso.creada().toString());
            sentencia.setString(3, aviso.inicio().toString());
            sentencia.setString(4, aviso.fin().toString());
            sentencia.setString(5, aviso.ambito());
            sentencia.setString(6, aviso.limite().toPlainString());
            sentencia.setString(7, aviso.total().toPlainString());
            sentencia.executeUpdate();
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar la notificación.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }

    // JDBC, diap. 10 y 23. Primero se muestran los avisos más recientes.
    @Override
    public List<Notificacion> historial() {
        String consulta = """
            SELECT creada, inicio, fin, ambito, limite, total
            FROM notificaciones ORDER BY id DESC
            """;
        List<Notificacion> avisos = new ArrayList<>();
        Connection conexion = baseDatos.abrirConexion();
        try (Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery(consulta)) {
            while (filas.next()) {
                avisos.add(new Notificacion(
                    LocalDateTime.parse(filas.getString("creada")),
                    LocalDate.parse(filas.getString("inicio")),
                    LocalDate.parse(filas.getString("fin")),
                    filas.getString("ambito"),
                    new BigDecimal(filas.getString("limite")),
                    new BigDecimal(filas.getString("total"))
                ));
            }
            return List.copyOf(avisos);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al consultar el historial.", e);
        } finally {
            baseDatos.cerrarConexion(conexion);
        }
    }
}
