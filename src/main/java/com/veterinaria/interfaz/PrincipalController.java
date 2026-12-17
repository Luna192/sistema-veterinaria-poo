package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.aplicacion.RegistroTurnos;
import com.veterinaria.modelo.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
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
    @FXML private ToggleButton navVacunaciones;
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
    private int diasAlerta = 30;
    private enum Seccion { INICIO, CLIENTES, TURNOS, HISTORIAL, VACUNACIONES, CATALOGOS }

    public void configurar(ContextoInterfaz contexto) {
        this.contexto = contexto;
        raiz.disableProperty().bind(ocupado);
        progreso.visibleProperty().bind(ocupado);
        progreso.managedProperty().bind(ocupado);
        ToggleGroup navegacion = new ToggleGroup();
        for (ToggleButton boton : java.util.List.of(navInicio, navClientes,
                navTurnos, navHistorial, navVacunaciones, navCatalogos)) {
            boton.setToggleGroup(navegacion);
        }
        mostrarEstadoInicio("Cargando la información de la veterinaria…", false);
        recargar("Información actualizada.");
    }

    public ContextoInterfaz contexto() { return contexto; }
    public DatosInterfaz datos() { return datos; }
    public Window ventana() { return raiz.getScene().getWindow(); }
    public boolean estaOcupado() { return ocupado.get(); }
    public String fichaElegida() { return fichaElegida; }
    public void recordarFicha(String ficha) { fichaElegida = ficha; }
    public int diasAlerta() { return diasAlerta; }

    public void cambiarDiasAlerta(int dias) {
        diasAlerta = dias;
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
            fechaActual.setText("Hoy: " + LocalDate.now().format(FECHA));
            mostrarSeccion();
            estado.setText(mensaje);
        }, error -> {
            if (datos == null) {
                mostrarEstadoInicio("No se pudo cargar la información.\n" + mensajeError(error), true);
            } else {
                mostrarError(error);
            }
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
    @FXML public void irVacunaciones() { seccion = Seccion.VACUNACIONES; mostrarSeccion(); }
    @FXML public void irCatalogos() { seccion = Seccion.CATALOGOS; mostrarSeccion(); }

    public void abrirHistorial(FichaMascota ficha, boolean vacunas) {
        fichaElegida = ficha.mascota().getNumeroFicha();
        if (vacunas) irVacunaciones();
        else irHistorial();
    }

    private void mostrarSeccion() {
        if (datos == null) return;
        Node vista = switch (seccion) {
            case INICIO -> inicio();
            case CLIENTES -> new ClientesController(this).vista();
            case TURNOS -> new TurnosController(this).vista();
            case HISTORIAL -> new HistorialController(this).vista();
            case VACUNACIONES -> new VacunacionesController(this).vista();
            case CATALOGOS -> configuracion();
        };
        contenido.getChildren().setAll(desplazable(vista));
        switch (seccion) {
            case INICIO -> navInicio.setSelected(true);
            case CLIENTES -> navClientes.setSelected(true);
            case TURNOS -> navTurnos.setSelected(true);
            case HISTORIAL -> navHistorial.setSelected(true);
            case VACUNACIONES -> navVacunaciones.setSelected(true);
            case CATALOGOS -> navCatalogos.setSelected(true);
        }
    }

    private VBox indicador(String nombre, String valor, String detalle) {
        VBox caja = tarjeta(etiqueta(nombre, "muted"), etiqueta(valor, "stat-value"),
                etiqueta(detalle, "stat-detail"));
        caja.getStyleClass().add("dashboard-metric");
        return caja;
    }

    private Node inicio() {
        LocalDate hoy = LocalDate.now();
        long turnosHoy = datos.turnos().stream().map(Opcion::valor)
                .filter(t -> t.getFechaHoraInicio().toLocalDate().equals(hoy))
                .filter(t -> t.getEstado() != EstadoTurno.CANCELADO).count();
        long activas = datos.mascotas().stream().filter(f -> f.mascota().estaActiva()).count();
        TilePane resumen = new TilePane();
        resumen.setId("inicio-resumen");
        resumen.getStyleClass().add("dashboard-metrics");
        resumen.setHgap(12);
        resumen.setVgap(12);
        resumen.setPrefTileWidth(224);
        resumen.setPrefTileHeight(118);
        resumen.setTileAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox indicadorAlertas = indicador("Alertas de vacunación", Integer.toString(datos.alertas().size()),
                "Vencidas o próximas en " + diasAlerta + " días");
        if (!datos.alertas().isEmpty()) {
            ((Label) indicadorAlertas.getChildren().get(1)).getStyleClass().add("stat-warning");
        }
        resumen.getChildren().setAll(
                indicador("Turnos de hoy", Long.toString(turnosHoy), "Excepto los cancelados"),
                indicador("Clientes registrados", Integer.toString(datos.clientes().size()),
                        "Propietarios en el sistema"),
                indicador("Mascotas activas", Long.toString(activas), "Fichas disponibles para atención"),
                indicadorAlertas);

        FlowPane acciones = new FlowPane();
        acciones.setHgap(12);
        acciones.setVgap(12);
        acciones.getChildren().setAll(
                accionInicio("Registrar cliente", "Dar de alta un propietario",
                        "inicio-cliente", () -> new ClientesController(this).nuevoCliente()),
                accionInicio("Agregar mascota", "Crear una ficha clínica",
                        "inicio-mascota", () -> new ClientesController(this).nuevaMascota()),
                accionInicio("Nuevo turno", "Agendar una atención",
                        "inicio-turno", () -> new TurnosController(this).nuevoTurno()));

        TableView<Opcion<Turno>> agenda = tabla("agenda-inicio");
        agenda.getColumns().add(columna("Fecha y hora", o -> o.valor().getFechaHoraInicio().format(FECHA_HORA)));
        agenda.getColumns().add(columna("Mascota", o -> o.valor().getMascota().getNombre()));
        agenda.getColumns().add(columna("Servicios", o -> TurnosController.servicios(o.valor())));
        agenda.getColumns().add(columna("Veterinario", o -> o.valor().getVeterinario()
                .map(v -> v.getNombre() + " " + v.getApellido()).orElse("Sin asignar")));
        TableColumn<Opcion<Turno>, String> estadoTurno = columna("Estado",
                o -> o.valor().getEstado().toString());
        estadoTurno.setCellFactory(columna -> new TableCell<>() {
            private final Label insignia = new Label();

            {
                insignia.getStyleClass().add("status-badge");
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setAlignment(javafx.geometry.Pos.CENTER);
            }

            @Override
            protected void updateItem(String valor, boolean vacia) {
                super.updateItem(valor, vacia);
                if (vacia || valor == null) {
                    setGraphic(null);
                    return;
                }
                insignia.setText(valor);
                insignia.getStyleClass().removeAll("status-pending", "status-confirmed");
                insignia.getStyleClass().add(valor.equals(EstadoTurno.PENDIENTE.toString())
                        ? "status-pending" : "status-confirmed");
                setGraphic(insignia);
            }
        });
        agenda.getColumns().add(estadoTurno);
        agenda.setPlaceholder(etiqueta("No hay próximos turnos.", "dashboard-empty"));
        LocalDateTime ahoraAgenda = LocalDateTime.now();
        agenda.getItems().setAll(datos.turnos().stream()
                .filter(o -> o.valor().getEstado() != EstadoTurno.CANCELADO)
                .filter(o -> !o.valor().getFechaHoraInicio().isBefore(ahoraAgenda))
                .sorted(Comparator.comparing(o -> o.valor().getFechaHoraInicio()))
                .limit(8).toList());
        agenda.setPrefHeight(330);

        Label cantidadAlertas = etiqueta(Integer.toString(datos.alertas().size()), "dashboard-count");
        HBox encabezadoAlertas = fila(etiqueta("Alertas y recordatorios", "section-title"),
                new Region(), cantidadAlertas);
        HBox.setHgrow(encabezadoAlertas.getChildren().get(1), Priority.ALWAYS);
        VBox alertas = tarjeta(encabezadoAlertas);
        alertas.getStyleClass().add("dashboard-alerts");
        for (AplicacionVacuna aplicacion : datos.alertas().stream().limit(5).toList()) {
            boolean vencida = !hoy.isBefore(aplicacion.getFechaProximaDosis());
            String detalle = aplicacion.getVacuna().getNombreComercial() + " · "
                    + aplicacion.getFechaProximaDosis().format(FECHA) + " · Ficha "
                    + aplicacion.getMascota().getNumeroFicha();
            VBox alerta = new VBox(4,
                    etiqueta((vencida ? "Vacuna vencida · " : "Próxima a vencer · ")
                            + aplicacion.getMascota().getNombre(), "dashboard-alert-title"),
                    etiqueta(detalle, "dashboard-alert-detail"));
            alerta.getStyleClass().add(vencida ? "alert-danger" : "alert-warning");
            alertas.getChildren().add(alerta);
        }
        if (datos.alertas().isEmpty()) {
            Label sinAlertas = etiqueta("No hay vacunas vencidas ni próximas a vencer.",
                    "dashboard-empty");
            sinAlertas.setId("inicio-sin-alertas");
            alertas.getChildren().add(sinAlertas);
        } else if (datos.alertas().size() > 5) {
            alertas.getChildren().add(etiqueta("Se muestran 5 de " + datos.alertas().size()
                    + " alertas.", "muted"));
        }
        datos.servicios().stream().map(Opcion::valor).filter(Guarderia.class::isInstance)
                .map(Guarderia.class::cast).findFirst().ifPresent(guarderia -> {
                    LocalDateTime ahora = LocalDateTime.now();
                    int ocupacion = new RegistroTurnos(datos.turnos().stream().map(Opcion::valor).toList())
                            .calcularOcupacionMaxima(guarderia, ahora, ahora.plusNanos(1));
                    alertas.getChildren().add(etiqueta("Guardería ahora: " + ocupacion
                            + " de 10 lugares ocupados.", "alert-info"));
                });
        Button vacunaciones = boton("Revisar vacunaciones", "inicio-vacunaciones", this::irVacunaciones);
        alertas.getChildren().add(vacunaciones);

        GridPane actividad = new GridPane();
        actividad.setHgap(16);
        ColumnConstraints agendaColumna = new ColumnConstraints();
        agendaColumna.setPercentWidth(66);
        agendaColumna.setHgrow(Priority.ALWAYS);
        ColumnConstraints alertasColumna = new ColumnConstraints();
        alertasColumna.setPercentWidth(34);
        alertasColumna.setHgrow(Priority.ALWAYS);
        actividad.getColumnConstraints().addAll(agendaColumna, alertasColumna);

        VBox tarjetaAgenda = tarjeta(
                fila(etiqueta("Próximos turnos", "section-title"),
                        boton("Ver agenda", "ver-agenda", this::irTurnos)),
                etiqueta("Próximas atenciones no canceladas, ordenadas por horario.",
                        "dashboard-section-detail"),
                agenda);
        tarjetaAgenda.getStyleClass().add("dashboard-schedule");
        GridPane.setHgrow(tarjetaAgenda, Priority.ALWAYS);
        GridPane.setValignment(tarjetaAgenda, javafx.geometry.VPos.TOP);
        actividad.add(tarjetaAgenda, 0, 0);
        GridPane.setHgrow(alertas, Priority.ALWAYS);
        GridPane.setValignment(alertas, javafx.geometry.VPos.TOP);
        actividad.add(alertas, 1, 0);
        actividad.widthProperty().addListener((observable, anterior, ancho) -> {
            if (ancho.doubleValue() < 820) {
                GridPane.setConstraints(alertas, 0, 1, 2, 1);
            } else {
                GridPane.setConstraints(alertas, 1, 0);
            }
        });

        return pagina("Inicio", "Resumen operativo de la clínica para hoy, "
                        + hoy.format(FECHA) + ".", resumen, acciones, actividad);
    }

    private Button accionInicio(String titulo, String detalle, String id, Runnable accion) {
        Button boton = boton("", id, accion);
        boton.setGraphic(new VBox(4, etiqueta(titulo, "dashboard-action-title"),
                etiqueta(detalle, "dashboard-action-detail")));
        boton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        boton.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        boton.setPrefWidth(300);
        boton.setMinHeight(60);
        boton.setPrefHeight(60);
        boton.setMaxWidth(Double.MAX_VALUE);
        boton.getStyleClass().add("dashboard-action");
        return boton;
    }

    private void mostrarEstadoInicio(String mensaje, boolean permitirReintento) {
        VBox contenidoInicio = new VBox(18, etiqueta("Inicio", "page-title"),
                etiqueta("Resumen operativo de la clínica.", "muted"),
                tarjeta(etiqueta(mensaje, permitirReintento ? "error-message" : "muted")));
        contenidoInicio.getStyleClass().add("page");
        if (permitirReintento) {
            ((VBox) contenidoInicio.getChildren().get(2)).getChildren()
                    .add(primario("Intentar de nuevo", "reintentar-inicio",
                            () -> recargar("Información actualizada.")));
        }
        contenido.getChildren().setAll(desplazable(contenidoInicio));
    }

    private Node configuracion() {
        TableView<Opcion<Veterinario>> veterinarios = tabla("catalogo-veterinarios");
        veterinarios.getColumns().add(columna("Veterinario", o ->
                o.valor().getNombre() + " " + o.valor().getApellido()));
        veterinarios.getColumns().add(columna("Matrícula",
                o -> o.valor().getMatricula()));
        veterinarios.getColumns().add(columna("Especialidades", o -> {
            java.util.Set<Especialidad> especialidades = o.valor().getEspecialidades();
            return especialidades.isEmpty() ? "Sin especialidades registradas"
                    : especialidades.stream().map(Enum::toString).sorted()
                            .collect(java.util.stream.Collectors.joining(", "));
        }));
        javafx.collections.transformation.FilteredList<Opcion<Veterinario>> veterinariosFiltrados =
                new javafx.collections.transformation.FilteredList<>(
                        javafx.collections.FXCollections.observableArrayList(datos.veterinarios()));
        mostrarFiltrados(veterinarios, veterinariosFiltrados);
        TextField buscarVeterinario = texto("buscar-veterinarios", "");
        buscarVeterinario.setPromptText("Nombre, matrícula o especialidad…");
        Runnable filtrarVeterinarios = () -> {
            String consulta = normalizar(buscarVeterinario.getText());
            veterinariosFiltrados.setPredicate(opcion -> normalizar(
                    opcion.valor().getNombre() + " " + opcion.valor().getApellido() + " "
                            + opcion.valor().getMatricula() + " "
                            + opcion.valor().getEspecialidades()).contains(consulta));
            veterinarios.setPlaceholder(etiqueta(datos.veterinarios().isEmpty()
                            ? "Todavía no hay veterinarios registrados."
                            : "No hay veterinarios que coincidan con la búsqueda.",
                    "catalog-empty"));
        };
        buscarVeterinario.textProperty().addListener((o, anterior, nuevo) ->
                filtrarVeterinarios.run());
        filtrarVeterinarios.run();
        veterinarios.setPrefHeight(230);

        TableView<Opcion<Servicio>> servicios = tabla("catalogo-servicios");
        servicios.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        TableColumn<Opcion<Servicio>, String> nombreServicio =
                columna("Servicio", o -> o.valor().getNombre());
        nombreServicio.setMinWidth(150);
        nombreServicio.setPrefWidth(260);
        servicios.getColumns().add(nombreServicio);
        TableColumn<Opcion<Servicio>, String> duracion = columnaCatalogoAlineada(
                "Duración base", o -> o.valor().getDuracionMinutos() + " min",
                javafx.geometry.Pos.CENTER_RIGHT, 120, 150);
        servicios.getColumns().add(duracion);
        TableColumn<Opcion<Servicio>, String> precio = columnaCatalogoAlineada(
                "Precio vigente", o -> dinero(o.valor().calcularImporte()),
                javafx.geometry.Pos.CENTER_RIGHT, 135, 165);
        servicios.getColumns().add(precio);
        TableColumn<Opcion<Servicio>, String> requiereVeterinario =
                columnaCatalogoAlineada("Requiere veterinario",
                        o -> o.valor().requiereVeterinario() ? "Sí" : "No",
                        javafx.geometry.Pos.CENTER, 155, 190);
        servicios.getColumns().add(requiereVeterinario);
        TableColumn<Opcion<Servicio>, Opcion<Servicio>> acciones =
                new TableColumn<>("Acciones");
        acciones.setMinWidth(72);
        acciones.setPrefWidth(84);
        acciones.setSortable(false);
        acciones.setCellValueFactory(c ->
                new SimpleObjectProperty<>(c.getValue()));
        acciones.setCellFactory(columna -> new TableCell<>() {
            private final Button editar = botonEditarPrecio(() -> {
                if (getTableRow() != null && getTableRow().getItem() != null) {
                    editarPrecioServicio(getTableRow().getItem());
                }
            });

            {
                setAlignment(javafx.geometry.Pos.CENTER);
            }

            @Override
            protected void updateItem(Opcion<Servicio> opcion, boolean vacia) {
                super.updateItem(opcion, vacia);
                setGraphic(vacia || opcion == null ? null : editar);
            }
        });
        servicios.getColumns().add(acciones);
        javafx.collections.transformation.FilteredList<Opcion<Servicio>> serviciosFiltrados =
                new javafx.collections.transformation.FilteredList<>(
                        javafx.collections.FXCollections.observableArrayList(datos.servicios()));
        mostrarFiltrados(servicios, serviciosFiltrados);
        TextField buscarServicio = texto("buscar-servicios", "");
        buscarServicio.setPromptText("Buscar servicio…");
        Runnable filtrarServicios = () -> {
            String consulta = normalizar(buscarServicio.getText());
            serviciosFiltrados.setPredicate(opcion ->
                    normalizar(opcion.valor().getNombre()).contains(consulta));
            servicios.setPlaceholder(etiqueta(datos.servicios().isEmpty()
                            ? "Todavía no hay servicios registrados."
                            : "No hay servicios que coincidan con la búsqueda.",
                    "catalog-empty"));
        };
        buscarServicio.textProperty().addListener((o, anterior, nuevo) ->
                filtrarServicios.run());
        filtrarServicios.run();
        servicios.setPrefHeight(250);

        TableView<Opcion<Vacuna>> vacunas = tabla("catalogo-vacunas");
        vacunas.getColumns().add(columna("Vacuna", o -> o.valor().getNombreComercial()));
        vacunas.getColumns().add(columna("Enfermedad que previene", o -> o.valor().getEnfermedadQuePreviene()));
        TableColumn<Opcion<Vacuna>, String> periodicidad = columna("Periodicidad",
                o -> o.valor().getPeriodicidadMeses() + " meses");
        periodicidad.setStyle("-fx-alignment: CENTER-RIGHT;");
        vacunas.getColumns().add(periodicidad);
        javafx.collections.transformation.FilteredList<Opcion<Vacuna>> vacunasFiltradas =
                new javafx.collections.transformation.FilteredList<>(
                        javafx.collections.FXCollections.observableArrayList(datos.vacunas()));
        mostrarFiltrados(vacunas, vacunasFiltradas);
        TextField buscarVacuna = texto("buscar-vacunas", "");
        buscarVacuna.setPromptText("Nombre o enfermedad…");
        Runnable filtrarVacunas = () -> {
            String consulta = normalizar(buscarVacuna.getText());
            vacunasFiltradas.setPredicate(opcion -> normalizar(
                    opcion.valor().getNombreComercial() + " "
                            + opcion.valor().getEnfermedadQuePreviene()).contains(consulta));
            vacunas.setPlaceholder(etiqueta(datos.vacunas().isEmpty()
                            ? "Todavía no hay vacunas registradas."
                            : "No hay vacunas que coincidan con la búsqueda.",
                    "catalog-empty"));
        };
        buscarVacuna.textProperty().addListener((o, anterior, nuevo) ->
                filtrarVacunas.run());
        filtrarVacunas.run();
        vacunas.setPrefHeight(230);

        TilePane indicadores = new TilePane();
        indicadores.setId("configuracion-resumen");
        indicadores.setPrefColumns(3);
        indicadores.setPrefTileWidth(220);
        indicadores.setPrefTileHeight(100);
        indicadores.setHgap(12);
        indicadores.setVgap(12);
        indicadores.getStyleClass().add("dashboard-metrics");
        VBox.setMargin(indicadores, new Insets(16, 0, 16, 0));
        VBox indicadorVeterinarios = indicador("Veterinarios",
                Integer.toString(datos.veterinarios().size()), "Profesionales registrados");
        ((Label) indicadorVeterinarios.getChildren().get(1))
                .setId("configuracion-cantidad-veterinarios");
        VBox indicadorServicios = indicador("Servicios",
                Integer.toString(datos.servicios().size()), "Servicios disponibles");
        ((Label) indicadorServicios.getChildren().get(1))
                .setId("configuracion-cantidad-servicios");
        VBox indicadorVacunas = indicador("Vacunas",
                Integer.toString(datos.vacunas().size()), "Vacunas en el catálogo");
        ((Label) indicadorVacunas.getChildren().get(1))
                .setId("configuracion-cantidad-vacunas");
        indicadores.getChildren().setAll(
                indicadorVeterinarios, indicadorServicios, indicadorVacunas);

        Spinner<Integer> dias = new Spinner<>(1, 365, diasAlerta);
        dias.setId("dias-alerta-vacunas");
        permitirEdicionEntera(dias);
        Button aplicarDias = boton("Aplicar", "aplicar-dias-alerta",
                () -> cambiarDiasAlerta(dias.getValue()));
        aplicarDias.getStyleClass().add("primary");
        FlowPane plazoAlertas = filaFlexible(
                etiqueta("Avisar antes de vencer", "field-label"),
                dias, etiqueta("días", "muted"), aplicarDias);

        return pagina("Configuración",
                "Consulta de profesionales y catálogos utilizados por la clínica.",
                indicadores,
                tarjeta(etiqueta("Alertas de vacunación", "section-title"),
                        etiqueta("Definí con cuánta anticipación se muestran las dosis próximas a vencer.",
                                "muted"),
                        plazoAlertas),
                tarjetaCatalogo(encabezadoCatalogo("Veterinarios", buscarVeterinario),
                        veterinarios),
                tarjetaCatalogo(encabezadoCatalogo("Servicios", buscarServicio),
                        servicios,
                        etiqueta("Se muestran los valores base del catálogo. La duración de Guardería "
                                + "se define para cada estadía al crear un turno.", "muted")),
                tarjetaCatalogo(encabezadoCatalogo("Vacunas", buscarVacuna),
                        vacunas),
                etiqueta("Esta sección es de consulta; no permite modificar los catálogos.",
                        "muted"));
    }

    private HBox encabezadoCatalogo(String titulo, TextField buscar) {
        Region espacio = new Region();
        HBox encabezado = fila(etiqueta(titulo, "section-title"), espacio, buscar);
        HBox.setHgrow(espacio, Priority.ALWAYS);
        HBox.setHgrow(buscar, Priority.ALWAYS);
        buscar.setMaxWidth(360);
        return encabezado;
    }

    private static VBox tarjetaCatalogo(Node... contenido) {
        VBox tarjeta = tarjeta(contenido);
        tarjeta.getStyleClass().add("catalog-card");
        return tarjeta;
    }

    private static <T> TableColumn<T, String> columnaCatalogoAlineada(
            String titulo, java.util.function.Function<T, String> valor,
            javafx.geometry.Pos alineacion, double anchoMinimo, double anchoPreferido) {
        TableColumn<T, String> columna = columna(titulo, valor);
        columna.setMinWidth(anchoMinimo);
        columna.setPrefWidth(anchoPreferido);
        columna.setStyle("-fx-alignment: " + alineacion.name().replace('_', '-') + ";");
        Label encabezado = new Label(titulo);
        encabezado.setMaxWidth(Double.MAX_VALUE);
        encabezado.setAlignment(alineacion);
        encabezado.getStyleClass().add(alineacion == javafx.geometry.Pos.CENTER
                ? "table-header-center" : "table-header-right");
        columna.setText("");
        columna.setGraphic(encabezado);
        return columna;
    }

    private Button botonEditarPrecio(Runnable accion) {
        Button boton = boton("", "editar-precio-servicio", accion);
        boton.setAccessibleText("Editar precio");
        boton.setTooltip(new Tooltip("Editar precio"));
        boton.setFocusTraversable(true);
        boton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        boton.getStyleClass().add("table-action-button");
        SVGPath icono = new SVGPath();
        icono.setContent("M4 16.5V20h3.5L19.8 7.7l-3.5-3.5L4 16.5Z "
                + "M14.8 5.7l3.5 3.5");
        icono.setScaleX(0.72);
        icono.setScaleY(0.72);
        icono.getStyleClass().add("table-action-icon");
        boton.setGraphic(icono);
        return boton;
    }

    private void editarPrecioServicio(Opcion<Servicio> opcion) {
        Servicio servicio = opcion.valor();
        Formulario formulario = new Formulario(this, "Editar precio del servicio",
                "Servicio: " + servicio.getNombre());
        Label precioActual = etiqueta(dinero(servicio.calcularImporte()), "muted");
        precioActual.setId("servicio-precio-actual");
        TextField nuevoPrecio = texto(
                "servicio-precio-nuevo", servicio.calcularImporte().toPlainString());
        nuevoPrecio.setPromptText("Ej.: 25000,50");
        formulario.campo("Precio actual", precioActual);
        formulario.campo("Nuevo precio", nuevoPrecio);
        formulario.alGuardar(() -> {
            BigDecimal precio = leerPrecio(nuevoPrecio.getText());
            formulario.ejecutar(this, () -> {
                contexto.catalogos().actualizarPrecio(opcion.id(), precio);
                return null;
            }, "Precio del servicio actualizado.");
        });
        formulario.mostrar();
    }

    private static BigDecimal leerPrecio(String texto) {
        String valor = texto == null ? "" : texto.strip();
        if (!valor.matches("-?[0-9]+(?:[.,][0-9]+)?")) {
            throw new DatosInvalidosException(
                    "Ingresá un importe válido usando números y, opcionalmente, decimales.");
        }
        return new BigDecimal(valor.replace(',', '.'));
    }

    public void cerrar() {
        trabajador.shutdownNow();
        if (contexto != null) contexto.close();
    }
}
