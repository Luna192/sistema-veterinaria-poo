package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.aplicacion.RegistroTurnos;
import com.veterinaria.modelo.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import static com.veterinaria.interfaz.Componentes.*;

public class PrincipalController {
    @FXML private BorderPane raiz;
    @FXML private StackPane contenido;
    @FXML private Label estado;
    @FXML private Label fechaActual;
    @FXML private ProgressIndicator progreso;
    @FXML private ToggleButton navInicio;
    @FXML private ToggleButton navClientes;
    @FXML private ToggleButton navTurnos;
    @FXML private ToggleButton navHistorial;
    @FXML private ToggleButton navCatalogos;

    private final BooleanProperty ocupado = new SimpleBooleanProperty(false);
    private final ExecutorService trabajador = Executors.newSingleThreadExecutor(tarea -> {
        Thread hilo = new Thread(tarea, "veterinaria-datos");
        hilo.setDaemon(true);
        return hilo;
    });
    private ContextoInterfaz contexto;
    private DatosInterfaz datos;
    private Seccion seccion = Seccion.INICIO;
    private String fichaElegida;
    private boolean pestanaVacunas;
    private int diasAlerta = 30;
    private enum Seccion { INICIO, CLIENTES, TURNOS, HISTORIAL, CATALOGOS }

    public void configurar(ContextoInterfaz contexto) {
        this.contexto = contexto;
        raiz.disableProperty().bind(ocupado);
        progreso.visibleProperty().bind(ocupado);
        progreso.managedProperty().bind(ocupado);
        ToggleGroup navegacion = new ToggleGroup();
        for (ToggleButton boton : java.util.List.of(navInicio, navClientes,
                navTurnos, navHistorial, navCatalogos)) boton.setToggleGroup(navegacion);
        recargar("Información actualizada.");
    }

    public ContextoInterfaz contexto() { return contexto; }
    public DatosInterfaz datos() { return datos; }
    public Window ventana() { return raiz.getScene().getWindow(); }
    public boolean estaOcupado() { return ocupado.get(); }
    public String fichaElegida() { return fichaElegida; }
    public void recordarFicha(String ficha) { fichaElegida = ficha; }
    public void recordarPestanaVacunas(boolean vacunas) { pestanaVacunas = vacunas; }
    public int diasAlerta() { return diasAlerta; }

    public void cambiarDiasAlerta(int dias) {
        diasAlerta = dias;
        pestanaVacunas = true;
        recargar("Alertas actualizadas para los próximos " + dias + " días.");
    }

    public <T> void ejecutar(Callable<T> operacion, Consumer<T> alCompletar,
                            Consumer<Throwable> alFallar) {
        if (estaOcupado()) return;
        ocupado.set(true);
        estado.setText("Procesando…");
        Task<T> tarea = new Task<>() {
            @Override protected T call() throws Exception { return operacion.call(); }
        };
        tarea.setOnSucceeded(evento -> {
            ocupado.set(false);
            estado.setText("Listo.");
            try { alCompletar.accept(tarea.getValue()); }
            catch (RuntimeException e) { mostrarError(e); }
        });
        tarea.setOnFailed(evento -> {
            ocupado.set(false);
            estado.setText("La operación no se completó.");
            alFallar.accept(tarea.getException());
        });
        trabajador.execute(tarea);
    }

    public <T> void ejecutar(Callable<T> operacion, Consumer<T> alCompletar) {
        ejecutar(operacion, alCompletar, this::mostrarError);
    }

    public void recargar(String mensaje) {
        ejecutar(() -> contexto.cargar(diasAlerta), nuevos -> {
            datos = nuevos;
            fechaActual.setText(LocalDate.now().format(FECHA));
            mostrarSeccion();
            estado.setText(mensaje);
        });
    }

    public void modificar(Callable<?> operacion, String mensaje) {
        ejecutar(operacion, resultado -> recargar(mensaje));
    }

    public void avisar(String mensaje) { estado.setText(mensaje); }

    public void mostrarError(Throwable error) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.initOwner(ventana());
        alerta.setTitle("No se pudo completar la operación");
        alerta.setHeaderText("Revisá la información");
        alerta.setContentText(mensajeError(error));
        alerta.show();
    }

    @FXML public void actualizar() { recargar("Información actualizada."); }
    @FXML public void irInicio() { seccion = Seccion.INICIO; mostrarSeccion(); }
    @FXML public void irClientes() { seccion = Seccion.CLIENTES; mostrarSeccion(); }
    @FXML public void irTurnos() { seccion = Seccion.TURNOS; mostrarSeccion(); }
    @FXML public void irHistorial() { seccion = Seccion.HISTORIAL; mostrarSeccion(); }
    @FXML public void irCatalogos() { seccion = Seccion.CATALOGOS; mostrarSeccion(); }

    public void abrirHistorial(FichaMascota ficha, boolean vacunas) {
        fichaElegida = ficha.mascota().getNumeroFicha();
        pestanaVacunas = vacunas;
        irHistorial();
    }

    private void mostrarSeccion() {
        if (datos == null) return;
        Node vista = switch (seccion) {
            case INICIO -> inicio();
            case CLIENTES -> new ClientesController(this).vista();
            case TURNOS -> new TurnosController(this).vista();
            case HISTORIAL -> new HistorialController(this, pestanaVacunas).vista();
            case CATALOGOS -> catalogos();
        };
        contenido.getChildren().setAll(desplazable(vista));
        switch (seccion) {
            case INICIO -> navInicio.setSelected(true);
            case CLIENTES -> navClientes.setSelected(true);
            case TURNOS -> navTurnos.setSelected(true);
            case HISTORIAL -> navHistorial.setSelected(true);
            case CATALOGOS -> navCatalogos.setSelected(true);
        }
    }

    private Node indicador(String nombre, String valor, String detalle) {
        VBox caja = tarjeta(etiqueta(nombre, "muted"), etiqueta(valor, "stat-value"),
                etiqueta(detalle, "stat-detail"));
        HBox.setHgrow(caja, Priority.ALWAYS);
        caja.setMaxWidth(Double.MAX_VALUE);
        caja.setPrefWidth(200);
        return caja;
    }

    private Node inicio() {
        long turnosHoy = datos.turnos().stream().map(Opcion::valor)
                .filter(t -> t.getFechaHoraInicio().toLocalDate().equals(LocalDate.now()))
                .filter(t -> t.getEstado() != EstadoTurno.CANCELADO).count();
        long activas = datos.mascotas().stream().filter(f -> f.mascota().estaActiva()).count();
        HBox resumen = fila(indicador("Turnos de hoy", "" + turnosHoy, "Agenda del día"),
                indicador("Clientes", "" + datos.clientes().size(), "Propietarios registrados"),
                indicador("Mascotas activas", "" + activas, "Fichas disponibles para atención"),
                indicador("Alertas de vacunas", "" + datos.alertas().size(),
                        "Vencidas o próximas en " + diasAlerta + " días"));

        TableView<Opcion<Turno>> agenda = tabla("agenda-inicio");
        agenda.getColumns().add(columna("Fecha y hora", o -> o.valor().getFechaHoraInicio().format(FECHA_HORA)));
        agenda.getColumns().add(columna("Mascota", o -> o.valor().getMascota().getNombre()));
        agenda.getColumns().add(columna("Servicios", o -> TurnosController.servicios(o.valor())));
        agenda.getColumns().add(columna("Estado", o -> o.valor().getEstado().toString()));
        agenda.getItems().setAll(datos.turnos().stream()
                .filter(o -> o.valor().getEstado() == EstadoTurno.PENDIENTE
                        || o.valor().getEstado() == EstadoTurno.CONFIRMADO)
                .filter(o -> !o.valor().getFechaHoraInicio().isBefore(LocalDateTime.now()))
                .sorted(Comparator.comparing(o -> o.valor().getFechaHoraInicio()))
                .limit(8).toList());
        agenda.setPrefHeight(270);

        VBox alertas = tarjeta(etiqueta("Alertas y disponibilidad", "section-title"));
        for (AplicacionVacuna aplicacion : datos.alertas().stream().limit(5).toList()) {
            boolean vencida = !LocalDate.now().isBefore(aplicacion.getFechaProximaDosis());
            alertas.getChildren().add(etiqueta((vencida ? "Vencida · " : "Próxima · ")
                    + aplicacion.getMascota().getNombre() + " ("
                    + aplicacion.getMascota().getNumeroFicha() + ") · "
                    + aplicacion.getVacuna().getNombreComercial() + " · "
                    + aplicacion.getFechaProximaDosis().format(FECHA), vencida ? "alert-danger" : "alert-info"));
        }
        if (datos.alertas().isEmpty()) alertas.getChildren().add(etiqueta("Sin alertas de vacunación.", "muted"));
        datos.servicios().stream().map(Opcion::valor).filter(Guarderia.class::isInstance)
                .map(Guarderia.class::cast).findFirst().ifPresent(guarderia -> {
                    LocalDateTime ahora = LocalDateTime.now();
                    int ocupacion = new RegistroTurnos(datos.turnos().stream().map(Opcion::valor).toList())
                            .calcularOcupacionMaxima(guarderia, ahora, ahora.plusNanos(1));
                    alertas.getChildren().add(etiqueta("Guardería ahora: " + ocupacion
                            + " de 10 lugares ocupados. Ingreso y salida dentro del mismo día.", "alert-info"));
                });
        return pagina("Inicio", "Organizá la atención y consultá la actividad de la veterinaria.", resumen,
                fila(primario("Registrar cliente", "inicio-cliente", () -> new ClientesController(this).nuevoCliente()),
                        boton("Agregar mascota", "inicio-mascota", () -> new ClientesController(this).nuevaMascota()),
                        boton("Nuevo turno", "inicio-turno", () -> new TurnosController(this).nuevoTurno())),
                tarjeta(fila(etiqueta("Próximos turnos", "section-title"),
                        boton("Ver agenda", "ver-agenda", this::irTurnos)), agenda), alertas);
    }

    private Node catalogos() {
        TableView<Opcion<Veterinario>> veterinarios = tabla("catalogo-veterinarios");
        veterinarios.getColumns().add(columna("Profesional", Opcion::descripcion));
        veterinarios.getColumns().add(columna("Especialidades informativas", o ->
                o.valor().getEspecialidades().stream().map(Enum::toString).sorted()
                        .collect(java.util.stream.Collectors.joining(", "))));
        veterinarios.getItems().setAll(datos.veterinarios());
        veterinarios.setPrefHeight(200);
        TableView<Opcion<Servicio>> servicios = tabla("catalogo-servicios");
        servicios.getColumns().add(columna("Servicio", Opcion::descripcion));
        servicios.getColumns().add(columna("Duración", o -> o.valor() instanceof Guarderia
                ? "Personalizada por estadía" : o.valor().getDuracionMinutos() + " min"));
        servicios.getColumns().add(columna("Precio vigente", o -> dinero(o.valor().calcularImporte())));
        servicios.getColumns().add(columna("Requiere veterinario", o -> o.valor().requiereVeterinario() ? "Sí" : "No"));
        servicios.getItems().setAll(datos.servicios());
        servicios.setPrefHeight(240);
        TableView<Opcion<Vacuna>> vacunas = tabla("catalogo-vacunas");
        vacunas.getColumns().add(columna("Vacuna", o -> o.valor().getNombreComercial()));
        vacunas.getColumns().add(columna("Enfermedad que previene", o -> o.valor().getEnfermedadQuePreviene()));
        vacunas.getColumns().add(columna("Periodicidad", o -> o.valor().getPeriodicidadMeses() + " meses"));
        vacunas.getItems().setAll(datos.vacunas());
        vacunas.setPrefHeight(200);
        return pagina("Catálogos", "Consultá los profesionales, servicios y vacunas disponibles.",
                tarjeta(etiqueta("Veterinarios", "section-title"), veterinarios),
                tarjeta(etiqueta("Servicios", "section-title"), servicios,
                        etiqueta("Cada turno conserva el precio y la duración utilizados al reservar.", "muted")),
                tarjeta(etiqueta("Vacunas", "section-title"), vacunas));
    }

    public void cerrar() {
        trabajador.shutdownNow();
        if (contexto != null) contexto.close();
    }
}
