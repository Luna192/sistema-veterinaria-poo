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
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import static com.veterinaria.interfaz.Componentes.*;

public final class TurnosController {
    private final PrincipalController principal;
    public TurnosController(PrincipalController principal) { this.principal = principal; }

    public Node vista() {
        TableView<Opcion<Turno>> tabla = tabla("tabla-turnos");
        tabla.getColumns().add(columna("Fecha y hora", o -> o.valor().getFechaHoraInicio().format(FECHA_HORA)));
        tabla.getColumns().add(columna("Mascota / ficha", o -> o.valor().getMascota().getNombre()
                + " · " + o.valor().getMascota().getNumeroFicha()));
        tabla.getColumns().add(columna("Servicios", o -> servicios(o.valor())));
        tabla.getColumns().add(columna("Veterinario", o -> veterinario(o.valor())));
        tabla.getColumns().add(columna("Total reservado", o -> dinero(o.valor().calcularImporte())));
        tabla.getColumns().add(columna("Estado", o -> o.valor().getEstado().toString()));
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
        DatePicker fecha = new DatePicker();
        fecha.setId("filtro-fecha-turnos");
        fecha.setPromptText("Todas las fechas");
        fecha.setPrefWidth(165);
        Runnable filtrar = () -> filtrados.setPredicate(opcion -> {
            Turno turno = opcion.valor();
            Mascota mascota = turno.getMascota();
            Cliente cliente = mascota.getCliente();
            String texto = mascota.getNombre() + " " + mascota.getNumeroFicha() + " "
                    + cliente.getNombre() + " " + cliente.getApellido();
            return normalizar(texto).contains(normalizar(buscar.getText()))
                    && (estado.getValue().equals("Todos los estados") || turno.getEstado().name().equals(estado.getValue()))
                    && (veterinario.getValue() == null || veterinario.getValue().id() == null
                        || turno.getVeterinario().map(v -> principal.contexto().id(v).equals(veterinario.getValue().id())).orElse(false))
                    && (fecha.getValue() == null || turno.getFechaHoraInicio().toLocalDate().equals(fecha.getValue()));
        });
        buscar.textProperty().addListener((o, a, b) -> filtrar.run());
        estado.valueProperty().addListener((o, a, b) -> filtrar.run());
        veterinario.valueProperty().addListener((o, a, b) -> filtrar.run());
        fecha.valueProperty().addListener((o, a, b) -> filtrar.run());
        Button detalle = boton("Ver detalle", "detalle-turno", () -> verDetalle(tabla.getSelectionModel().getSelectedItem()));
        Button confirmar = boton("Confirmar", "confirmar-turno", () -> {
            Long id = tabla.getSelectionModel().getSelectedItem().id();
            principal.modificar(() -> principal.contexto().turnos().confirmarTurno(id), "Turno confirmado.");
        });
        Button consulta = boton("Registrar consulta", "resultado-turno", () -> registrarConsulta(tabla.getSelectionModel().getSelectedItem()));
        Button vacuna = boton("Registrar vacuna", "vacuna-turno", () -> new HistorialController(principal, true)
                .registrarVacunacion(tabla.getSelectionModel().getSelectedItem()));
        Button atender = boton("Marcar atendido", "atender-turno", () -> {
            Long id = tabla.getSelectionModel().getSelectedItem().id();
            principal.modificar(() -> principal.contexto().turnos().marcarAtendido(id), "Atención finalizada. Disponible en el historial.");
        });
        Button cancelar = boton("Cancelar turno", "cancelar-turno", () -> cancelar(tabla.getSelectionModel().getSelectedItem()));
        cancelar.getStyleClass().add("danger");
        cancelar.setTooltip(new Tooltip("Solo se permite cancelar con más de 24 horas de anticipación."));
        List<Button> botones = List.of(detalle, confirmar, consulta, vacuna, atender, cancelar);
        botones.forEach(b -> b.setDisable(true));
        Runnable actualizarAcciones = () -> {
            Opcion<Turno> opcion = tabla.getSelectionModel().getSelectedItem();
            botones.forEach(b -> b.setDisable(opcion == null));
            if (opcion == null) return;
            Turno turno = opcion.valor();
            boolean activo = turno.getMascota().estaActiva();
            boolean confirmado = turno.getEstado() == EstadoTurno.CONFIRMADO;
            boolean iniciado = !LocalDateTime.now().isBefore(turno.getFechaHoraInicio());
            confirmar.setDisable(!activo || turno.getEstado() != EstadoTurno.PENDIENTE);
            consulta.setDisable(!activo || !confirmado || !iniciado || turno.getDetalles().stream()
                    .noneMatch(d -> d.getServicio().requiereRegistroMedico()));
            vacuna.setDisable(!activo || !confirmado || turno.getDetalles().stream()
                    .noneMatch(d -> d.getServicio() instanceof Vacunacion && d.getAplicacionVacuna().isEmpty()));
            atender.setDisable(!activo || !confirmado || !iniciado);
            String ayuda = iniciado ? "Disponible para un turno confirmado y una mascota activa."
                    : "Disponible a partir del " + turno.getFechaHoraInicio().format(FECHA_HORA) + ".";
            consulta.setTooltip(new Tooltip(ayuda));
            atender.setTooltip(new Tooltip(ayuda));
            cancelar.setDisable((turno.getEstado() != EstadoTurno.PENDIENTE && !confirmado)
                    || Duration.between(LocalDateTime.now(), turno.getFechaHoraInicio()).compareTo(Duration.ofHours(24)) <= 0);
        };
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> actualizarAcciones.run());
        FlowPane acciones = new FlowPane(8, 8);
        acciones.getChildren().addAll(botones);
        VBox vista = pagina("Turnos", "Reservá servicios consecutivos y registrá cada atención.",
                fila(primario("Nuevo turno", "nuevo-turno", this::nuevoTurno), buscar),
                fila(estado, veterinario, fecha, boton("Limpiar fecha", "limpiar-fecha", () -> fecha.setValue(null))),
                tarjeta(tabla, acciones),
                etiqueta("Diagnóstico y cierre de atención: desde la fecha y hora de inicio del turno. Cancelaciones: más de 24 horas de anticipación.", "muted"));
        Timeline reloj = new Timeline();
        reloj.getKeyFrames().add(new KeyFrame(javafx.util.Duration.seconds(1), e -> {
            if (vista.getScene() == null || vista.getScene().getWindow() == null
                    || !vista.getScene().getWindow().isShowing()) reloj.stop();
            else actualizarAcciones.run();
        }));
        reloj.setCycleCount(Timeline.INDEFINITE);
        vista.sceneProperty().addListener((o, anterior, actual) -> {
            if (actual == null) reloj.stop();
            else { actualizarAcciones.run(); reloj.play(); }
        });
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
        Label ayudaGuarderia = etiqueta("Guardería: hasta 10 mascotas simultáneas. Ingreso y salida dentro del mismo día. La disponibilidad se verifica para toda la estadía.", "alert-info");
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
            BigDecimal total = BigDecimal.ZERO;
            int minutos = 0;
            LocalDateTime inicio = null;
            try { inicio = leerFecha(fecha).atTime(LocalTime.parse(hora.getText().strip())); }
            catch (RuntimeException ignorado) { /* La validación se muestra al guardar. */ }
            StringBuilder texto = new StringBuilder();
            for (Prestacion p : prestaciones.getItems()) {
                total = total.add(p.servicio().valor().calcularImporte());
                if (inicio != null) texto.append(inicio.plusMinutes(minutos).format(FECHA_HORA)).append(" → ")
                        .append(inicio.plusMinutes(minutos + p.minutos()).format(FECHA_HORA)).append(" · ");
                texto.append(p).append('\n');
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
                if (prestaciones.getItems().stream().anyMatch(p -> p.servicio().id().equals(seleccion.id())))
                    throw new DatosInvalidosException("El servicio ya está incluido en el turno.");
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
        formulario.campo("Mascota activa *", mascota);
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
        dialogo.show();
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

    public static String veterinario(Turno turno) {
        return turno.getVeterinario().map(v -> v.getNombre() + " " + v.getApellido()).orElse("No requiere");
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
