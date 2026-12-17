package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.*;
import com.veterinaria.modelo.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.Modality;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.StringConverter;
import static com.veterinaria.interfaz.Componentes.*;

public final class TurnosController {
    private final PrincipalController principal;
    public TurnosController(PrincipalController principal) { this.principal = principal; }

    public Node vista() {
        TableView<Opcion<Turno>> tabla = tabla("tabla-turnos");
        tabla.getColumns().add(columna("Fecha y hora", o -> o.valor().getFechaHoraInicio()
                .format(FECHA) + " · " + o.valor().getFechaHoraInicio().format(
                        java.time.format.DateTimeFormatter.ofPattern("HH:mm")) + " hs · "
                + duracionLegible(o.valor().calcularDuracionTotal())));
        tabla.getColumns().add(columna("Paciente / ficha", o -> o.valor().getMascota().getNombre()
                + " · " + o.valor().getMascota().getNumeroFicha()));
        tabla.getColumns().add(columna("Propietario", o -> propietario(o.valor())));
        tabla.getColumns().add(columna("Servicios", o -> servicios(o.valor())));
        tabla.getColumns().add(columna("Veterinario", o -> veterinario(o.valor())));
        TableColumn<Opcion<Turno>, String> total =
                columna("Total fijo", o -> dinero(o.valor().calcularImporte()));
        total.setStyle("-fx-alignment: CENTER-RIGHT;");
        tabla.getColumns().add(total);
        TableColumn<Opcion<Turno>, String> columnaEstado =
                columna("Estado", o -> o.valor().getEstado().name());
        columnaEstado.setCellFactory(columna -> new TableCell<>() {
            private final Label insignia = new Label();

            {
                insignia.getStyleClass().add("turno-status-badge");
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(String valor, boolean vacia) {
                super.updateItem(valor, vacia);
                if (vacia || valor == null) {
                    setGraphic(null);
                    return;
                }
                insignia.setText(capitalizarEstado(valor));
                insignia.getStyleClass().removeAll(
                        "turno-pending", "turno-confirmed", "turno-attended", "turno-cancelled");
                insignia.getStyleClass().add(switch (valor) {
                    case "PENDIENTE" -> "turno-pending";
                    case "CONFIRMADO" -> "turno-confirmed";
                    case "ATENDIDO" -> "turno-attended";
                    case "CANCELADO" -> "turno-cancelled";
                    default -> throw new IllegalStateException("Estado de turno desconocido: " + valor);
                });
                setGraphic(insignia);
            }
        });
        tabla.getColumns().add(columnaEstado);

        TableColumn<Opcion<Turno>, Opcion<Turno>> acciones =
                new TableColumn<>("Acciones");
        acciones.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        acciones.setMinWidth(72);
        acciones.setPrefWidth(76);
        acciones.setSortable(false);
        acciones.setCellFactory(columna -> new TableCell<>() {
            private final Button detalle = botonIcono("detalle-turno", "Ver detalle",
                    "M2 12C4.2 7.8 7.5 5.5 12 5.5S19.8 7.8 22 12c-2.2 4.2-5.5 6.5-10 6.5S4.2 16.2 2 12Z M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9Z",
                    null, () -> ejecutarEnFila(TurnosController.this::verDetalle));
            private void ejecutarEnFila(java.util.function.Consumer<Opcion<Turno>> accion) {
                TableRow<Opcion<Turno>> fila = getTableRow();
                if (fila != null && fila.getItem() != null) accion.accept(fila.getItem());
            }

            @Override
            protected void updateItem(Opcion<Turno> opcion, boolean vacia) {
                super.updateItem(opcion, vacia);
                if (vacia || opcion == null) {
                    setGraphic(null);
                    return;
                }
                detalle.setAccessibleText("Ver detalle del turno de "
                        + opcion.valor().getMascota().getNombre());
                setAlignment(Pos.CENTER);
                setGraphic(detalle);
            }
        });
        tabla.getColumns().add(acciones);
        tabla.setPrefHeight(420);

        FilteredList<Opcion<Turno>> filtrados = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().turnos()));
        mostrarFiltrados(tabla, filtrados);
        TextField buscar = texto("buscar-turnos", "");
        buscar.setPromptText("Buscar por mascota, ficha o propietario…");
        buscar.setPrefWidth(300);
        buscar.setMaxWidth(360);
        ComboBox<String> estado = combo("filtro-estado-turnos", List.of("Todos los estados",
                "PENDIENTE", "CONFIRMADO", "ATENDIDO", "CANCELADO"));
        estado.setValue("Todos los estados");
        estado.setPrefWidth(180);
        Opcion<Veterinario> todos = new Opcion<>(null, "Todos los veterinarios", null);
        ComboBox<Opcion<Veterinario>> veterinario = combo("filtro-veterinario-turnos", principal.datos().veterinarios());
        veterinario.getItems().add(0, todos);
        veterinario.setValue(todos);
        veterinario.setPrefWidth(190);
        DatePicker fecha = new DatePicker();
        fecha.setId("filtro-fecha-turnos");
        fecha.setPromptText("Todas las fechas");
        fecha.setPrefWidth(165);
        Runnable filtrar = () -> {
            String consulta = normalizar(buscar.getText());
            String estadoElegido = estado.getValue();
            Opcion<Veterinario> veterinarioElegido = veterinario.getValue();
            LocalDate fechaElegida = fecha.getValue();
            filtrados.setPredicate(opcion -> {
            Turno turno = opcion.valor();
                String campos = turno.getMascota().getNombre() + " "
                        + turno.getMascota().getNumeroFicha() + " " + propietario(turno) + " "
                        + servicios(turno) + " " + veterinario(turno);
                return normalizar(campos).contains(consulta)
                        && ("Todos los estados".equals(estadoElegido)
                                || turno.getEstado().name().equals(estadoElegido))
                        && (veterinarioElegido == null || veterinarioElegido.id() == null
                                || turno.getVeterinario().map(v -> principal.contexto().id(v)
                                        .equals(veterinarioElegido.id())).orElse(false))
                        && (fechaElegida == null
                                || turno.getFechaHoraInicio().toLocalDate().equals(fechaElegida));
            });
            tabla.setPlaceholder(etiqueta(principal.datos().turnos().isEmpty()
                            ? "Todavía no hay turnos registrados."
                            : "No hay turnos que coincidan con los filtros.",
                    "turnos-empty"));
        };
        buscar.textProperty().addListener((o, a, b) -> filtrar.run());
        estado.valueProperty().addListener((o, a, b) -> filtrar.run());
        veterinario.valueProperty().addListener((o, a, b) -> filtrar.run());
        fecha.valueProperty().addListener((o, a, b) -> filtrar.run());
        filtrar.run();

        long pendientes = contar(EstadoTurno.PENDIENTE);
        long confirmados = contar(EstadoTurno.CONFIRMADO);
        long atendidos = contar(EstadoTurno.ATENDIDO);
        TilePane indicadores = new TilePane();
        indicadores.setId("turnos-resumen");
        indicadores.setPrefColumns(4);
        indicadores.setHgap(12);
        indicadores.setVgap(12);
        indicadores.getStyleClass().add("turnos-metrics");
        indicadores.getChildren().setAll(
                indicador("Turnos registrados", principal.datos().turnos().size()),
                indicador("Pendientes", pendientes),
                indicador("Confirmados", confirmados),
                indicador("Atendidos", atendidos));

        TextField buscarFiltro = buscar;
        DatePicker fechaFiltro = fecha;
        HBox filtrosFecha = fila(fecha,
                boton("Limpiar fecha", "limpiar-fecha", () -> fechaFiltro.setValue(null)));
        FlowPane filtros = filaFlexible(buscarFiltro, veterinario, estado, filtrosFecha);
        filtros.setId("filtros-turnos");

        Node vista = pagina("Turnos",
                "Gestioná la agenda clínica, los servicios secuenciales y la disponibilidad de Guardería.",
                fila(primario("Nuevo turno", "nuevo-turno", this::nuevoTurno)),
                indicadores,
                tarjeta(etiqueta("Buscar y filtrar", "section-title"), filtros),
                tarjeta(tabla),
                etiqueta("La disponibilidad y las reglas del turno se validan al registrarlo. "
                        + "Los turnos atendidos y cancelados conservan sus datos.", "muted"));
        Timeline reloj = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1),
                evento -> tabla.refresh()));
        reloj.setCycleCount(Timeline.INDEFINITE);
        Runnable actualizarReloj = () -> {
            Scene escena = vista.getScene();
            Window ventana = escena == null ? null : escena.getWindow();
            if (ventana != null && ventana.isShowing()) {
                if (reloj.getStatus() != Timeline.Status.RUNNING) reloj.play();
            } else {
                reloj.stop();
            }
        };
        ChangeListener<Boolean> cambioVisibilidad = (observable, anterior, visible) ->
                actualizarReloj.run();
        ChangeListener<Window> cambioVentana = (observable, anterior, actual) -> {
            if (anterior != null) anterior.showingProperty().removeListener(cambioVisibilidad);
            if (actual != null) actual.showingProperty().addListener(cambioVisibilidad);
            actualizarReloj.run();
        };
        ChangeListener<Scene> cambioEscena = (observable, anterior, actual) -> {
            reloj.stop();
            if (anterior != null) anterior.windowProperty().removeListener(cambioVentana);
            if (actual != null) {
                actual.windowProperty().addListener(cambioVentana);
                cambioVentana.changed(null, null, actual.getWindow());
            }
        };
        vista.sceneProperty().addListener(cambioEscena);
        cambioEscena.changed(null, null, vista.getScene());
        return vista;
    }

    public void nuevoTurno() {
        List<FichaMascota> activas = principal.datos().mascotas().stream().filter(f -> f.mascota().estaActiva()).toList();
        if (activas.isEmpty()) {
            principal.irClientes();
            principal.avisar("Registrá una mascota activa antes de crear un turno.");
            return;
        }
        Formulario formulario = new Formulario(principal, "Nuevo turno",
                "Los servicios se realizan en el orden indicado. Para guardería elegí la hora de retiro; la estadía se calcula automáticamente.");
        ComboBox<FichaMascota> mascota = combo("turno-mascota", activas);
        ComboBox<Opcion<Veterinario>> veterinario = combo("turno-veterinario", principal.datos().veterinarios());
        veterinario.setDisable(true);
        DatePicker fecha = new DatePicker(LocalDate.now().plusDays(1));
        fecha.setId("turno-fecha");
        fecha.setPromptText("dd/mm/aaaa");
        Spinner<Integer> hora = new Spinner<>(0, 23, 9);
        hora.setId("turno-hora-horas");
        hora.setPrefWidth(100);
        hora.setAccessibleText("Hora de inicio, horas");
        hora.getValueFactory().setConverter(conversorDosDigitos());
        permitirEdicionEntera(hora);
        Spinner<Integer> minutoHora = new Spinner<>(0, 59, 0);
        minutoHora.setId("turno-hora-minutos");
        minutoHora.setPrefWidth(100);
        minutoHora.setAccessibleText("Hora de inicio, minutos");
        minutoHora.getValueFactory().setConverter(conversorDosDigitos());
        permitirEdicionEntera(minutoHora);
        HBox selectorHora = fila(hora, etiqueta(":", "muted"), minutoHora);
        selectorHora.setId("turno-hora");
        ComboBox<Opcion<Servicio>> servicio = combo("turno-servicio", principal.datos().servicios());
        TextField observaciones = texto("turno-observaciones", "");
        observaciones.setPromptText("Indicaciones opcionales para este servicio…");
        Spinner<Integer> retiroHora = new Spinner<>(8, 21, 13);
        retiroHora.setId("turno-retiro-guarderia-horas");
        retiroHora.setEditable(false);
        retiroHora.setPrefWidth(100);
        retiroHora.setAccessibleText("Retiro de guardería, horas");
        retiroHora.getValueFactory().setConverter(conversorDosDigitos());
        Spinner<Integer> retiroMinuto = new Spinner<>(0, 59, 0);
        retiroMinuto.setId("turno-retiro-guarderia-minutos");
        retiroMinuto.setEditable(false);
        retiroMinuto.setPrefWidth(100);
        retiroMinuto.setAccessibleText("Retiro de guardería, minutos");
        retiroMinuto.getValueFactory().setConverter(conversorDosDigitos());
        Label ingresoGuarderia = etiqueta("", "field-label");
        ingresoGuarderia.setId("turno-ingreso-guarderia");
        Label duracionGuarderia = etiqueta("", "alert-info");
        duracionGuarderia.setId("turno-duracion-guarderia");
        VBox bloqueGuarderia = tarjeta(
                etiqueta("Guardería · 08:00 a 21:00", "section-title"),
                filaFlexible(etiqueta("Ingreso calculado", "field-label"), ingresoGuarderia),
                filaFlexible(etiqueta("Hora de retiro", "field-label"),
                        fila(retiroHora, etiqueta(":", "muted"), retiroMinuto)),
                duracionGuarderia,
                etiqueta("El ingreso coincide con el inicio del turno o con el fin de los servicios anteriores. Se admiten hasta 10 mascotas simultáneamente.", "muted"));
        bloqueGuarderia.setId("turno-horario-guarderia");
        Label detalleMascota = etiqueta("Seleccioná una mascota para ver su ficha y propietario.", "turno-pet-preview");
        detalleMascota.setId("turno-mascota-detalle");
        ListView<Prestacion> prestaciones = new ListView<>();
        prestaciones.setId("turno-prestaciones");
        prestaciones.setPrefHeight(150);
        TextArea resumen = new TextArea();
        resumen.setId("turno-resumen");
        resumen.setEditable(false);
        resumen.setWrapText(true);
        resumen.setPrefRowCount(5);
        Label errorServicio = etiqueta("", "error-message");
        errorServicio.setId("turno-error-servicio");
        javafx.beans.property.BooleanProperty ajustando = new javafx.beans.property.SimpleBooleanProperty(false);
        Runnable recalcular = () -> {
            if (ajustando.get()) return;
            Prestacion elegida = prestaciones.getSelectionModel().getSelectedItem();
            boolean guarderiaSeleccionada = servicio.getValue() != null && servicio.getValue().valor() instanceof Guarderia;
            boolean editarGuarderia = elegida != null && elegida.servicio().valor() instanceof Guarderia;
            boolean guarderiaPrimero = prestaciones.getItems().isEmpty() ? guarderiaSeleccionada
                    : prestaciones.getItems().get(0).servicio().valor() instanceof Guarderia;
            ajustando.set(true);
            try {
                SpinnerValueFactory.IntegerSpinnerValueFactory rangoHora =
                        (SpinnerValueFactory.IntegerSpinnerValueFactory) hora.getValueFactory();
                rangoHora.setMin(guarderiaPrimero ? HorarioGuarderia.APERTURA.getHour() : 0);
                rangoHora.setMax(guarderiaPrimero ? HorarioGuarderia.CIERRE.getHour() - 1 : 23);
                ((SpinnerValueFactory.IntegerSpinnerValueFactory) retiroMinuto.getValueFactory())
                        .setMax(retiroHora.getValue() == HorarioGuarderia.CIERRE.getHour() ? 0 : 59);
            } finally { ajustando.set(false); }
            bloqueGuarderia.setVisible(guarderiaSeleccionada || editarGuarderia);
            bloqueGuarderia.setManaged(bloqueGuarderia.isVisible());
            boolean requiere = prestaciones.getItems().stream().anyMatch(p -> p.servicio().valor().requiereVeterinario());
            veterinario.setDisable(!requiere);
            veterinario.setPromptText(requiere ? "Seleccionar profesional…" : "No requiere veterinario");
            if (mascota.getValue() != null) {
                FichaMascota ficha = mascota.getValue();
                Mascota paciente = ficha.mascota();
                detalleMascota.setText(paciente.getNombre() + " · " + paciente.getNumeroFicha() + " · " + paciente.getEspecie()
                        + paciente.getRaza().map(r -> " · " + r).orElse("") + "\nPropietario: " + ficha.propietario());
            } else {
                detalleMascota.setText("Seleccioná una mascota para ver su ficha y propietario.");
            }
            try {
                LocalDateTime inicio = leerFecha(fecha).atTime(hora.getValue(), minutoHora.getValue());
                int indice = editarGuarderia ? prestaciones.getSelectionModel().getSelectedIndex() : prestaciones.getItems().size();
                LocalDateTime ingreso = inicio;
                for (Prestacion p : prestaciones.getItems().subList(0, indice)) ingreso = finPrestacion(p, ingreso);
                ingresoGuarderia.setText(ingreso.format(FECHA_HORA));
                try {
                    int minutos = HorarioGuarderia.calcularDuracion(ingreso,
                            ingreso.toLocalDate().atTime(retiroHora.getValue(), retiroMinuto.getValue()));
                    duracionGuarderia.setText("Estadía: " + duracionLegible(minutos));
                } catch (DatosInvalidosException e) { duracionGuarderia.setText(e.getMessage()); }
                if (prestaciones.getItems().isEmpty()) {
                    resumen.setText("Agregá servicios para ver la duración y el total estimados.");
                    return;
                }
                StringBuilder texto = new StringBuilder();
                BigDecimal total = BigDecimal.ZERO;
                LocalDateTime cursor = inicio;
                for (Prestacion p : prestaciones.getItems()) {
                    LocalDateTime fin = finPrestacion(p, cursor);
                    texto.append(cursor.format(FECHA_HORA)).append(" → ").append(fin.format(FECHA_HORA))
                            .append(" · ").append(p.servicio().descripcion()).append(" · ")
                            .append(duracionLegible((int) Duration.between(cursor, fin).toMinutes()))
                            .append(" · ").append(dinero(p.servicio().valor().calcularImporte()))
                            .append(p.observaciones().isBlank() ? "" : " · " + p.observaciones()).append('\n');
                    total = total.add(p.servicio().valor().calcularImporte());
                    cursor = fin;
                }
                texto.append("Duración total: ").append(duracionLegible((int) Duration.between(inicio, cursor).toMinutes()))
                        .append(" · Total: ").append(dinero(total));
                resumen.setText(texto.toString());
            } catch (RuntimeException e) {
                resumen.setText(mensajeError(e));
            }
        };
        servicio.valueProperty().addListener((o, anterior, actual) -> {
            prestaciones.getSelectionModel().clearSelection();
            if (actual != null && actual.valor() instanceof Guarderia) {
                for (int i = 0; i < prestaciones.getItems().size(); i++) {
                    if (prestaciones.getItems().get(i).servicio().id().equals(actual.id())) {
                        prestaciones.getSelectionModel().select(i);
                        recalcular.run();
                        return;
                    }
                }
            }
            recalcular.run();
            if (actual != null && actual.valor() instanceof Guarderia && prestaciones.getSelectionModel().getSelectedItem() == null) {
                try {
                    LocalDateTime ingreso = leerFecha(fecha).atTime(hora.getValue(), minutoHora.getValue());
                    for (Prestacion p : prestaciones.getItems()) ingreso = finPrestacion(p, ingreso);
                    LocalDateTime cierre = ingreso.toLocalDate().atTime(HorarioGuarderia.CIERRE);
                    LocalDateTime sugerida = ingreso.plusHours(4).isAfter(cierre) ? cierre : ingreso.plusHours(4);
                    ajustando.set(true);
                    ((SpinnerValueFactory.IntegerSpinnerValueFactory) retiroMinuto.getValueFactory()).setMax(59);
                    retiroHora.getValueFactory().setValue(sugerida.getHour());
                    retiroMinuto.getValueFactory().setValue(sugerida.getMinute());
                } catch (RuntimeException ignorado) { /* El resumen explica qué horario falta corregir. */ }
                finally { ajustando.set(false); }
            }
            recalcular.run();
        });
        Button agregar = boton("Agregar servicio", "turno-agregar-servicio", () -> {
            try {
                Opcion<Servicio> seleccion = requerido(servicio, "un servicio");
                if (prestaciones.getItems().stream().anyMatch(p -> p.servicio().id().equals(seleccion.id())))
                    throw new DatosInvalidosException("El servicio ya está incluido en el turno.");
                LocalTime retiro = seleccion.valor() instanceof Guarderia
                        ? LocalTime.of(retiroHora.getValue(), retiroMinuto.getValue()) : null;
                Prestacion nueva = new Prestacion(seleccion, seleccion.valor().getDuracionMinutos(),
                        observaciones.getText().strip(), retiro);
                java.util.ArrayList<Prestacion> candidatas = new java.util.ArrayList<>(prestaciones.getItems());
                candidatas.add(nueva);
                solicitudes(candidatas, leerFecha(fecha).atTime(hora.getValue(), minutoHora.getValue()));
                prestaciones.getItems().add(nueva);
                if (retiro != null) prestaciones.getSelectionModel().selectLast();
                else prestaciones.getSelectionModel().clearSelection();
                observaciones.clear();
                errorServicio.setText("");
                recalcular.run();
            } catch (RuntimeException e) { errorServicio.setText(mensajeError(e)); }
        });
        Runnable cambiarRetiro = () -> {
            if (ajustando.get()) return;
            recalcular.run(); // Ajusta los minutos a 00 si se eligió el cierre de las 21:00.
            int indice = prestaciones.getSelectionModel().getSelectedIndex();
            if (indice >= 0 && prestaciones.getItems().get(indice).salidaGuarderia() != null) {
                Prestacion anterior = prestaciones.getItems().get(indice);
                Prestacion nueva = new Prestacion(anterior.servicio(), anterior.minutos(), anterior.observaciones(),
                        LocalTime.of(retiroHora.getValue(), retiroMinuto.getValue()));
                ajustando.set(true);
                try {
                    prestaciones.getItems().set(indice, nueva);
                    prestaciones.getSelectionModel().select(indice);
                } finally { ajustando.set(false); }
                recalcular.run();
            }
        };
        prestaciones.getSelectionModel().selectedItemProperty().addListener((o, anterior, actual) -> {
            if (ajustando.get()) return;
            if (actual != null && actual.salidaGuarderia() != null) {
                ajustando.set(true);
                try {
                    ((SpinnerValueFactory.IntegerSpinnerValueFactory) retiroMinuto.getValueFactory()).setMax(59);
                    retiroHora.getValueFactory().setValue(actual.salidaGuarderia().getHour());
                    retiroMinuto.getValueFactory().setValue(actual.salidaGuarderia().getMinute());
                } finally { ajustando.set(false); }
            }
            recalcular.run();
        });
        Button quitar = boton("Quitar", "turno-quitar-servicio", () -> {
            int indice = prestaciones.getSelectionModel().getSelectedIndex();
            if (indice >= 0) prestaciones.getItems().remove(indice);
            recalcular.run();
        });
        Button subir = boton("Subir", "turno-subir-servicio", () -> mover(prestaciones, -1, recalcular));
        Button bajar = boton("Bajar", "turno-bajar-servicio", () -> mover(prestaciones, 1, recalcular));
        fecha.valueProperty().addListener((o, a, b) -> recalcular.run());
        hora.valueProperty().addListener((o, a, b) -> recalcular.run());
        minutoHora.valueProperty().addListener((o, a, b) -> recalcular.run());
        retiroHora.valueProperty().addListener((o, a, b) -> cambiarRetiro.run());
        retiroMinuto.valueProperty().addListener((o, a, b) -> cambiarRetiro.run());
        mascota.valueProperty().addListener((o, a, b) -> recalcular.run());
        formulario.campo("Mascota activa *", mascota);
        formulario.bloque(tarjeta(detalleMascota));
        formulario.campo("Fecha *", fecha);
        formulario.campo("Hora de inicio / ingreso *", selectorHora);
        formulario.campo("Servicio", servicio);
        formulario.bloque(bloqueGuarderia);
        formulario.campo("Observaciones", observaciones);
        formulario.bloque(filaFlexible(agregar, quitar, subir, bajar));
        formulario.bloque(errorServicio);
        formulario.bloque(prestaciones);
        formulario.campo("Veterinario", veterinario);
        formulario.bloque(resumen);
        formulario.bloque(etiqueta("La disponibilidad de mascota, veterinario y guardería se verifica al guardar.", "muted"));
        formulario.alGuardar(() -> {
            FichaMascota ficha = requerido(mascota, "una mascota activa");
            LocalDateTime inicio = leerFecha(fecha).atTime(hora.getValue(), minutoHora.getValue());
            List<Prestacion> elegidas = List.copyOf(prestaciones.getItems());
            if (elegidas.isEmpty()) throw new DatosInvalidosException("Agregá al menos un servicio.");
            boolean requiere = elegidas.stream().anyMatch(p -> p.servicio().valor().requiereVeterinario());
            Long profesional = requiere ? requerido(veterinario, "el veterinario responsable").id() : null;
            List<ServicioSolicitado> solicitudes = solicitudes(elegidas, inicio);
            formulario.ejecutar(principal, () -> principal.contexto().turnos().registrarTurno(
                    ficha.clienteId(), ficha.mascota().getNumeroFicha(), profesional, solicitudes, inicio),
                    "Turno registrado como PENDIENTE. Podés confirmarlo desde la agenda.");
        });
        recalcular.run();
        formulario.mostrar();
    }

    private static LocalDateTime finPrestacion(Prestacion prestacion, LocalDateTime inicio) {
        if (prestacion.salidaGuarderia() == null) return inicio.plusMinutes(prestacion.minutos());
        LocalDateTime fin = inicio.toLocalDate().atTime(prestacion.salidaGuarderia());
        HorarioGuarderia.calcularDuracion(inicio, fin);
        return fin;
    }

    private static List<ServicioSolicitado> solicitudes(List<Prestacion> prestaciones, LocalDateTime inicio) {
        java.util.ArrayList<ServicioSolicitado> resultado = new java.util.ArrayList<>();
        for (Prestacion prestacion : prestaciones) {
            LocalDateTime fin = finPrestacion(prestacion, inicio);
            resultado.add(new ServicioSolicitado(prestacion.servicio().id(),
                    prestacion.salidaGuarderia() == null ? null : (int) Duration.between(inicio, fin).toMinutes(),
                    prestacion.observaciones()));
            inicio = fin;
        }
        return List.copyOf(resultado);
    }

    private static String duracionLegible(int minutos) {
        int horas = minutos / 60, resto = minutos % 60;
        if (horas == 0) return resto + " min";
        return horas + " h" + (resto == 0 ? "" : " " + resto + " min");
    }

    private static <T> void mover(ListView<T> lista, int cambio, Runnable despues) {
        int origen = lista.getSelectionModel().getSelectedIndex(), destino = origen + cambio;
        if (origen < 0 || destino < 0 || destino >= lista.getItems().size()) return;
        T valor = lista.getItems().remove(origen);
        lista.getItems().add(destino, valor);
        lista.getSelectionModel().select(destino);
        despues.run();
    }

    private void verDetalle(Opcion<Turno> opcion) {
        Turno turno = opcion.valor();
        TableView<DetalleTurno> detalles = tabla("detalles-turno");
        detalles.getColumns().add(columna("Servicio", d -> d.getServicio().getNombre()));
        detalles.getColumns().add(columna("Inicio", d -> turno.calcularInicioDetalle(d).format(FECHA_HORA)));
        detalles.getColumns().add(columna("Fin", d -> turno.calcularInicioDetalle(d).plusMinutes(d.getDuracionMinutos()).format(FECHA_HORA)));
        TableColumn<DetalleTurno, String> precio =
                columna("Precio reservado", d -> dinero(d.getPrecioCongelado()));
        precio.setStyle("-fx-alignment: CENTER-RIGHT;");
        detalles.getColumns().add(precio);
        detalles.getItems().setAll(turno.getDetalles());
        VBox contenido = tarjeta(etiqueta(turno.getMascota().getNombre() + " · " + turno.getMascota().getNumeroFicha(), "section-title"),
                etiqueta(turno.getFechaHoraInicio().format(FECHA_HORA) + " · " + turno.getEstado(), "muted"),
                etiqueta("Propietario: " + propietario(turno), "muted"),
                etiqueta("Veterinario: " + veterinario(turno) + " · Duración: " + duracionLegible(turno.calcularDuracionTotal())
                        + " · Total: " + dinero(turno.calcularImporte()), "muted"), detalles);
        for (DetalleTurno detalle : turno.getDetalles()) {
            detalle.getObservaciones().ifPresent(o -> contenido.getChildren().add(etiqueta("Observaciones: " + o, "muted")));
            detalle.getDiagnostico().ifPresent(d -> contenido.getChildren().add(etiqueta("Diagnóstico: " + d, "alert-info")));
            detalle.getTratamiento().ifPresent(t -> contenido.getChildren().add(etiqueta("Tratamiento: " + t, "muted")));
        }

        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(principal.ventana());
        dialogo.initModality(Modality.WINDOW_MODAL);
        dialogo.setTitle("Detalle del turno #" + opcion.id());
        dialogo.setResizable(true);
        DialogPane panel = dialogo.getDialogPane();
        panel.setContent(desplazable(contenido));
        panel.setPrefWidth(850);
        panel.setId("detalle-turno-dialog");

        Label tituloAcciones = etiqueta("Acciones", "section-title");
        FlowPane acciones = filaFlexible();
        Button confirmar = accionDetalle(dialogo, "Confirmar turno",
                "confirmar-turno", "primary", () -> confirmar(opcion));
        Button consulta = accionDetalle(dialogo, "Registrar consulta",
                "resultado-turno", null, () -> registrarConsulta(opcion));
        Button vacuna = accionDetalle(dialogo, "Registrar vacuna",
                "vacuna-turno", null,
                () -> new VacunacionesController(principal).registrarVacunacion(opcion));
        Button atender = accionDetalle(dialogo, "Marcar atendido",
                "atender-turno", "primary", () -> atender(opcion));
        Button cancelar = accionDetalle(dialogo, "Cancelar turno",
                "cancelar-turno", "danger", () -> cancelar(opcion));
        cancelar.setTooltip(new Tooltip(
                "Solo se permite cancelar con más de 24 horas de anticipación."));
        acciones.getChildren().setAll(confirmar, consulta, vacuna, atender, cancelar);
        contenido.getChildren().addAll(tituloAcciones, acciones);

        Runnable actualizarAcciones = () -> {
            boolean mascotaActiva = turno.getMascota().estaActiva();
            boolean confirmado = turno.getEstado() == EstadoTurno.CONFIRMADO;
            boolean pendiente = turno.getEstado() == EstadoTurno.PENDIENTE;
            boolean iniciado = !LocalDateTime.now().isBefore(turno.getFechaHoraInicio());
            mostrarAccion(confirmar, mascotaActiva && pendiente);
            mostrarAccion(consulta, mascotaActiva && confirmado && iniciado
                    && turno.getDetalles().stream()
                            .anyMatch(d -> d.getServicio().requiereRegistroMedico()));
            mostrarAccion(vacuna, mascotaActiva && confirmado && iniciado
                    && turno.getDetalles().stream().anyMatch(d ->
                            d.getServicio() instanceof Vacunacion
                                    && d.getAplicacionVacuna().isEmpty()));
            mostrarAccion(atender, mascotaActiva && confirmado && iniciado);
            mostrarAccion(cancelar, (pendiente || confirmado)
                    && Duration.between(LocalDateTime.now(), turno.getFechaHoraInicio())
                            .compareTo(Duration.ofHours(24)) > 0);
            boolean hayAcciones = List.of(confirmar, consulta, vacuna, atender, cancelar)
                    .stream().anyMatch(Button::isVisible);
            tituloAcciones.setVisible(hayAcciones);
            tituloAcciones.setManaged(hayAcciones);
            acciones.setVisible(hayAcciones);
            acciones.setManaged(hayAcciones);
        };
        Timeline reloj = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1),
                evento -> actualizarAcciones.run()));
        reloj.setCycleCount(Timeline.INDEFINITE);
        Window ventanaPropietaria = principal.ventana();
        javafx.beans.InvalidationListener cierrePropietario = observable -> {
            if (!ventanaPropietaria.isShowing()) dialogo.close();
        };
        javafx.event.EventHandler<WindowEvent> cerrarDialogoAntesDeAplicacion =
                evento -> dialogo.close();
        ventanaPropietaria.showingProperty().addListener(cierrePropietario);
        ventanaPropietaria.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST,
                cerrarDialogoAntesDeAplicacion);
        dialogo.setOnShown(evento -> {
            panel.getScene().addEventFilter(KeyEvent.KEY_PRESSED, tecla -> {
                if (tecla.getCode() == KeyCode.ESCAPE) {
                    dialogo.close();
                    tecla.consume();
                }
            });
            actualizarAcciones.run();
            reloj.playFromStart();
        });
        dialogo.setOnHidden(evento -> {
            reloj.stop();
            ventanaPropietaria.showingProperty().removeListener(cierrePropietario);
            ventanaPropietaria.removeEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST,
                    cerrarDialogoAntesDeAplicacion);
        });
        ButtonType cerrarInterno = new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE);
        panel.getButtonTypes().add(cerrarInterno);
        Button botonCerrarInterno = (Button) panel.lookupButton(cerrarInterno);
        botonCerrarInterno.setVisible(false);
        botonCerrarInterno.setManaged(false);
        dialogo.show();
    }

    private static Button accionDetalle(Dialog<Void> dialogo, String texto,
            String id, String estilo, Runnable accion) {
        Button boton = boton(texto, id, () -> {
            dialogo.close();
            accion.run();
        });
        if (estilo != null) boton.getStyleClass().add(estilo);
        return boton;
    }

    private static void mostrarAccion(Button boton, boolean visible) {
        boton.setVisible(visible);
        boton.setManaged(visible);
    }

    private void confirmar(Opcion<Turno> opcion) {
        principal.modificar(() -> principal.contexto().turnos().confirmarTurno(opcion.id()),
                "Turno confirmado.");
    }

    private void atender(Opcion<Turno> opcion) {
        principal.modificar(() -> principal.contexto().turnos().marcarAtendido(opcion.id()),
                "Atención finalizada. Disponible en el historial.");
    }

    private void registrarConsulta(Opcion<Turno> opcion) {
        Turno turno = opcion.valor();
        List<DetalleOpcion> opciones = IntStream.range(0, turno.getDetalles().size())
                .filter(i -> turno.getDetalles().get(i).getServicio().requiereRegistroMedico())
                .mapToObj(i -> new DetalleOpcion(i, turno.getDetalles().get(i).getServicio().getNombre())).toList();
        Formulario formulario = new Formulario(principal, "Registrar consulta",
                "El diagnóstico es obligatorio. Podés indicar «Sin alteraciones». El tratamiento es opcional.");
        ComboBox<DetalleOpcion> detalle = combo("consulta-detalle", opciones);
        TextArea diagnostico = new TextArea();
        diagnostico.setId("consulta-diagnostico");
        diagnostico.setPromptText("Ej.: Sin alteraciones");
        diagnostico.setWrapText(true);
        diagnostico.setPrefRowCount(3);
        TextArea tratamiento = new TextArea();
        tratamiento.setId("consulta-tratamiento");
        tratamiento.setPromptText("Ej.: Control anual");
        tratamiento.setWrapText(true);
        tratamiento.setPrefRowCount(3);
        detalle.valueProperty().addListener((o, a, b) -> {
            DetalleTurno d = turno.getDetalles().get(b.indice());
            diagnostico.setText(d.getDiagnostico().orElse(""));
            tratamiento.setText(d.getTratamiento().orElse(""));
        });
        detalle.getSelectionModel().selectFirst();
        formulario.campo("Consulta *", detalle);
        formulario.campo("Diagnóstico *", diagnostico);
        formulario.campo("Tratamiento", tratamiento);
        formulario.alGuardar(() -> {
            int indice = requerido(detalle, "la consulta").indice();
            String d = diagnostico.getText(), t = tratamiento.getText();
            formulario.ejecutar(principal, () -> principal.contexto().turnos().registrarResultado(opcion.id(), indice, d, t),
                    "Resultado de consulta guardado. Podés marcar el turno como atendido.");
        });
        formulario.mostrar();
    }

    private void cancelar(Opcion<Turno> opcion) {
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION);
        confirmar.initOwner(principal.ventana());
        confirmar.setTitle("Cancelar turno");
        confirmar.setHeaderText("¿Cancelar el turno de " + opcion.valor().getMascota().getNombre() + "?");
        confirmar.setContentText("Se liberarán los horarios y cupos reservados. El registro se conservará.");
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            principal.modificar(() -> principal.contexto().turnos().cancelarTurno(opcion.id(), LocalDateTime.now()), "Turno cancelado.");
        }
    }

    public static String servicios(Turno turno) {
        return turno.getDetalles().stream().map(d -> d.getServicio().getNombre()).collect(Collectors.joining(" + "));
    }

    private static String propietario(Turno turno) {
        Cliente cliente = turno.getMascota().getCliente();
        return cliente.getNombre() + " " + cliente.getApellido();
    }

    public static String veterinario(Turno turno) {
        return turno.getVeterinario().map(v -> v.getNombre() + " " + v.getApellido()).orElse("No requiere");
    }

    private long contar(EstadoTurno estado) {
        return principal.datos().turnos().stream()
                .filter(o -> o.valor().getEstado() == estado).count();
    }

    private static Node indicador(String titulo, long cantidad) {
        VBox contenido = new VBox(5,
                etiqueta(titulo, "turno-metric-label"),
                etiqueta(Long.toString(cantidad), "turno-metric-value"));
        contenido.getStyleClass().add("turno-metric");
        return contenido;
    }

    private static String capitalizarEstado(String estado) {
        String minusculas = estado.toLowerCase(java.util.Locale.ROOT);
        return minusculas.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag("es-AR"))
                + minusculas.substring(1);
    }

    private static Button botonIcono(String id, String nombre,
            String forma, String clase, Runnable accion) {
        Button boton = boton("", id, accion);
        boton.setAccessibleText(nombre);
        boton.setTooltip(new Tooltip(nombre));
        boton.setFocusTraversable(true);
        boton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        boton.getStyleClass().add("table-action-button");
        if (clase != null) boton.getStyleClass().add(clase);
        SVGPath icono = new SVGPath();
        icono.setContent(forma);
        icono.setScaleX(0.72);
        icono.setScaleY(0.72);
        icono.getStyleClass().add("table-action-icon");
        boton.setGraphic(icono);
        return boton;
    }

    private static StringConverter<Integer> conversorDosDigitos() {
        return new StringConverter<>() {
            @Override
            public String toString(Integer valor) {
                return valor == null ? "" : String.format(java.util.Locale.ROOT, "%02d", valor);
            }

            @Override
            public Integer fromString(String texto) {
                return Integer.valueOf(texto.strip());
            }
        };
    }

    private record Prestacion(Opcion<Servicio> servicio, int minutos, String observaciones, LocalTime salidaGuarderia) {
        @Override public String toString() {
            return servicio.descripcion() + " · " + (salidaGuarderia == null ? duracionLegible(minutos) : "retiro " + salidaGuarderia) + " · " + dinero(servicio.valor().calcularImporte())
                    + (observaciones.isBlank() ? "" : " · " + observaciones);
        }
    }

    public record DetalleOpcion(int indice, String nombre) {
        @Override public String toString() { return nombre; }
    }
}
