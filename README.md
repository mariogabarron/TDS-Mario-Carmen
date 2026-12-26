<h1 align="center">Gestión de Gastos</h1>

<p align="center">
  Tecnología de Desarrollo Software<br>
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

En JavaFX puedes importar movimientos CSV o TSV, consultar el historial de alertas y repartir pagos entre los integrantes de una cuenta. La consola permite gestionar gastos personales y categorías.

![Pantalla principal de JavaFX](docs/imagenes/gastos.png)

## Ejecución

**Requisitos:** JDK 21 y Maven.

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

En **Importar gastos…**, selecciona el [CSV de ejemplo](src/test/resources/tds-ejemplo-datos-gastos.csv). El resumen muestra 29 movimientos por 410,76 €. Puedes cancelar sin guardar. Consulta el [manual](docs/manual-de-usuario.md) antes de repetir una importación.

### Pruebas

```bash
mvn clean test
```

## Documentación

| Documento | Contenido |
| :--- | :--- |
| [Modelo de dominio](docs/diagramas-gestion-gastos.md) | Diagramas de clases y relaciones del dominio. |
| [Historias de usuario](docs/historias-de-usuario.md) | Requisitos funcionales y criterios de aceptación. |
| [Diagrama de interacción](docs/diagrama-interaccion-hu01.md) | Interacción entre objetos durante el registro de un gasto. |
| [Arquitectura y diseño](docs/arquitectura-y-diseno.md) | Organización del sistema y justificación de las decisiones de diseño. |
| [Patrones de diseño](docs/patrones-de-diseno.md) | Aplicación y justificación de los patrones utilizados. |
| [Manual de usuario](docs/manual-de-usuario.md) | Uso de JavaFX y la consola, reparto de pagos e importación. |


## Seguimiento del proyecto

### Gastos y alertas

- [x] Mostrar una notificación inmediata al superar el límite de una alerta.
- [ ] Ampliar las pruebas unitarias de gastos, categorías, filtros y validaciones.
- [ ] Añadir pruebas de búsqueda por identificador y persistencia.
- [x] Comprobar que un lote fallido se revierte sin avisar a los observadores.
- [ ] Repetir la verificación de JavaFX y la consola con la versión final.

### Cuentas compartidas e importación

- [x] Implementar cuentas compartidas.
- [x] Implementar reparto equitativo y porcentual mediante el patrón Estrategia.
- [x] Implementar el cálculo y la consulta de saldos.
- [x] Implementar la importación de ficheros mediante los patrones Adaptador y Método Factoría.
- [x] Probar el importador con el CSV de la asignatura, datos inválidos y reapertura de SQLite.

### Mejoras opcionales

- [ ] Implementar una vista de calendario.
- [x] Mejorar el diseño visual y la usabilidad de JavaFX.
- [ ] Sincronizar las categorías de los filtros ante modificaciones y eliminaciones.
- [ ] Diferenciar los errores de persistencia de los errores de actualización de la vista.

### Documentación y entrega

- [x] Documentar cuentas, avisos inmediatos e importación en las historias, el modelo, la arquitectura, los patrones y el manual.
- [ ] Ejecutar todas las pruebas y verificar el funcionamiento desde una instalación limpia.
