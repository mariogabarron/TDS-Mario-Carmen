# Arquitectura y decisiones de diseño

| Responsabilidad | Clases y comportamiento |
|---|---|
| Presentación | JavaFX recoge los datos del formulario y muestra la tabla y los gráficos. La consola presenta un menú interactivo. Ambas entradas llaman a las operaciones de gestión. |
| Controlador | `GestionGastos` coordina el alta, la edición, el borrado, las consultas y la configuración de alertas. |
| Dominio | `Gasto` valida el importe, la fecha y la categoría. `FiltroGastos` aplica los criterios de consulta. `Alerta` contiene el límite y el ámbito. `EvaluadorAlertas` calcula el gasto acumulado en las fechas que determina la estrategia de la alerta. |
| Persistencia | Los contratos `RepositorioGastos`, `RepositorioCategorias` y `RepositorioAlertas` exponen operaciones con objetos de dominio. Sus implementaciones SQLite ejecutan SQL mediante JDBC. `BaseDatos` prepara el esquema y las conexiones. |

## Responsabilidades del formulario (GRASP)

`FormularioGastoView` conoce los campos y el gasto en edición. Como experto en esa información, convierte el importe escrito y devuelve los datos del formulario. `GastosViewController` coordina el alta o la modificación con `GestionGastos`, que aplica las reglas de negocio y gestiona la transacción. Esta separación mantiene la lógica de negocio independiente de JavaFX y permite cambiar los filtros sin perder lo que se estaba escribiendo.

## Registro e identidad

`GestionGastos.registrarGasto` comprueba que la categoría esté registrada, construye el gasto y llama a `RepositorioGastos.agregar`. El gasto y la categoría tienen identificadores UUID que se conservan al leerlos de SQLite. La igualdad de categoría depende del identificador. Así, la categoría seleccionada en un filtro coincide con la que se recupera en una consulta posterior aunque sean dos objetos Java distintos.

## Consultas y gráficos

Los meses seleccionados se combinan entre sí y las categorías seleccionadas también. Para entrar en el resultado, el gasto debe cumplir simultáneamente el criterio de mes, el de categoría y el intervalo de fechas. Los extremos indicados son inclusivos. La tabla, el calendario y las gráficas representan los gastos de la consulta. El importe acumulado por categoría se calcula con `BigDecimal`.

## Alertas y transacciones

Al registrar un gasto, `GestionGastos` guarda el apunte y entrega a `EvaluadorAlertas` los gastos registrados y cada alerta configurada. El evaluador devuelve una notificación cuando el total pasa de estar dentro del límite a superarlo. Al editar, el controlador recupera el gasto anterior para que el evaluador tenga en cuenta los cambios de importe, fecha o categoría.

`GestorTransacciones` agrupa la escritura del gasto y la de sus avisos. En SQLite, los repositorios utilizan la misma conexión durante la operación. Si falla una escritura, se revierte la transacción. En `importarLote`, la transacción comprende toda la lista de gastos y los avisos que se generan al incorporarlos.

## Configuración de las interfaces

JavaFX registra una instancia de `ConfiguracionSQLite` al arrancar. Los controladores de las vistas obtienen el servicio mediante `Configuracion.getInstancia().getGestionGastos()`. La consola obtiene el suyo de `ConfiguracionSQLite`. Ambas interfaces abren el mismo fichero en la carpeta personal del usuario, incluso cuando se ejecutan desde directorios distintos.

Las pruebas pueden utilizar `ConfiguracionMemoria`, que proporciona a `GestionGastos` los repositorios en memoria. Las reglas de filtrado y evaluación de alertas son las mismas en ambas configuraciones.

## Cuentas e importación

`GestionCuentas` utiliza `RepositorioCuentas` para recuperar las cuentas y sus pagos. `CuentaCompartida` calcula los saldos a partir de esos pagos y del reparto acordado. Los pagos compartidos quedan separados del total personal y de sus alertas.

`ImportacionView` recoge el fichero y presenta el resumen. `Importador.preparar` lee los movimientos y resuelve las cuentas antes de escribir. El resultado es un `LoteImportacion` que se puede descartar. Al aceptar, `Importador.confirmar` delega en `GestionGastos.importarLote` para guardar cuentas, pagos, categorías, gastos y avisos en una sola transacción. Solo después de confirmarla se avisa a los observadores.

El adaptador genera una huella SHA-256 de los campos del movimiento tras interpretar la fecha y el importe. La ruta, el formato de separación y el número de fila quedan fuera de la huella. Durante la preparación, `Importador` conserva la primera aparición de cada fila y consulta `RepositorioImportaciones` para excluir las ya registradas.

Al confirmar, `ImportacionesSQLite` registra las huellas en `movimientos_importados` dentro de la misma transacción que los gastos y pagos. La clave primaria evita que dos confirmaciones guarden una misma fila. Si la vista previa ha quedado desactualizada, se revierte el lote y se pide volver a abrir el fichero. La columna `gasto_id` vincula cada huella personal al gasto. SQLite comprueba la referencia al confirmar la transacción y elimina la huella en cascada cuando se borra el gasto. `AlmacenMemoria` mantiene el mismo vínculo y restaura las huellas si la operación falla.

Las huellas personales de la versión anterior carecen de identificador. Al volver a leer el fichero, se comparan la fecha, la categoría y el importe con los gastos actuales. Si falta el apunte, se ofrece recuperarlo y se guarda el vínculo al confirmar. Los pagos compartidos conservan su propio registro.
