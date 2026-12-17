package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import static com.veterinaria.interfaz.Componentes.*;

public final class HistorialController {
    private final PrincipalController principal;

    public HistorialController(PrincipalController principal) {
        this.principal = principal;
    }

    public Node vista() {
        ComboBox<FichaMascota> selector = combo(
                "historial-mascota", principal.datos().mascotas());
        HBox.setHgrow(selector, Priority.ALWAYS);
        Label etiquetaMascota = etiqueta("Mascota", "field-label");
        etiquetaMascota.setMinWidth(60);

        VBox identificacion = tarjeta();
        identificacion.setId("historial-ficha");
        VBox cronologia = new VBox(14);
        cronologia.setId("historial-eventos");
        cronologia.getStyleClass().add("medical-timeline");

        Runnable actualizar = () -> {
            FichaMascota ficha = selector.getValue();
            identificacion.getChildren().clear();
            cronologia.getChildren().clear();
            if (ficha == null) {
                identificacion.getChildren().add(etiqueta(
                        "Todavía no hay mascotas registradas.", "client-empty-title"));
                cronologia.getChildren().add(etiqueta(
                        "Registrá un cliente y su mascota para consultar sus antecedentes.",
                        "muted"));
                return;
            }

            principal.recordarFicha(ficha.mascota().getNumeroFicha());
            identificacion.getChildren().addAll(identificacion(ficha));
            if (!ficha.mascota().estaActiva()) {
                identificacion.getChildren().add(etiqueta(
                        "Mascota inactiva: sus antecedentes se conservan para consulta.",
                        "alert-info"));
            }
            List<Node> eventos = entradas(ficha);
            if (eventos.isEmpty()) {
                cronologia.getChildren().add(tarjeta(etiqueta(
                        "Sin atenciones ni vacunas registradas para esta mascota.",
                        "dashboard-empty")));
            } else {
                cronologia.getChildren().addAll(eventos);
            }
        };
        selector.valueProperty().addListener((o, anterior, nuevo) -> actualizar.run());
        selector.getSelectionModel().select(selector.getItems().stream()
                .filter(f -> f.mascota().getNumeroFicha().equals(principal.fichaElegida()))
                .findFirst().orElse(selector.getItems().isEmpty() ? null : selector.getItems().get(0)));
        actualizar.run();

        return pagina("Historial médico",
                "Registro cronológico de atenciones, diagnósticos y vacunas de cada mascota.",
                tarjeta(fila(etiquetaMascota, selector)),
                identificacion,
                tarjeta(fila(etiqueta("Registro cronológico de atenciones", "section-title"),
                                new javafx.scene.layout.Region()),
                        etiqueta("Ordenado del más reciente al más antiguo.", "muted"),
                        cronologia));
    }

    private List<Node> identificacion(FichaMascota ficha) {
        Mascota mascota = ficha.mascota();
        Cliente propietario = mascota.getCliente();
        VBox paciente = new VBox(5,
                etiqueta(mascota.getNombre(), "medical-pet-name"),
                etiqueta(mascota.getEspecie() + " · "
                        + mascota.getRaza().orElse("Sin raza especificada")
                        + " · " + edad(mascota.getFechaNacimiento()), "muted"),
                etiqueta("Ficha " + mascota.getNumeroFicha()
                        + (mascota.estaActiva() ? " · Activa" : " · Inactiva"),
                        mascota.estaActiva() ? "client-status-active" : "client-status-inactive"));
        VBox datosPropietario = new VBox(5,
                etiqueta("Propietario", "field-label"),
                etiqueta(propietario.getNombre() + " " + propietario.getApellido(),
                        "medical-owner-name"),
                etiqueta(propietario.getTelefono().orElse("Sin teléfono registrado"), "muted"),
                etiqueta(propietario.getEmail().orElse("Sin correo registrado"), "muted"));
        paciente.setPrefWidth(280);
        datosPropietario.setPrefWidth(320);
        FlowPane fila = new FlowPane(16, 12, paciente, datosPropietario);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setMaxWidth(Double.MAX_VALUE);
        fila.getStyleClass().add("medical-patient-card");
        return List.of(fila);
    }

    private List<Node> entradas(FichaMascota ficha) {
        List<Entrada> entradas = new ArrayList<>();
        String numeroFicha = ficha.mascota().getNumeroFicha();
        for (Opcion<Turno> opcion : principal.datos().turnos()) {
            Turno turno = opcion.valor();
            if (turno.getEstado() != EstadoTurno.ATENDIDO
                    || !turno.getMascota().getNumeroFicha().equals(numeroFicha)) {
                continue;
            }
            for (DetalleTurno detalle : turno.getDetalles()) {
                if (detalle.getServicio() instanceof Vacunacion
                        && detalle.getAplicacionVacuna().isPresent()) {
                    continue;
                }
                LocalDateTime fecha = turno.calcularInicioDetalle(detalle);
                VBox contenido = new VBox(8,
                        filaFlexible(etiqueta(fecha.format(FECHA_HORA), "medical-event-date"),
                                etiqueta(detalle.getServicio().getNombre(), "medical-event-service")),
                        etiqueta("Atendido por: " + (detalle.getServicio().requiereVeterinario()
                                ? TurnosController.veterinario(turno) : "Servicio no veterinario"),
                                "muted"));
                detalle.getDiagnostico().ifPresent(d -> contenido.getChildren().add(
                        etiqueta("Diagnóstico: " + d, "alert-info")));
                detalle.getTratamiento().ifPresent(t -> contenido.getChildren().add(
                        etiqueta("Tratamiento: " + t, "muted")));
                detalle.getObservaciones().ifPresent(o -> contenido.getChildren().add(
                        etiqueta("Observaciones: " + o, "muted")));
                contenido.getChildren().add(etiqueta("Turno #" + opcion.id(), "medical-event-footer"));
                contenido.getStyleClass().add("medical-event-card");
                entradas.add(new Entrada(fecha, contenido));
            }
        }
        for (AplicacionVacuna aplicacion : principal.datos().aplicaciones()) {
            if (!aplicacion.getMascota().getNumeroFicha().equals(numeroFicha)) continue;
            Opcion<Turno> turnoOrigen = origen(aplicacion);
            String referenciaOrigen = turnoOrigen == null
                    ? "Registro directo" : "Turno #" + turnoOrigen.id();
            VBox contenido = new VBox(8,
                    filaFlexible(etiqueta(aplicacion.getFechaAplicacion().format(FECHA),
                                    "medical-event-date"),
                            etiqueta("Vacunación · "
                                    + aplicacion.getVacuna().getNombreComercial(),
                                    "medical-event-vaccine")),
                    etiqueta("Profesional: " + aplicacion.getVeterinario().getNombre()
                            + " " + aplicacion.getVeterinario().getApellido(), "muted"),
                    etiqueta("Próxima dosis: "
                            + aplicacion.getFechaProximaDosis().format(FECHA), "alert-info"),
                    etiqueta(referenciaOrigen, "medical-event-footer"));
            contenido.getStyleClass().add("medical-event-card");
            entradas.add(new Entrada(
                    aplicacion.getFechaAplicacion().atStartOfDay(), contenido));
        }
        return entradas.stream()
                .sorted(Comparator.comparing(Entrada::fecha).reversed())
                .map(Entrada::contenido)
                .toList();
    }

    private Opcion<Turno> origen(AplicacionVacuna aplicacion) {
        Long aplicacionId = principal.contexto().id(aplicacion);
        for (Opcion<Turno> opcion : principal.datos().turnos()) {
            boolean vinculada = opcion.valor().getDetalles().stream()
                    .flatMap(detalle -> detalle.getAplicacionVacuna().stream())
                    .anyMatch(registro -> principal.contexto().id(registro).equals(aplicacionId));
            if (vinculada) return opcion;
        }
        return null;
    }

    private static String edad(LocalDate nacimiento) {
        Period periodo = Period.between(nacimiento, LocalDate.now());
        if (periodo.getYears() > 0) return periodo.getYears() + " años";
        if (periodo.getMonths() > 0) return periodo.getMonths() + " meses";
        return "Menos de un mes";
    }

    private record Entrada(LocalDateTime fecha, Node contenido) { }
}
