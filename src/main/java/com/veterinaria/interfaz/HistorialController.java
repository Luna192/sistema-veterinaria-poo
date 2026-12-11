package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import java.time.*;
import java.util.*;
import java.util.stream.IntStream;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import static com.veterinaria.interfaz.Componentes.*;

public final class HistorialController {
    private final PrincipalController principal;
    private final boolean abrirVacunas;
    private final Map<Long, Opcion<Turno>> origenes = new HashMap<>();

    public HistorialController(PrincipalController principal, boolean abrirVacunas) {
        this.principal = principal;
        this.abrirVacunas = abrirVacunas;
        for (Opcion<Turno> turno : principal.datos().turnos()) {
            for (DetalleTurno detalle : turno.valor().getDetalles()) {
                detalle.getAplicacionVacuna().ifPresent(a -> origenes.put(principal.contexto().id(a), turno));
            }
        }
    }

    public Node vista() {
        ComboBox<FichaMascota> selector = combo("historial-mascota", principal.datos().mascotas());
        HBox.setHgrow(selector, Priority.ALWAYS);
        Label ficha = etiqueta("", "section-title");
        ficha.setId("historial-ficha");
        Label inactiva = etiqueta("Mascota inactiva: sus antecedentes se conservan para consulta.", "alert-info");
        VBox cronologia = new VBox(14);
        cronologia.setId("historial-eventos");
        TableView<AplicacionVacuna> tabla = tabla("tabla-vacunaciones");
        tabla.getColumns().add(columna("Vacuna", a -> a.getVacuna().getNombreComercial()));
        tabla.getColumns().add(columna("Aplicación", a -> a.getFechaAplicacion().format(FECHA)));
        tabla.getColumns().add(columna("Próxima dosis", a -> a.getFechaProximaDosis().format(FECHA)));
        tabla.getColumns().add(columna("Veterinario", a -> a.getVeterinario().getNombre() + " " + a.getVeterinario().getApellido()));
        tabla.getColumns().add(columna("Origen", this::origen));
        tabla.getColumns().add(columna("Estado", this::estado));
        FilteredList<AplicacionVacuna> filtradas = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().aplicaciones().stream()
                        .sorted(Comparator.comparing(AplicacionVacuna::getFechaAplicacion).reversed()).toList()));
        mostrarFiltrados(tabla, filtradas);
        ComboBox<String> filtro = combo("filtro-vacunas", List.of("Todos los estados", "Al día", "Próxima", "Vencida", "Antecedente"));
        filtro.setValue("Todos los estados");
        Spinner<Integer> dias = new Spinner<>(1, 3650, principal.diasAlerta());
        dias.setId("dias-alerta-vacunas");
        dias.setPrefWidth(100);
        Button registrar = primario("Registrar vacunación", "registrar-vacunacion", () -> registrarVacunacion(null));
        Runnable actualizar = () -> {
            FichaMascota seleccion = selector.getValue();
            boolean activa = seleccion != null && seleccion.mascota().estaActiva();
            registrar.setDisable(!activa);
            inactiva.setVisible(seleccion != null && !activa);
            inactiva.setManaged(inactiva.isVisible());
            cronologia.getChildren().clear();
            if (seleccion == null) {
                ficha.setText("Todavía no hay mascotas registradas.");
                cronologia.getChildren().add(etiqueta("Registrá un cliente y su mascota para comenzar.", "muted"));
            } else {
                principal.recordarFicha(seleccion.mascota().getNumeroFicha());
                ficha.setText(seleccion.toString());
                cronologia.getChildren().addAll(entradas(seleccion));
            }
            filtradas.setPredicate(a -> seleccion != null
                    && a.getMascota().getNumeroFicha().equals(seleccion.mascota().getNumeroFicha())
                    && (filtro.getValue().equals("Todos los estados") || estado(a).equals(filtro.getValue())));
        };
        selector.valueProperty().addListener((o, a, b) -> actualizar.run());
        filtro.valueProperty().addListener((o, a, b) -> actualizar.run());
        Tab historial = new Tab("Historial de atenciones", cronologia);
        Tab vacunas = new Tab("Vacunaciones", tarjeta(
                fila(registrar, filtro),
                fila(etiqueta("Anticipación de alertas (días)", "muted"), dias,
                        boton("Aplicar", "aplicar-dias-alerta", () -> principal.cambiarDiasAlerta(dias.getValue()))),
                tabla, etiqueta("Las dosis anteriores se muestran como antecedentes. La próxima dosis se calcula con la periodicidad de la vacuna.", "muted")));
        TabPane pestanas = new TabPane(historial, vacunas);
        pestanas.setId("historial-pestanas");
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        pestanas.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> principal.recordarPestanaVacunas(b == vacunas));
        if (abrirVacunas) pestanas.getSelectionModel().select(vacunas);
        selector.getSelectionModel().select(selector.getItems().stream()
                .filter(f -> f.mascota().getNumeroFicha().equals(principal.fichaElegida())).findFirst()
                .orElse(selector.getItems().isEmpty() ? null : selector.getItems().get(0)));
        actualizar.run();
        return pagina("Historial y vacunaciones", "Consultá atenciones realizadas y aplicaciones de vacunas por mascota.",
                tarjeta(fila(etiqueta("Paciente", "field-label"), selector), ficha, inactiva), pestanas);
    }

    private List<Node> entradas(FichaMascota ficha) {
        List<Entrada> entradas = new ArrayList<>();
        String numeroFicha = ficha.mascota().getNumeroFicha();
        for (Opcion<Turno> opcion : principal.datos().turnos()) {
            Turno turno = opcion.valor();
            if (turno.getEstado() != EstadoTurno.ATENDIDO || !turno.getMascota().getNumeroFicha().equals(numeroFicha)) continue;
            for (DetalleTurno detalle : turno.getDetalles()) {
                if (detalle.getServicio() instanceof Vacunacion && detalle.getAplicacionVacuna().isPresent()) continue;
                VBox cuerpo = tarjeta(etiqueta(detalle.getServicio().getNombre(), "section-title"),
                        etiqueta(turno.calcularInicioDetalle(detalle).format(FECHA_HORA) + " · Turno #" + opcion.id(), "muted"),
                        etiqueta(detalle.getServicio().requiereVeterinario() ? "Profesional: " + TurnosController.veterinario(turno)
                                : "Servicio no veterinario", "muted"));
                detalle.getDiagnostico().ifPresent(d -> cuerpo.getChildren().add(etiqueta("Diagnóstico: " + d, "alert-info")));
                detalle.getTratamiento().ifPresent(t -> cuerpo.getChildren().add(etiqueta("Tratamiento: " + t, "muted")));
                detalle.getObservaciones().ifPresent(o -> cuerpo.getChildren().add(etiqueta("Observaciones: " + o, "muted")));
                entradas.add(new Entrada(turno.calcularInicioDetalle(detalle), cuerpo));
            }
        }
        for (AplicacionVacuna aplicacion : principal.datos().aplicaciones()) {
            if (!aplicacion.getMascota().getNumeroFicha().equals(numeroFicha)) continue;
            VBox cuerpo = tarjeta(etiqueta("Vacunación · " + aplicacion.getVacuna().getNombreComercial(), "section-title"),
                    etiqueta(aplicacion.getFechaAplicacion().format(FECHA) + " · " + origen(aplicacion), "muted"),
                    etiqueta("Profesional: " + aplicacion.getVeterinario().getNombre() + " " + aplicacion.getVeterinario().getApellido(), "muted"),
                    etiqueta("Próxima dosis: " + aplicacion.getFechaProximaDosis().format(FECHA), "alert-info"));
            entradas.add(new Entrada(aplicacion.getFechaAplicacion().atStartOfDay(), cuerpo));
        }
        if (entradas.isEmpty()) return List.of(tarjeta(etiqueta("Sin atenciones ni vacunas registradas para esta mascota.", "muted")));
        return entradas.stream().sorted(Comparator.comparing(Entrada::fecha).reversed()).map(Entrada::contenido).toList();
    }

    public void registrarVacunacion(Opcion<Turno> preseleccionado) {
        List<FichaMascota> activas = principal.datos().mascotas().stream().filter(f -> f.mascota().estaActiva()).toList();
        if (activas.isEmpty()) {
            principal.avisar("Se necesita una mascota activa para registrar una vacunación.");
            return;
        }
        Formulario formulario = new Formulario(principal, "Registrar vacunación",
                "Elegí una vacuna del catálogo y el origen de la aplicación. La próxima dosis se calcula automáticamente.");
        ComboBox<FichaMascota> mascota = combo("vacunacion-mascota", activas);
        mascota.getSelectionModel().select(activas.stream()
                .filter(f -> f.mascota().getNumeroFicha().equals(principal.fichaElegida())).findFirst().orElse(activas.get(0)));
        Opcion<Turno> directo = new Opcion<>(null, "Registro directo (sin turno)", null);
        List<Opcion<Turno>> disponibles = new ArrayList<>();
        disponibles.add(directo);
        principal.datos().turnos().stream().filter(o -> o.valor().getEstado() == EstadoTurno.CONFIRMADO
                && o.valor().getMascota().estaActiva()
                && o.valor().getDetalles().stream().anyMatch(d -> d.getServicio() instanceof Vacunacion && d.getAplicacionVacuna().isEmpty()))
                .forEach(o -> disponibles.add(new Opcion<>(o.id(), "Turno #" + o.id() + " · "
                        + o.valor().getFechaHoraInicio().format(FECHA_HORA) + " · " + o.valor().getMascota().getNombre(), o.valor())));
        ComboBox<Opcion<Turno>> origen = combo("vacunacion-origen", disponibles);
        ComboBox<TurnosController.DetalleOpcion> detalle = combo("vacunacion-detalle", List.of());
        ComboBox<Opcion<Veterinario>> veterinario = combo("vacunacion-veterinario", principal.datos().veterinarios());
        ComboBox<Opcion<Vacuna>> vacuna = combo("vacunacion-vacuna", principal.datos().vacunas());
        DatePicker fecha = new DatePicker(LocalDate.now());
        fecha.setId("vacunacion-fecha");
        fecha.setDayCellFactory(control -> new DateCell() {
            @Override public void updateItem(LocalDate dia, boolean vacio) {
                super.updateItem(dia, vacio);
                setDisable(vacio || dia.isAfter(LocalDate.now()));
            }
        });
        Label proximaDosis = etiqueta("Seleccioná una vacuna para calcular la próxima dosis.", "alert-info");
        proximaDosis.setId("vacunacion-proxima-dosis");
        Runnable calcular = () -> {
            try {
                if (vacuna.getValue() == null) {
                    proximaDosis.setText("Seleccioná una vacuna para calcular la próxima dosis.");
                } else {
                    proximaDosis.setText("Próxima dosis: " + leerFecha(fecha)
                            .plusMonths(vacuna.getValue().valor().getPeriodicidadMeses()).format(FECHA));
                }
            } catch (RuntimeException e) { proximaDosis.setText("Indicá una fecha válida para calcular la próxima dosis."); }
        };
        fecha.valueProperty().addListener((o, a, b) -> calcular.run());
        fecha.getEditor().textProperty().addListener((o, a, b) -> calcular.run());
        vacuna.valueProperty().addListener((o, a, b) -> calcular.run());
        origen.valueProperty().addListener((o, a, b) -> {
            boolean conTurno = b != null && b.id() != null;
            mascota.setDisable(conTurno);
            veterinario.setDisable(conTurno);
            detalle.setDisable(!conTurno);
            detalle.getItems().clear();
            if (conTurno) {
                Turno turno = b.valor();
                mascota.setValue(activas.stream().filter(f -> f.mascota().getNumeroFicha()
                        .equals(turno.getMascota().getNumeroFicha())).findFirst().orElseThrow());
                Long profesional = principal.contexto().id(turno.getVeterinario().orElseThrow());
                veterinario.setValue(principal.datos().veterinarios().stream().filter(v -> v.id().equals(profesional)).findFirst().orElseThrow());
                IntStream.range(0, turno.getDetalles().size())
                        .filter(i -> turno.getDetalles().get(i).getServicio() instanceof Vacunacion
                                && turno.getDetalles().get(i).getAplicacionVacuna().isEmpty())
                        .forEach(i -> detalle.getItems().add(new TurnosController.DetalleOpcion(i,
                                turno.getDetalles().get(i).getServicio().getNombre())));
                detalle.getSelectionModel().selectFirst();
            }
        });
        formulario.campo("Origen *", origen);
        formulario.campo("Mascota activa *", mascota);
        formulario.campo("Detalle del turno", detalle);
        formulario.campo("Veterinario *", veterinario);
        formulario.campo("Vacuna *", vacuna);
        formulario.campo("Fecha de aplicación *", fecha);
        formulario.bloque(proximaDosis);
        origen.setValue(preseleccionado == null ? directo : disponibles.stream()
                .filter(o -> preseleccionado.id().equals(o.id())).findFirst().orElse(directo));
        formulario.alGuardar(() -> {
            Opcion<Turno> fuente = requerido(origen, "el origen");
            FichaMascota paciente = requerido(mascota, "la mascota");
            Long vacunaId = requerido(vacuna, "la vacuna").id();
            LocalDate dia = leerFecha(fecha);
            if (fuente.id() == null) {
                Long veterinarioId = requerido(veterinario, "el veterinario responsable").id();
                formulario.ejecutar(principal, () -> principal.contexto().vacunaciones().registrarSinTurno(
                        paciente.clienteId(), paciente.mascota().getNumeroFicha(), vacunaId, veterinarioId, dia), "Vacunación registrada.");
            } else {
                int indice = requerido(detalle, "el detalle de vacunación").indice();
                formulario.ejecutar(principal, () -> principal.contexto().vacunaciones().registrarConTurno(
                        fuente.id(), indice, vacunaId, dia), "Vacunación vinculada al turno.");
            }
        });
        formulario.mostrar();
    }

    private String origen(AplicacionVacuna aplicacion) {
        Opcion<Turno> turno = origenes.get(principal.contexto().id(aplicacion));
        return turno == null ? "Registro directo" : "Turno #" + turno.id();
    }

    private String estado(AplicacionVacuna aplicacion) {
        Long vacunaId = principal.contexto().id(aplicacion.getVacuna());
        boolean anterior = principal.datos().aplicaciones().stream().anyMatch(otra ->
                otra.getMascota().getNumeroFicha().equals(aplicacion.getMascota().getNumeroFicha())
                && principal.contexto().id(otra.getVacuna()).equals(vacunaId)
                && otra.getFechaAplicacion().isAfter(aplicacion.getFechaAplicacion()));
        if (anterior) return "Antecedente";
        LocalDate hoy = LocalDate.now();
        if (!hoy.isBefore(aplicacion.getFechaProximaDosis())) return "Vencida";
        return aplicacion.estaProximaAVencer(hoy, principal.diasAlerta()) ? "Próxima" : "Al día";
    }

    private record Entrada(LocalDateTime fecha, Node contenido) { }
}
