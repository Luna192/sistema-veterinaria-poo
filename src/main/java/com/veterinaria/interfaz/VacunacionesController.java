package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import static com.veterinaria.interfaz.Componentes.*;

public final class VacunacionesController {
    private final PrincipalController principal;

    public VacunacionesController(PrincipalController principal) {
        this.principal = principal;
    }

    public Node vista() {
        TableView<AplicacionVacuna> tabla = tabla("tabla-vacunaciones");
        tabla.getColumns().add(columna("Fecha de aplicación",
                a -> a.getFechaAplicacion().format(FECHA)));
        tabla.getColumns().add(columna("Próxima dosis",
                a -> a.getFechaProximaDosis().format(FECHA)));
        tabla.getColumns().add(columna("Vacuna", a -> a.getVacuna().getNombreComercial()));
        tabla.getColumns().add(columna("Mascota", a -> a.getMascota().getNombre()
                + " · " + a.getMascota().getNumeroFicha()));
        tabla.getColumns().add(columna("Propietario", a -> propietario(a.getMascota())));
        tabla.getColumns().add(columna("Veterinario", a -> profesional(a.getVeterinario())));
        tabla.getColumns().add(columna("Origen", this::origen));
        TableColumn<AplicacionVacuna, String> estado = columna("Estado", this::estado);
        estado.setCellFactory(columna -> new TableCell<>() {
            private final Label insignia = new Label();
            {
                insignia.getStyleClass().add("status-badge");
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            }
            @Override protected void updateItem(String valor, boolean vacia) {
                super.updateItem(valor, vacia);
                if (vacia || valor == null) {
                    setGraphic(null);
                    return;
                }
                insignia.setText(valor);
                insignia.getStyleClass().removeAll(
                        "turno-pending", "turno-confirmed", "turno-attended", "turno-cancelled");
                insignia.getStyleClass().add(switch (valor) {
                    case "Vencida" -> "turno-cancelled";
                    case "Próxima" -> "turno-pending";
                    case "Al día" -> "turno-attended";
                    default -> "turno-confirmed";
                });
                setGraphic(insignia);
            }
        });
        tabla.getColumns().add(estado);
        TableColumn<AplicacionVacuna, AplicacionVacuna> accion = new TableColumn<>("Acción");
        accion.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        accion.setSortable(false);
        accion.setMinWidth(118);
        accion.setPrefWidth(126);
        accion.setCellFactory(columna -> new TableCell<>() {
            private final Button historial = boton("Ver historial", "vacuna-ver-historial",
                    () -> {
                        AplicacionVacuna aplicacion = getTableRow().getItem();
                        if (aplicacion != null) {
                            FichaMascota ficha = ficha(aplicacion.getMascota());
                            principal.abrirHistorial(ficha, false);
                        }
                    });
            {
                setAlignment(Pos.CENTER);
            }
            @Override protected void updateItem(AplicacionVacuna aplicacion, boolean vacia) {
                super.updateItem(aplicacion, vacia);
                setGraphic(vacia || aplicacion == null ? null : historial);
            }
        });
        tabla.getColumns().add(accion);

        TextField buscar = texto("filtro-vacunas", "");
        buscar.setPromptText("Buscar por mascota, vacuna o propietario…");
        buscar.setPrefWidth(300);
        buscar.setMaxWidth(360);
        ComboBox<String> filtro = combo("filtro-estado-vacunas", List.of(
                "Todos los estados", "Al día", "Próxima", "Vencida", "Antecedente"));
        filtro.setValue("Todos los estados");
        filtro.setPrefWidth(190);
        FilteredList<AplicacionVacuna> filtradas = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().aplicaciones()));
        mostrarFiltrados(tabla, filtradas);
        Runnable filtrar = () -> {
            String consulta = normalizar(buscar.getText());
            String estadoElegido = filtro.getValue();
            filtradas.setPredicate(aplicacion -> {
                String campos = aplicacion.getMascota().getNombre() + " "
                        + aplicacion.getMascota().getNumeroFicha() + " "
                        + propietario(aplicacion.getMascota()) + " "
                        + aplicacion.getVacuna().getNombreComercial();
                return normalizar(campos).contains(consulta)
                        && ("Todos los estados".equals(estadoElegido)
                                || estado(aplicacion).equals(estadoElegido));
            });
            tabla.setPlaceholder(etiqueta(principal.datos().aplicaciones().isEmpty()
                            ? "Todavía no hay vacunaciones registradas."
                            : "No hay vacunaciones que coincidan con los filtros.",
                    "dashboard-empty"));
        };
        buscar.textProperty().addListener((o, a, b) -> filtrar.run());
        filtro.valueProperty().addListener((o, a, b) -> filtrar.run());
        filtrar.run();

        LocalDate hoy = LocalDate.now();
        long alDia = principal.datos().aplicaciones().stream()
                .filter(a -> estado(a).equals("Al día")).count();
        long proximas = principal.datos().aplicaciones().stream()
                .filter(a -> estado(a).equals("Próxima")).count();
        long vencidas = principal.datos().aplicaciones().stream()
                .filter(a -> estado(a).equals("Vencida")).count();
        TilePane indicadores = new TilePane();
        indicadores.setId("vacunaciones-resumen");
        indicadores.setHgap(12);
        indicadores.setVgap(12);
        indicadores.getChildren().setAll(
                indicador("Al día", alDia, "vacunaciones-al-dia"),
                indicador("Próximas a vencer", proximas, "vacunaciones-proximas"),
                indicador("Vencidas", vencidas, "vacunaciones-vencidas"));

        Spinner<Integer> dias = new Spinner<>(1, 365, principal.diasAlerta());
        dias.setId("dias-alerta-vacunas");
        dias.setEditable(true);
        Button aplicarDias = boton("Aplicar", "aplicar-dias-alerta",
                () -> principal.cambiarDiasAlerta(dias.getValue()));
        aplicarDias.getStyleClass().add("primary");
        FlowPane configuracion = filaFlexible(etiqueta("Avisar antes de vencer", "field-label"),
                dias, etiqueta("días", "muted"), aplicarDias);

        return pagina("Vacunaciones",
                "Consultá el estado de las dosis y registrá aplicaciones directas o vinculadas a un turno.",
                fila(primario("Registrar vacunación", "registrar-vacunacion",
                        () -> registrarVacunacion(null))),
                indicadores,
                tarjeta(etiqueta("Configuración de alertas", "section-title"),
                        etiqueta("El plazo modifica las alertas calculadas por el servicio de vacunaciones.",
                                "muted"), configuracion),
                tarjeta(etiqueta("Buscar y filtrar", "section-title"),
                        filaFlexible(buscar, filtro)),
                tarjeta(tabla));
    }

    public void registrarVacunacion(Opcion<Turno> turnoOrigen) {
        List<FichaMascota> mascotasActivas = principal.datos().mascotas().stream()
                .filter(f -> f.mascota().estaActiva()).toList();
        List<Opcion<Veterinario>> veterinarios = principal.datos().veterinarios();
        List<Opcion<Vacuna>> vacunas = principal.datos().vacunas();
        boolean conTurno = turnoOrigen != null;
        List<DetalleTurnoOpcion> detalles = conTurno
                ? java.util.stream.IntStream.range(0,
                        turnoOrigen.valor().getDetalles().size())
                        .filter(i -> turnoOrigen.valor().getDetalles().get(i).getServicio()
                                instanceof Vacunacion)
                        .filter(i -> turnoOrigen.valor().getDetalles().get(i)
                                .getAplicacionVacuna().isEmpty())
                        .mapToObj(i -> new DetalleTurnoOpcion(i,
                                turnoOrigen.valor().getDetalles().get(i).getServicio().getNombre()))
                        .toList()
                : List.of();
        if (conTurno && detalles.isEmpty()) {
            principal.avisar("El turno no tiene vacunaciones pendientes de registrar.");
            return;
        }
        if (!conTurno && mascotasActivas.isEmpty()) {
            principal.irClientes();
            principal.avisar("Registrá una mascota activa antes de cargar una vacunación.");
            return;
        }
        if (vacunas.isEmpty() || veterinarios.isEmpty()) {
            principal.avisar("No hay vacunas o veterinarios disponibles para registrar la aplicación.");
            return;
        }

        Formulario formulario = new Formulario(principal, "Registrar vacunación",
                conTurno
                        ? "Registrá la aplicación pendiente asociada al turno confirmado."
                        : "Registrá una aplicación directa para una mascota activa.");
        ComboBox<FichaMascota> mascota = combo("vacunacion-mascota", mascotasActivas);
        ComboBox<Opcion<Veterinario>> veterinario = combo("vacunacion-veterinario", veterinarios);
        ComboBox<Opcion<Vacuna>> vacuna = combo("vacunacion-vacuna", vacunas);
        ComboBox<DetalleTurnoOpcion> detalle = combo("vacunacion-detalle", detalles);
        DatePicker fecha = new DatePicker(LocalDate.now());
        fecha.setId("vacunacion-fecha");
        if (!conTurno) {
            mascota.setValue(mascotasActivas.stream()
                    .filter(f -> f.mascota().getNumeroFicha().equals(principal.fichaElegida()))
                    .findFirst().orElse(mascotasActivas.get(0)));
        }
        Label proximaDosis = etiqueta("Seleccioná una vacuna para consultar la próxima dosis.",
                "alert-info");
        proximaDosis.setId("vacunacion-proxima-dosis");
        Runnable actualizarDosis = () -> {
            Opcion<Vacuna> seleccion = vacuna.getValue();
            LocalDate dia = fecha.getValue();
            proximaDosis.setText(seleccion == null || dia == null
                    ? "Seleccioná una vacuna y fecha para consultar la próxima dosis."
                    : "Próxima dosis estimada: " + dia.plusMonths(
                            seleccion.valor().getPeriodicidadMeses()).format(FECHA));
        };
        vacuna.valueProperty().addListener((o, a, b) -> actualizarDosis.run());
        fecha.valueProperty().addListener((o, a, b) -> actualizarDosis.run());

        if (conTurno) {
            Turno turno = turnoOrigen.valor();
            FichaMascota seleccionada = ficha(turno.getMascota());
            mascota.setValue(seleccionada);
            mascota.setDisable(true);
            detalle.getSelectionModel().selectFirst();
            veterinario.getItems().stream()
                    .filter(v -> turno.getVeterinario().isPresent()
                            && principal.contexto().id(turno.getVeterinario().orElseThrow())
                                    .equals(v.id()))
                    .findFirst().ifPresent(veterinario::setValue);
            veterinario.setDisable(true);
            formulario.campo("Mascota", mascota);
            formulario.campo("Veterinario", veterinario);
            formulario.campo("Servicio del turno *", detalle);
            formulario.bloque(tarjeta(etiqueta(turno.getMascota().getNombre() + " · "
                    + turno.getMascota().getNumeroFicha() + " · "
                    + propietario(turno.getMascota()), "turno-pet-preview")));
        } else {
            formulario.campo("Mascota activa *", mascota);
            formulario.campo("Veterinario *", veterinario);
        }
        formulario.campo("Vacuna *", vacuna);
        formulario.campo("Fecha de aplicación *", fecha);
        formulario.bloque(proximaDosis);
        formulario.alGuardar(() -> {
            Opcion<Vacuna> vacunaElegida = requerido(vacuna, "una vacuna");
            LocalDate fechaElegida = leerFecha(fecha);
            if (conTurno) {
                DetalleTurnoOpcion detalleElegido = requerido(detalle,
                        "el servicio de vacunación del turno");
                formulario.ejecutar(principal, () -> principal.contexto().vacunaciones()
                                .registrarConTurno(turnoOrigen.id(),
                                        detalleElegido.indice(), vacunaElegida.id(), fechaElegida),
                        "Vacunación registrada en el turno y en el historial médico.");
            } else {
                FichaMascota ficha = requerido(mascota, "una mascota activa");
                Long veterinarioId = requerido(veterinario, "un veterinario").id();
                formulario.ejecutar(principal, () -> principal.contexto().vacunaciones()
                                .registrarSinTurno(ficha.clienteId(),
                                        ficha.mascota().getNumeroFicha(), vacunaElegida.id(),
                                        veterinarioId, fechaElegida),
                        "Vacunación registrada y disponible en el historial médico.");
            }
        });
        actualizarDosis.run();
        formulario.mostrar();
    }

    private Node indicador(String titulo, long cantidad, String id) {
        Label valor = etiqueta(Long.toString(cantidad), "stat-value");
        valor.setId(id);
        VBox contenido = tarjeta(etiqueta(titulo, "muted"), valor);
        contenido.getStyleClass().add("dashboard-metric");
        return contenido;
    }

    private String estado(AplicacionVacuna aplicacion) {
        LocalDate hoy = LocalDate.now();
        Long mascotaId = principal.contexto().id(aplicacion.getMascota());
        Long vacunaId = principal.contexto().id(aplicacion.getVacuna());
        boolean tieneAplicacionPosterior = principal.datos().aplicaciones().stream()
                .anyMatch(otra -> !otra.equals(aplicacion)
                        && principal.contexto().id(otra.getMascota()).equals(mascotaId)
                        && principal.contexto().id(otra.getVacuna()).equals(vacunaId)
                        && otra.getFechaAplicacion().isAfter(aplicacion.getFechaAplicacion()));
        if (tieneAplicacionPosterior) return "Antecedente";
        if (aplicacion.getFechaProximaDosis().isBefore(hoy)
                || aplicacion.getFechaProximaDosis().isEqual(hoy)) return "Vencida";
        return aplicacion.estaProximaAVencer(hoy, principal.diasAlerta())
                ? "Próxima" : "Al día";
    }

    private String origen(AplicacionVacuna aplicacion) {
        Long id = principal.contexto().id(aplicacion);
        for (Opcion<Turno> opcion : principal.datos().turnos()) {
            boolean asociada = opcion.valor().getDetalles().stream()
                    .flatMap(detalle -> detalle.getAplicacionVacuna().stream())
                    .anyMatch(registro -> principal.contexto().id(registro).equals(id));
            if (asociada) return "Turno #" + opcion.id();
        }
        return "Directa";
    }

    private FichaMascota ficha(Mascota mascota) {
        Cliente cliente = mascota.getCliente();
        return new FichaMascota(cliente.getId(),
                cliente.getApellido() + ", " + cliente.getNombre(), mascota);
    }

    private static String propietario(Mascota mascota) {
        Cliente cliente = mascota.getCliente();
        return cliente.getNombre() + " " + cliente.getApellido();
    }

    private static String profesional(Veterinario veterinario) {
        return veterinario.getNombre() + " " + veterinario.getApellido();
    }

    private record DetalleTurnoOpcion(int indice, String descripcion) {
        @Override public String toString() { return descripcion; }
    }
}
