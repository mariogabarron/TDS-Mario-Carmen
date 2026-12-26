package es.um.tds.gastos.persistencia;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Properties;

import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.CuentaCompartida;


public final class BaseDatos implements GestorTransacciones {

    private final String url;

    private Connection conexionActiva;

    public BaseDatos(Path fichero) {

        // Como en el TPV de clase, ConfiguracionSQLite nos pasa la ruta.
        this.url = "jdbc:sqlite:" + fichero;

        // Adaptación al proyecto. Una base nueva o vacía empieza con tres categorías.
        // Lo comprobamos antes de abrirla. Si el usuario las borró, no reaparecen.
        boolean baseVacia = fichero.toFile().length() == 0;

        // JDBC, diap. 7. Preparamos las tablas al arrancar.
        crearTablas(baseVacia);
    }

    // JDBC, diap. 6 y 23. Como en BaseDatosSQLite del TPV, usamos
    // las propiedades del driver para comprobar las claves ajenas.
    synchronized Connection abrirConexion() {

        // Del proyecto. Un gasto y sus avisos deben usar la misma conexión.
        if (hayTransaccion()) {
            return conexionActiva;
        }

        Properties propiedades = new Properties();
        propiedades.setProperty("foreign_keys", "true");

        try {
            return DriverManager.getConnection(url, propiedades);

        } catch (SQLException e) {
            throw new ErrorPersistenciaException(
                "Error al abrir la base de datos.", e);
        }
    }

    // Cierre de la diap. 6, adaptado a la transacción compartida del proyecto.
    // Si la abrió ejecutar(), solo ese método debe cerrarla.
    synchronized void cerrarConexion(Connection conexion) {

        if (conexion != conexionActiva) {
            try {
                conexion.close();

            } catch (SQLException e) {
                throw new ErrorPersistenciaException(
                    "Error al cerrar la conexión.", e);
            }
        }
    }

    // JDBC, diap. 7. Una sentencia CREATE por cada tabla del proyecto.
    private void crearTablas(boolean nueva) {

        String categorias = """
            CREATE TABLE IF NOT EXISTS categorias (
                id TEXT PRIMARY KEY NOT NULL,
                nombre TEXT NOT NULL,
                clave TEXT NOT NULL UNIQUE
            )""";

        String gastos = """
            CREATE TABLE IF NOT EXISTS gastos (
                id TEXT PRIMARY KEY NOT NULL,
                importe TEXT NOT NULL,
                fecha TEXT NOT NULL,
                categoria_id TEXT NOT NULL REFERENCES categorias(id)
            )""";

        String alertas = """
            CREATE TABLE IF NOT EXISTS alertas (
                id TEXT PRIMARY KEY NOT NULL,
                limite TEXT NOT NULL,
                periodo TEXT NOT NULL,
                categoria_id TEXT REFERENCES categorias(id)
            )""";

        String notificaciones = """
            CREATE TABLE IF NOT EXISTS notificaciones (
                id INTEGER PRIMARY KEY,
                alerta_id TEXT NOT NULL REFERENCES alertas(id),
                creada TEXT NOT NULL,
                inicio TEXT NOT NULL,
                fin TEXT NOT NULL,
                ambito TEXT NOT NULL,
                limite TEXT NOT NULL,
                total TEXT NOT NULL
            )""";

        String cuentas = """
            CREATE TABLE IF NOT EXISTS cuentas (
                id TEXT PRIMARY KEY NOT NULL,
                nombre TEXT NOT NULL,
                reparto TEXT NOT NULL,
                clave TEXT NOT NULL
            )""";

        String integrantes = """
            CREATE TABLE IF NOT EXISTS integrantes (
                cuenta_id TEXT NOT NULL REFERENCES cuentas(id),
                nombre TEXT NOT NULL,
                peso TEXT NOT NULL,
                posicion INTEGER NOT NULL,
                PRIMARY KEY (cuenta_id, nombre),
                UNIQUE (cuenta_id, posicion)
            )""";

        String pagos = """
            CREATE TABLE IF NOT EXISTS pagos (
                id INTEGER PRIMARY KEY,
                cuenta_id TEXT NOT NULL,
                pagador TEXT NOT NULL,
                importe TEXT NOT NULL,
                FOREIGN KEY (cuenta_id, pagador)
                    REFERENCES integrantes(cuenta_id, nombre)
            )""";

        // JDBC, diap. 7 y 9. Creamos juntas las tablas
        // y las categorías iniciales.
        try (Connection conexion = abrirConexion();
             Statement sentencia = conexion.createStatement()) {

            conexion.setAutoCommit(false);

            sentencia.execute(categorias);
            sentencia.execute(gastos);
            sentencia.execute(alertas);
            sentencia.execute(notificaciones);
            sentencia.execute(cuentas);
            prepararNombresCuentas(conexion);
            sentencia.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_cuentas_clave ON cuentas(clave)");
            sentencia.execute(integrantes);
            sentencia.execute(pagos);
            sentencia.execute("""
                CREATE TABLE IF NOT EXISTS movimientos_importados (
                    huella TEXT PRIMARY KEY NOT NULL
                )""");
            boolean vinculada = false;
            try (var columnas = sentencia.executeQuery("PRAGMA table_info(movimientos_importados)")) {
                while (columnas.next()) {
                    if ("gasto_id".equals(columnas.getString("name"))) vinculada = true;
                }
            }
            if (!vinculada) {
                sentencia.execute("""
                    ALTER TABLE movimientos_importados ADD COLUMN gasto_id TEXT
                    REFERENCES gastos(id) ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED
                    """);
            }
            sentencia.execute("""
                CREATE INDEX IF NOT EXISTS idx_importacion_gasto ON movimientos_importados(gasto_id)
                """);

            // Las bases anteriores solo guardaban pagador e importe.
            var nombres = new HashSet<String>();
            try (var columnas = sentencia.executeQuery("PRAGMA table_info(pagos)")) {
                while (columnas.next()) nombres.add(columnas.getString("name"));
            }
            if (!nombres.contains("fecha")) sentencia.execute("ALTER TABLE pagos ADD COLUMN fecha TEXT");
            if (!nombres.contains("categoria")) sentencia.execute("ALTER TABLE pagos ADD COLUMN categoria TEXT");

            if (nueva) {
                CategoriasSQLite.insertar(
                    conexion, new Categoria("Alimentación"));

                CategoriasSQLite.insertar(
                    conexion, new Categoria("Transporte"));

                CategoriasSQLite.insertar(
                    conexion, new Categoria("Entretenimiento"));
            }

            conexion.commit();

        } catch (SQLException e) {
            throw new ErrorPersistenciaException(
                "Error al preparar la base de datos.", e);
        }
    }

    private void prepararNombresCuentas(Connection conexion) throws SQLException {
        try (Statement sentencia = conexion.createStatement()) {
            try (var columnas = sentencia.executeQuery("PRAGMA table_info(cuentas)")) {
                while (columnas.next()) {
                    if ("clave".equals(columnas.getString("name"))) return;
                }
            }

            sentencia.execute("ALTER TABLE cuentas ADD COLUMN clave TEXT");
            var primeraCuentaPorNombre = new LinkedHashMap<String, String>();
            try (var filas = sentencia.executeQuery("SELECT id, nombre FROM cuentas ORDER BY rowid")) {
                while (filas.next()) {
                    String clave = CuentaCompartida.claveNombre(filas.getString("nombre"));
                    primeraCuentaPorNombre.putIfAbsent(clave, filas.getString("id"));
                }
            }
            try (var actualizar = conexion.prepareStatement("UPDATE cuentas SET clave = ? WHERE id = ?")) {
                for (var entrada : primeraCuentaPorNombre.entrySet()) {
                    actualizar.setString(1, entrada.getKey());
                    actualizar.setString(2, entrada.getValue());
                    actualizar.addBatch();
                }
                actualizar.executeBatch();
            }
        }
    }

    synchronized boolean hayTransaccion() {
        return conexionActiva != null;
    }

    // JDBC, diap. 9 y 25. Se confirma el conjunto completo de escrituras.
    // GestorTransacciones pertenece al proyecto. 
    @Override
    public synchronized void ejecutar(Runnable operacion) {

        if (hayTransaccion()) {
            operacion.run();
            return;
        }

        try (Connection conexion = abrirConexion()) {

            conexion.setAutoCommit(false);
            conexionActiva = conexion;

            try {
                operacion.run();
                conexion.commit();

            } catch (SQLException | RuntimeException e) {

                // Si falla un gasto o un aviso, deshacemos todo el grupo.
                conexion.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw new ErrorPersistenciaException(
                "Error en la transacción.", e);

        } finally {
            conexionActiva = null;
        }
    }
}