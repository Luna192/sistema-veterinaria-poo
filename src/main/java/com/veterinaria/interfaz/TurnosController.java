package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.*;
import com.veterinaria.modelo.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeParseException;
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
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import javafx.stage.Window;
import static com.veterinaria.interfaz.Componentes.*;

public final class TurnosController {
    private final PrincipalController principal;
    public TurnosController(PrincipalController principal) { this.principal = principal; }

    public Node vista() {
        TableView<Opcion<Turno>> tabla = tabla("tabla-turnos");
        tabla.getColumns().add(columna("Fecha y hora", o -> o.valor().getFechaHoraInicio()
                .format(FECHA) + " · " + o.valor().getFechaHoraInicio().format(
                        java.time.format.DateTimeFormatter.ofPattern("HH:mm")) + " hs · "
                + o.valor().calcularDuracionTotal() + " min"));
        tabla.getColumns().add(columna("Paciente / ficha", o -> o.valor().getMascota().getNombre()
                + " · " + o.valor().getMascota().getNumeroFicha()));
        tabla.getColumns().add(columna("Propietario", o -> propietario(o.valor())));
        tabla.getColumns().add(columna("Servicios", o -> servicios(o.valor())));
        tabla.getColumns().add(columna("Veterinario", o -> veterinario(o.valor())));
        tabla.getColumns().add(columna("Total fijo", o -> dinero(o.valor().calcularImporte())));
        TableColumn<Opcion<Turno>, String> columnaEstado =
                columna("Estado", o -> o.valor().getEstado().name());
        columnaEstado.setCellFactory(columna -> new TableCell<>() {
            private final Label insignia = new Label();

            {
                insignia.getStyleClass().add("turno-status-badge");
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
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
        acciones.setMinWidth(190);
        acciones.setPrefWidth(205);
        acciones.setSortable(false);
        acciones.setCellFactory(columna -> new TableCell<>() {
            private final Button detalle = botonIcono("detalle-turno", "Ver detalle",
                    "M2 12C4.2 7.8 7.5 5.5 12 5.5S19.8 7.8 22 12c-2.2 4.2-5.5 6.5-10 6.5S4.2 16.2 2 12Z M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9Z",
                    null, () -> ejecutarEnFila(TurnosController.this::verDetalle));
            private final Button confirmar = botonIcono("confirmar-turno", "Confirmar turno",
                    "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18Z M8 12l2.5 2.5L16.5 8.5",
                    "table-action-primary", () -> ejecutarEnFila(TurnosController.this::confirmar));
            private final Button consulta = botonIcono("resultado-turno", "Registrar consulta",
                    "M7 3h10v18H7z M10 8h4 M10 12h4 M10 16h3",
                    null, () -> ejecutarEnFila(TurnosController.this::registrarConsulta));
            private final Button vacuna = botonIcono("vacuna-turno", "Registrar vacuna",
                    "M4 20l5-5 M8 16l2 2 M12 12l7-7 3 3-7 7 M16 6l3 3 M3 21l2-2",
                    null, () -> ejecutarEnFila(opcion -> new VacunacionesController(
                            principal).registrarVacunacion(opcion)));
            private final Button atender = botonIcono("atender-turno", "Marcar atendido",
                    "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18Z M8 12l2.5 2.5L16.5 8.5",
                    "table-action-primary", () -> ejecutarEnFila(TurnosController.this::atender));
            private final Button cancelar = botonIcono("cancelar-turno", "Cancelar turno",
                    "M6 6l12 12 M18 6L6 18", "table-action-danger",
                    () -> ejecutarEnFila(TurnosController.this::cancelar));
            private final HBox botones = new HBox(4, detalle, confirmar, consulta, vacuna, atender, cancelar);

            {
                botones.setAlignment(Pos.CENTER);
                cancelar.setTooltip(new Tooltip(
                        "Solo se permite cancelar con más de 24 horas de anticipación."));
            }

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
                Turno turno = opcion.valor();
                boolean mascotaActiva = turno.getMascota().estaActiva();
                boolean confirmado = turno.getEstado() == EstadoTurno.CONFIRMADO;
                boolean pendiente = turno.getEstado() == EstadoTurno.PENDIENTE;
                boolean iniciado = !LocalDateTime.now().isBefore(turno.getFechaHoraInicio());
                detalle.setAccessibleText("Ver detalle del turno de "
                        + turno.getMascota().getNombre());
                confirmar.setDisable(!mascotaActiva || !pendiente);
                consulta.setDisable(!mascotaActiva || !confirmado || !iniciado
                        || turno.getDetalles().stream()
                                .noneMatch(d -> d.getServicio().requiereRegistroMedico()));
                vacuna.setDisable(!mascotaActiva || !confirmado
                        || turno.getDetalles().stream().noneMatch(d ->
                                d.getServicio() instanceof Vacunacion
                                        && d.getAplicacionVacuna().isEmpty()));
                atender.setDisable(!mascotaActiva || !confirmado || !iniciado);
                cancelar.setDisable((!pendiente && !confirmado)
                        || Duration.between(LocalDateTime.now(),
                                turno.getFechaHoraInicio()).compareTo(Duration.ofHours(24)) <= 0);
                setGraphic(botones);
            }
        });
        tabla.getColumns().add(acciones);
        tabla.setPrefHeight(420);

        FilteredList<Opcion<Turno>> filtrados = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().turnos()));
        mostrarFiltrados(tabla, filtrados);
        TextField buscar = texto("buscar-turnos", "");
        buscar.setPromptText("Buscar por mascota, ficha o propietario…");
        HBox.setHgrow(buscar, Priority.ALWAYS);
        ComboBox<String> estado = combo("filtro-estado-turnos", List.of("Todos los estados",
                "PENDIENTE", "CONFIRMADO", "ATENDIDO", "CANCELADO"));
        estado.setValue("Todos los estados");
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
        GridPane filtros = new GridPane();
        filtros.setHgap(12);
        filtros.setVgap(12);
        ColumnConstraints busquedaCol = new ColumnConstraints();
        busquedaCol.setPercentWidth(48);
        busquedaCol.setHgrow(Priority.ALWAYS);
        ColumnConstraints veterinarioCol = new ColumnConstraints();
        veterinarioCol.setPercentWidth(23);
        veterinarioCol.setHgrow(Priority.ALWAYS);
        ColumnConstraints estadoCol = new ColumnConstraints();
        estadoCol.setPercentWidth(29);
        estadoCol.setHgrow(Priority.ALWAYS);
        filtros.getColumnConstraints().addAll(busquedaCol, veterinarioCol, estadoCol);
        filtros.add(buscarFiltro, 0, 0);
        filtros.add(veterinario, 1, 0);
        filtros.add(estado, 2, 0);
        filtros.add(filtrosFecha, 0, 1, 3, 1);
        GridPane.setHgrow(buscarFiltro, Priority.ALWAYS);
        GridPane.setHgrow(veterinario, Priority.ALWAYS);
        GridPane.setHgrow(estado, Priority.ALWAYS);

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
                "El turno se crea PENDIENTE. Los servicios se realizan en el orden indicado y conservan su precio y duración al reservar.");
        ComboBox<FichaMascota> mascota = combo("turno-mascota", activas);
        ComboBox<Opcion<Veterinario>> veterinario = combo("turno-veterinario", principal.datos().veterinarios());
        veterinario.setDisable(true);
        DatePicker fecha = new DatePicker(LocalDate.now().plusDays(1));
        fecha.setId("turno-fecha");
        TextField hora = texto("turno-hora", "09:00");
        hora.setPromptText("HH:mm");
        ComboBox<Opcion<Servicio>> servicio = combo("turno-servicio", principal.datos().servicios());
        TextField observaciones = texto("turno-observaciones", "");
        observaciones.setPromptText("Indicaciones opcionales para este servicio…");
        Spinner<Integer> duracion = new Spinner<>(1, 1439, 240);
        duracion.setId("turno-duracion-guarderia");
        duracion.setEditable(false);
        Label ayudaGuarderia = etiqueta("Guardería: ingreso y salida el mismo día, sin pernocte. "
                + "La capacidad y los solapamientos se validan al registrar el turno.", "alert-info");
        Label detalleMascota = etiqueta("Seleccioná una mascota para ver su ficha y propietario.",
                "turno-pet-preview");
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
        Runnable recalcular = () -> {
            boolean requiere = prestaciones.getItems().stream().anyMatch(p -> p.servicio().valor().requiereVeterinario());
            veterinario.setDisable(!requiere);
            veterinario.setPromptText(requiere ? "Seleccionar profesional…" : "No requiere veterinario");
            if (mascota.getValue() != null) {
                FichaMascota ficha = mascota.getValue();
                Mascota paciente = ficha.mascota();
                detalleMascota.setText(paciente.getNombre() + " · "
                        + paciente.getNumeroFicha() + " · " + paciente.getEspecie()
                        + (paciente.getRaza().isPresent()
                                ? " · " + paciente.getRaza().orElseThrow() : "")
                        + "\nPropietario: " + ficha.propietario());
            } else {
                detalleMascota.setText("Seleccioná una mascota para ver su ficha y propietario.");
            }
            BigDecimal total = BigDecimal.ZERO;
            int minutos = 0;
            if (prestaciones.getItems().isEmpty()) {
                resumen.setText("Agregá servicios para ver la duración y el total estimados.");
                return;
            }
            LocalDateTime inicio;
            try {
                LocalDate dia = fecha.getValue();
                if (dia == null) throw new DateTimeParseException(
                        "Indicá una fecha.", "", 0);
                inicio = dia.atTime(LocalTime.parse(hora.getText().strip()));
            } catch (DateTimeParseException e) {
                resumen.setText("Indicá una fecha y una hora válidas para ver el cronograma.");
                return;
            }
            StringBuilder texto = new StringBuilder();
            for (Prestacion p : prestaciones.getItems()) {
                total = total.add(p.servicio().valor().calcularImporte());
                texto.append(inicio.plusMinutes(minutos).format(FECHA_HORA)).append(" → ")
                        .append(inicio.plusMinutes(minutos + p.minutos()).format(FECHA_HORA))
                        .append(" · ").append(p).append('\n');
                minutos += p.minutos();
            }
            texto.append("Duración total: ").append(minutos).append(" min · Total: ").append(dinero(total));
            resumen.setText(texto.toString());
        };
        servicio.valueProperty().addListener((o, a, b) -> {
            boolean guarderia = b != null && b.valor() instanceof Guarderia;
            duracion.setDisable(!guarderia);
        });
        duracion.setDisable(true);
        Button agregar = boton("Agregar servicio", "turno-agregar-servicio", () -> {
            try {
                Opcion<Servicio> seleccion = requerido(servicio, "un servicio");
                int minutos = seleccion.valor() instanceof Guarderia ? duracion.getValue() : seleccion.valor().getDuracionMinutos();
                prestaciones.getItems().add(new Prestacion(seleccion, minutos, observaciones.getText().strip()));
                observaciones.clear();
                errorServicio.setText("");
                recalcular.run();
            } catch (RuntimeException e) { errorServicio.setText(mensajeError(e)); }
        });
        Button quitar = boton("Quitar", "turno-quitar-servicio", () -> {
            int indice = prestaciones.getSelectionModel().getSelectedIndex();
            if (indice >= 0) prestaciones.getItems().remove(indice);
            recalcular.run();
        });
        Button subir = boton("Subir", "turno-subir-servicio", () -> mover(prestaciones, -1, recalcular));
        Button bajar = boton("Bajar", "turno-bajar-servicio", () -> mover(prestaciones, 1, recalcular));
        fecha.valueProperty().addListener((o, a, b) -> recalcular.run());
        hora.textProperty().addListener((o, a, b) -> recalcular.run());
        mascota.valueProperty().addListener((o, a, b) -> recalcular.run());
        veterinario.setId("turno-veterinario");
        formulario.campo("Mascota activa *", mascota);
        formulario.bloque(tarjeta(detalleMascota));
        formulario.campo("Fecha *", fecha);
        formulario.campo("Hora de inicio *", hora);
        formulario.campo("Servicio", servicio);
        formulario.campo("Estadía (minutos)", duracion);
        formulario.campo("Observaciones", observaciones);
        formulario.bloque(fila(agregar, quitar, subir, bajar));
        formulario.bloque(errorServicio);
        formulario.bloque(prestaciones);
        formulario.campo("Veterinario", veterinario);
        formulario.bloque(resumen);
        formulario.bloque(ayudaGuarderia);
        formulario.bloque(etiqueta(
                "La disponibilidad real de mascota, veterinario y Guardería se verifica al guardar.",
                "muted"));
        formulario.alGuardar(() -> {
            FichaMascota ficha = requerido(mascota, "una mascota activa");
            LocalDate dia = leerFecha(fecha);
            LocalTime horario;
            try { horario = LocalTime.parse(hora.getText().strip()); }
            catch (DateTimeParseException e) { throw new DatosInvalidosException("Indicá una hora válida en formato HH:mm."); }
            List<Prestacion> elegidas = List.copyOf(prestaciones.getItems());
            if (elegidas.isEmpty()) throw new DatosInvalidosException("Agregá al menos un servicio.");
            boolean requiere = elegidas.stream().anyMatch(p -> p.servicio().valor().requiereVeterinario());
            Long profesional = requiere ? requerido(veterinario, "el veterinario responsable").id() : null;
            List<ServicioSolicitado> solicitudes = elegidas.stream().map(p -> new ServicioSolicitado(
                    p.servicio().id(), p.servicio().valor() instanceof Guarderia ? p.minutos() : null,
                    p.observaciones())).toList();
            formulario.ejecutar(principal, () -> principal.contexto().turnos().registrarTurno(
                    ficha.clienteId(), ficha.mascota().getNumeroFicha(), profesional, solicitudes, dia.atTime(horario)),
                    "Turno registrado como PENDIENTE. Podés confirmarlo desde la agenda.");
        });
        recalcular.run();
        formulario.mostrar();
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
        detalles.getColumns().add(columna("Precio reservado", d -> dinero(d.getPrecioCongelado())));
        detalles.getItems().setAll(turno.getDetalles());
        VBox contenido = tarjeta(etiqueta(turno.getMascota().getNombre() + " · " + turno.getMascota().getNumeroFicha(), "section-title"),
                etiqueta(turno.getFechaHoraInicio().format(FECHA_HORA) + " · " + turno.getEstado(), "muted"),
                etiqueta("Propietario: " + propietario(turno), "muted"),
                etiqueta("Veterinario: " + veterinario(turno) + " · Duración: " + turno.calcularDuracionTotal()
                        + " min · Total: " + dinero(turno.calcularImporte()), "muted"), detalles);
        for (DetalleTurno detalle : turno.getDetalles()) {
            detalle.getObservaciones().ifPresent(o -> contenido.getChildren().add(etiqueta("Observaciones: " + o, "muted")));
            detalle.getDiagnostico().ifPresent(d -> contenido.getChildren().add(etiqueta("Diagnóstico: " + d, "alert-info")));
            detalle.getTratamiento().ifPresent(t -> contenido.getChildren().add(etiqueta("Tratamiento: " + t, "muted")));
        }
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(principal.ventana());
        dialogo.setTitle("Detalle del turno #" + opcion.id());
        dialogo.setResizable(true);
        dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialogo.getDialogPane().setContent(desplazable(contenido));
        dialogo.getDialogPane().setPrefWidth(850);
        dialogo.getDialogPane().setId("detalle-turno-dialog");
        dialogo.show();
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
        diagnostico.setWrapText(true);
        diagnostico.setPrefRowCount(3);
        TextArea tratamiento = new TextArea();
        tratamiento.setId("consulta-tratamiento");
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

    private record Prestacion(Opcion<Servicio> servicio, int minutos, String observaciones) {
        @Override public String toString() {
            return servicio.descripcion() + " · " + minutos + " min · " + dinero(servicio.valor().calcularImporte())
                    + (observaciones.isBlank() ? "" : " · " + observaciones);
        }
    }

    public record DetalleOpcion(int indice, String nombre) {
        @Override public String toString() { return nombre; }
    }
}
