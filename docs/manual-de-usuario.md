# Manual de usuario

## Registrar y consultar gastos

En la parte inferior de la ventana, escribe el importe en euros, elige una fecha y selecciona una categoría. Pulsa **Añadir gasto**. Para crear una categoría, pulsa **Nueva categoría** e introduce su nombre. Para modificar un apunte, selecciona su fila, pulsa **Editar seleccionado**, cambia los datos y pulsa **Guardar cambios**. **Eliminar seleccionado** permite borrar el apunte tras confirmar la operación.

![Tabla con tres gastos y formulario de alta](imagenes/gastos.png)

Selecciona meses o categorías, o indica las fechas **Desde** y **Hasta**, y pulsa **Aplicar filtros**. La cabecera indica el total y el número de gastos de la consulta. Las pestañas **Barras** y **Circular** muestran los importes agrupados por categoría. **Limpiar filtros** recupera la consulta completa.

## Calendario

Abre **Calendario** para ver el total de cada día. Pulsa una fecha para consultar sus gastos por categoría e importe. Usa **Anterior**, **Siguiente** y **Hoy** para navegar. Los filtros se mantienen al cambiar de mes. La cabecera general suma toda la consulta y **Total del mes** solo suma el mes visible. Si la fecha seleccionada queda sin gastos al actualizar la consulta, se muestra el último día con resultados, si lo hay.

![Detalle de los dos gastos del 20 de agosto](imagenes/calendario.png)

## Configurar una alerta

Pulsa **Configurar alertas**, introduce el límite y selecciona la periodicidad semanal o mensual. Mantén marcada **Todas las categorías** para controlar el gasto general. Para controlar una sola, desmarca la casilla y elige la categoría. Pulsa **Crear alerta**. La nueva alerta aparece en **Alertas configuradas**.

## Consultar un aviso

Al superar el límite, JavaFX muestra el aviso en cuanto se guarda la operación. Igualar el límite no genera un aviso. Para volver a leerlo, abre **Historial de notificaciones**. En la imagen, los dos gastos de Videojuegos prueba suman 101 € en noviembre. El total supera el límite mensual de 100 € y genera un aviso. Los 12,30 € de Transporte quedan fuera de esa alerta. El historial conserva la notificación al cerrar y volver a abrir la aplicación.

![Aviso mensual con el periodo, el total de 101 euros y el límite de 100 euros](imagenes/historial.png)

## Repartir un gasto

1. Abre **Cuentas compartidas** y selecciona **Nueva cuenta**. Elige un nombre distinto para cada cuenta. Se ignoran las mayúsculas y los espacios al principio y al final. El nombre **Personal** está reservado para los gastos personales.
2. Para dividir a partes iguales, añade a cada integrante con **Añadir**. Para un reparto distinto, marca antes **Reparto por porcentajes** e indica el porcentaje de cada persona. Deben sumar el 100 %.
3. Revisa la lista antes de pulsar **Crear cuenta**. Los integrantes quedan fijados.
4. En **Pagos y saldos**, selecciona la cuenta, el pagador y el importe. Pulsa **Registrar pago**.

Si Raquel paga 30 € y Luis 9 € en una cuenta equitativa con María, a cada uno le corresponden 13 €. Raquel debe recibir 17 €, Luis debe aportar 4 € y María 13 €. Un saldo positivo indica dinero a recibir.

![Consulta de cuentas compartidas](imagenes/cuentas.png)

## Importar movimientos

Pulsa **Importar gastos…** y elige un CSV separado por comas o un TSV separado por tabuladores. Comprueba los integrantes y los importes antes de aceptar. El resumen muestra el número de filas repetidas que se omiten y suma únicamente las nuevas. Si todas se habían importado, aparece **No hay movimientos nuevos** y la operación termina sin guardar cambios.

Con el [fichero de ejemplo](../src/test/resources/tds-ejemplo-datos-gastos.csv) y una base vacía, el resultado es el siguiente.

| Cuenta | Movimientos | Importe | Dónde comprobar el recuento y el importe |
|---|---:|---:|---|
| Personal | 11 | 119,68 € | Vista previa o tabla de gastos sin filtros tras importar |
| Compartida 1 | 9 | 158,80 € | Vista previa antes de confirmar |
| Compartida 2 | 9 | 132,28 € | Vista previa antes de confirmar |

Tras la importación, **Cuentas compartidas → Pagos y saldos** permite registrar pagos y consultar cuánto debe aportar o recibir cada integrante. El número de pagos y el importe total por cuenta solo aparecen en la vista previa de la importación.

La aplicación crea cada cuenta compartida nueva con los pagadores del fichero y reparto equitativo. Si falta alguien que no ha pagado o quieres usar porcentajes, cancela y crea antes la cuenta con el mismo nombre. Una cuenta existente conserva su reparto. Si en una base antigua coinciden varias cuentas o el pagador no pertenece a la cuenta, la importación se interrumpe.

### Cómo se reconocen los duplicados

La aplicación compara la fecha y hora, la cuenta, el medio de pago, la categoría, el pagador, el importe en euros y la nota. Dos compras del mismo día por el mismo importe se distinguen, por ejemplo, si cambia la hora. Si dos operaciones reales coinciden en todos esos campos, usa notas diferentes para que se importen ambas.

La comprobación funciona dentro de un fichero y entre importaciones, incluso tras cerrar la aplicación. Los gastos introducidos a mano no se marcan como importados. Editar un gasto conserva el vínculo con su fila de origen. Si lo eliminas y vuelves a abrir el fichero, puedes recuperarlo sin repetir los demás gastos ni los pagos compartidos. La tabla principal muestra solo gastos personales. Los pagos de las cuentas compartidas se conservan por separado.

**Importaciones anteriores a este control.** La aplicación no puede reconocer de forma fiable las filas que se guardaron sin su identificador de origen. Si ya cargaste un extracto con una versión anterior, evita volver a importarlo. Los datos existentes se conservan.

### Preparar otro fichero

Incluye las columnas `Date`, `Account`, `Category`, `Subcategory`, `Payer`, `Amount` y `Currency`. Usa fechas en orden mes/día/año con hora y minutos, por ejemplo `3/2/2022 10:11` para el 2 de marzo. Indica importes positivos en EUR, como `4.50`. La aplicación conserva el día y usa `Subcategory` como categoría o, si está vacía, `Category`. La hora y la nota opcional (`Note`) se utilizan para reconocer la fila y no se muestran en el gasto.

## Usar la consola

Ejecuta `mvn clean javafx:run@consola` desde la carpeta del proyecto y escribe el número de la opción. Utiliza **1** para consultar los gastos, **2** para dar de alta, **3** para modificar y **4** para eliminar. Las opciones **5** y **6** permiten listar y crear categorías. La opción **0** cierra la consola. En JavaFX, las categorías creadas desde la consola aparecen al volver a la ventana o desplegar el selector. Pulsa **Aplicar filtros** o **Limpiar filtros** para consultar los gastos guardados desde la consola.
