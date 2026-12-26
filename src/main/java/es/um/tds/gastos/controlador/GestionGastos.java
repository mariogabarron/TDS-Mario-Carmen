package es.um.tds.gastos.controlador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import es.um.tds.gastos.modelo.Alerta;
import es.um.tds.gastos.modelo.Notificacion;
import es.um.tds.gastos.modelo.PeriodoAlerta;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import es.um.tds.gastos.modelo.Categoria;
import es.um.tds.gastos.modelo.Gasto;
import es.um.tds.gastos.modelo.FiltroGastos;
import es.um.tds.gastos.modelo.EvaluadorAlertas;

import es.um.tds.gastos.persistencia.RepositorioGastos;
import es.um.tds.gastos.persistencia.RepositorioCategorias;
import es.um.tds.gastos.persistencia.RepositorioAlertas;
import es.um.tds.gastos.persistencia.GestorTransacciones;

public class GestionGastos {

    private final RepositorioAlertas alertas;
    private final RepositorioGastos gastos;
    private final RepositorioCategorias categorias;
    private final EvaluadorAlertas evaluador = new EvaluadorAlertas();
    private final GestorTransacciones transacciones;

    // BLOQUE 2. Observer, tema 08, diap. 53. Como Moon en el ejemplo,
    // guardamos los objetos que quieren recibir los avisos.
    private final List<ObservadorAlertas> observadores = new ArrayList<>();
	
	public GestionGastos(RepositorioGastos gastos, RepositorioCategorias categorias, 
			RepositorioAlertas alertas, GestorTransacciones transacciones) {
		this.gastos = Objects.requireNonNull(gastos);
	    this.categorias = Objects.requireNonNull(categorias);
	    this.alertas = Objects.requireNonNull(alertas);
	    this.transacciones = Objects.requireNonNull(transacciones);
	}
	

    // BLOQUE 2. Equivale a addLandingObserver de la diap. 53.
    // Registramos cada observador una sola vez.
    public void addObservadorAlertas(ObservadorAlertas observador) {
        if (!observadores.contains(observador)) {
            observadores.add(observador);
        }
    }

    // BLOQUE 2. El for de Moon.land() avisa a los observadores.
    // Aquí solo se envían los avisos nuevos, nunca el historial completo.
    private void notificarObservadores(List<Notificacion> nuevas) {
        if (nuevas.isEmpty()) {
            return;
        }

        // Todos reciben la misma lista y ninguno puede modificarla.
        List<Notificacion> avisos = List.copyOf(nuevas);
        for (ObservadorAlertas observador : observadores) {
            observador.avisar(avisos);
        }
    }

	public void crearAlerta(
	        BigDecimal limite,
	        PeriodoAlerta periodo,
	        Categoria categoria) {
		
		if (periodo == null) {
		    throw new IllegalArgumentException(
		        "Selecciona una periodicidad."
		    );
		}

	    if (categoria != null) {
	        comprobarCategoria(categoria);
	    }
	    alertas.agregar(
	        new Alerta(
	            UUID.randomUUID(),
	            limite,
	            periodo.estrategia(),
	            categoria
	        )
	    );
	}
    public List<Alerta> getAlertas() {
        return alertas.listar();
    }

    public List<Notificacion> getHistorial() {
        return alertas.historial();
    }

    public void importarGastos(List<Gasto> importados) {
        List<Gasto> lote = List.copyOf(importados);
        importarLote(() -> lote);
    }

    // Cuentas, pagos, categorías, gastos y avisos forman una sola transacción.
    void importarLote(Supplier<List<Gasto>> prepararGastos) {
        List<Notificacion> nuevas = new ArrayList<>();
        transacciones.ejecutar(() -> {
            List<Gasto> lote = prepararGastos.get();
            var configuradas = alertas.listar();
            List<Gasto> registrados = new ArrayList<>();
            if (!configuradas.isEmpty()) registrados.addAll(gastos.listar());
            for (Gasto gasto : lote) {
                gastos.agregar(gasto);
                registrados.add(gasto);
                evaluarAlertas(gasto, null, nuevas, registrados, configuradas);
            }
        });
        notificarObservadores(nuevas);
    }

    public List<Gasto> getGastos() {
        return gastos.listar();
    }

    public List<Categoria> getCategorias() {
        return categorias.listar();
    }

    public Categoria crearCategoria(String nombre) {
        Categoria nueva = new Categoria(nombre);
        categorias.agregar(nueva);
        return nueva;
    }

    public Categoria modificarCategoria(Categoria categoria, String nombre) {
        comprobarCategoria(categoria);
        Categoria actualizada = new Categoria(categoria.getId(), nombre);
        categorias.modificar(actualizada);
        return actualizada;
    }

    public void eliminarCategoria(Categoria categoria) {
        comprobarCategoria(categoria);
        categorias.eliminar(categoria);
    }


	public Gasto registrarGasto(BigDecimal importe,
	        					LocalDate fecha, Categoria categoria) {
	
	    comprobarCategoria(categoria);
	    Gasto gasto = new Gasto(importe, fecha, categoria);

	    List<Notificacion> nuevas = new ArrayList<>();
	    transacciones.ejecutar(() -> {
	        gastos.agregar(gasto);
	        // Es un alta. No hay un gasto anterior que descontar.
	        evaluarAlertas(gasto, null, nuevas);
	    });

	    // JDBC, diap. 9 y 25. 
	    // Avisamos después para que la ventana solo muestre datos guardados.
	    notificarObservadores(nuevas);
	
	    return gasto;
	}

	public void modificarGasto(Gasto gasto, BigDecimal importe,
	        			LocalDate fecha, Categoria categoria) {
	
	    comprobarGasto(gasto);
	    comprobarCategoria(categoria);
	
	    Gasto actualizado = new Gasto(
	        gasto.getId(), importe, fecha, categoria
	    );
	
	    // BLOQUE 2. Al editar también podemos superar un límite.
	    List<Notificacion> nuevas = new ArrayList<>();
	    transacciones.ejecutar(() -> {
	    	Gasto anterior = gastos.buscarPorId(gasto.getId())
	    		    .orElseThrow(() -> new IllegalArgumentException(
	    		        "El gasto no está registrado."
	    		    ));
	
	        gastos.modificar(actualizado);
	        // El evaluador compara el total anterior con el actualizado.
	        evaluarAlertas(actualizado, anterior, nuevas);
	    });

	    // Igual que en el alta, esperamos a que termine el guardado.
	    notificarObservadores(nuevas);
	}


    public void eliminarGasto(Gasto gasto) {
        comprobarGasto(gasto);
        gastos.eliminar(gasto);
    }

    public BigDecimal calcularTotal() {
        return calcularTotal(getGastos());
    }

    public BigDecimal calcularTotal(List<Gasto> gastos) {
        return gastos.stream()
            .map(Gasto::getImporte)
            .reduce(new BigDecimal("0.00"), BigDecimal::add);
    }
    private void comprobarCategoria(Categoria categoria) {
        if (categoria == null || !getCategorias().contains(categoria)) {
            throw new IllegalArgumentException(
                "Selecciona una categoría registrada."
            );
        }
    }

    private void comprobarGasto(Gasto gasto) {
        if (gasto == null) {
            throw new IllegalArgumentException(
                "El gasto no está registrado."
            );
        }
    }
    
    public Map<Categoria, BigDecimal> calcularTotalesPorCategoria(
            List<Gasto> gastosConsultados) {

        return gastosConsultados.stream()
            .collect(Collectors.groupingBy(
                Gasto::getCategoria,
                LinkedHashMap::new,
                Collectors.reducing(
                    new BigDecimal("0.00"),
                    Gasto::getImporte,
                    BigDecimal::add
                )
            ));
    }
    
    public List<Gasto> filtrarGastos(FiltroGastos filtro) {
        return getGastos().stream()
            .filter(filtro::cumple)
            .toList();
    }
    
    // Conservamos el evaluador y las estrategias semanal y mensual.
    // La lista nos permite recordar qué avisos se han generado esta vez.
    private void evaluarAlertas(Gasto actual, Gasto anterior,
                                List<Notificacion> nuevas) {

        evaluarAlertas(actual, anterior, nuevas, gastos.listar(), alertas.listar());
    }

    private void evaluarAlertas(Gasto actual, Gasto anterior, List<Notificacion> nuevas,
                                List<Gasto> registrados, List<Alerta> configuradas) {
        for (Alerta alerta : configuradas) {

            evaluador.evaluar(
                alerta, actual, anterior, registrados
            ).ifPresent(notificacion -> {
                // Como antes, guardamos el aviso en el historial.
                alertas.guardarNotificacion(alerta, notificacion);

                // También lo apuntamos para avisar al terminar.
                nuevas.add(notificacion);
            });
        }
    }
    
}
