<h1 align="center">Gestión de Gastos</h1>

<p align="center">
  Tecnologías de Desarrollo de Software<br>
  Universidad de Murcia · Curso 2026/2027
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-333333?style=flat-square" alt="Java">
  <img src="https://img.shields.io/badge/JavaFX-21-333333?style=flat-square" alt="JavaFX">
  <img src="https://img.shields.io/badge/Maven-333333?style=flat-square" alt="Maven">
</p>

---

## Integrantes

| Nombre | Correo electrónico | Subgrupo |
| :--- | :--- | :---: |
| Mario Gabarrón Espín | m.gabarronespin@um.es | 1.3 |
| Carmen Lorente Cámara | carmen.lorentec@um.es | 1.3 |

## Descripción

Aplicación de gestión de gastos personales y compartidos,
orientada al registro, organización y análisis de gastos mediante
consultas, filtros, representaciones gráficas y alertas de consumo. Sigue una arquitectura Modelo-Vista-Controlador, separando la presentación,
la lógica de aplicación y el modelo de dominio. Se utiliza JavaFX
para la interfaz gráfica y Maven para la gestión de dependencias.

En JavaFX puedes consultar los gastos en una tabla, dos gráficos y un calendario mensual. Los filtros de fechas, meses y categorías se aplican a las cuatro vistas. También puedes configurar alertas semanales o mensuales, revisar su historial, repartir pagos a partes iguales o por porcentajes e importar movimientos CSV y TSV. La consola permite gestionar gastos personales y categorías.

![Pantalla principal de JavaFX](docs/imagenes/gastos.png)

## Ejecución

Utiliza JDK 21 y Maven. Ejecuta los comandos desde la carpeta que contiene `pom.xml`.

### Interfaz gráfica

```bash
mvn clean javafx:run
```

### Interfaz de consola

Esta ejecución de Maven arranca `ConsolaGastos` con las dependencias del proyecto. Introduce el número de una opción en el menú y pulsa Intro. Para salir, escribe `0`.

```bash
mvn clean javafx:run@consola
```

Ambas interfaces utilizan `gestion-gastos-tds.db` en la carpeta personal del usuario.

Log4j escribe en `~/gestion-gastos.log`.

### Probar la importación

1. Con una base vacía, abre **Importar gastos…** y selecciona [tds-ejemplo-datos-gastos.csv](src/test/resources/tds-ejemplo-datos-gastos.csv). Puedes cancelar la vista previa sin guardar nada.
2. Confirma los 29 movimientos por 410,76 €. La tabla personal recoge 11 gastos por 119,68 €. En **Cuentas compartidas** quedan 18 pagos por 291,08 € entre las dos cuentas.
3. Vuelve a seleccionar el fichero. La aplicación indica que ha omitido las 29 filas y mantiene los totales y el historial de alertas. Si el extracto incluye movimientos nuevos, solo esos entran en la vista previa.

Si borras un gasto personal y vuelves a abrir el extracto, puedes importar de nuevo ese gasto. Los pagos compartidos permanecen en sus cuentas aunque la tabla personal esté vacía.

La detección de duplicados funciona por movimiento, incluso al cambiar el nombre del archivo o al pasar de CSV a TSV. Los datos importados con versiones sin este control carecen de identificador de origen. Evita volver a cargar esos extractos. Consulta los [criterios de importación](docs/manual-de-usuario.md#importar-movimientos).

### Pruebas

```bash
mvn clean test
```

Las pruebas JUnit utilizan repositorios en memoria y bases SQLite temporales. Cubren altas, edición y borrado, búsquedas por identificador, filtros combinados, validación de importes y categorías, alertas, repartos, importaciones repetidas y la reversión de un lote fallido.

## Documentación

| Documento | Contenido |
| :--- | :--- |
| [Modelo de dominio](docs/diagramas-gestion-gastos.md) | Diagramas de clases y relaciones del dominio. |
| [Historias de usuario](docs/historias-de-usuario.md) | Requisitos funcionales y criterios de aceptación. |
| [Diagrama de interacción](docs/diagrama-interaccion-hu01.md) | Interacción entre objetos durante el registro de un gasto. |
| [Arquitectura y diseño](docs/arquitectura-y-diseno.md) | Organización del sistema y justificación de las decisiones de diseño. |
| [Patrones de diseño](docs/patrones-de-diseno.md) | Aplicación y justificación de los patrones utilizados. |
| [Manual de usuario](docs/manual-de-usuario.md) | Uso de JavaFX y la consola, reparto de pagos e importación. |
