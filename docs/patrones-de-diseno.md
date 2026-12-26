# Patrones de diseño · Gestión de Gastos

## Estrategia · Evaluación de alertas

Cada `Alerta` tiene una estrategia de tipo `EstrategiaPeriodo`. Al crear la alerta, `PeriodoAlerta` proporciona la estrategia correspondiente a la periodicidad elegida. `PeriodoSemanal` toma la semana de lunes a domingo y `PeriodoMensual` toma el mes natural de la fecha del gasto.

`EvaluadorAlertas` pide a la estrategia las fechas de inicio y fin. Suma los gastos comprendidos entre ambas fechas y, si la alerta tiene una categoría, cuenta solo los de esa categoría. Con un límite mensual de 100 € en videojuegos, pasar de 95 € a 100 € deja el gasto dentro del presupuesto. Al pasar de 100 € a 101 € se genera un aviso. Mientras el total siga por encima del límite, los gastos siguientes no generan nuevos avisos por esa alerta en ese periodo.

## Repositorio · Gastos, categorías y alertas

`GestionGastos` utiliza los contratos `RepositorioGastos`, `RepositorioCategorias` y `RepositorioAlertas`. En el [registro de un gasto](diagrama-interaccion-hu01.md), el controlador solicita el alta al repositorio de gastos. Si el evaluador devuelve una notificación, el controlador encarga su escritura al repositorio de alertas dentro de la misma transacción.

Las implementaciones JDBC convierten las filas de SQLite en objetos del dominio. La configuración en memoria ofrece los mismos contratos y permite probar el controlador con datos independientes del fichero del usuario.

## Singleton · Gestión de ventanas

`SceneManager` centraliza la apertura de ventanas JavaFX. Su constructor es privado y `getInstancia()` da acceso a la misma instancia desde las vistas.

La configuración se establece en el arranque con `Configuracion.setInstancia`, que admite una sola asignación. Los controladores JavaFX consultan esa configuración para acceder al mismo servicio de gestión.

## Estrategia · Reparto de pagos

`CuentaCompartida` delega el cálculo de las cuotas en `Reparto`. Las constantes del enumerado implementan `peso` de forma distinta. `EQUITATIVO` asigna el mismo peso a todos y `PORCENTUAL` utiliza los porcentajes acordados. El algoritmo común distribuye los céntimos sobrantes por orden de mayor resto y, en caso de empate, por orden de inscripción.

## Observador · Avisos inmediatos

`SceneManager` se registra en `GestionGastos` mediante `addObservadorAlertas`. Al confirmar la operación, el controlador comunica los avisos nuevos mediante `ObservadorAlertas.avisar`. Así puede agrupar los avisos de una importación en una ventana sin que el controlador dependa de JavaFX.

## Adaptador · Lectura de movimientos

El importador espera un `LectorMovimientos` que devuelva objetos `Movimiento`. El lector disponible, `LectorCSV`, ofrece `leerFilas`. `AdaptadorCSV` implementa la interfaz esperada y contiene una referencia al lector. Traduce las columnas, valida la moneda y convierte las fechas e importes. La posición de cada columna se resuelve por su cabecera.

## Método Factoría · Selección del lector

`Importador.preparar` llama al método abstracto `crearLector()`. Las subclases `ImportadorCSV` e `ImportadorTSV` construyen el adaptador con un lector configurado para comas o tabuladores. Ambas heredan la preparación y confirmación del lote. Un nuevo formato puede proporcionar su propio lector sin duplicar la gestión de cuentas.
