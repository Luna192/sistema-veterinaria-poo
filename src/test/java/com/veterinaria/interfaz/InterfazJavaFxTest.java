package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.*;
import com.veterinaria.modelo.*;
import jakarta.persistence.Persistence;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;
import static com.veterinaria.soporte.TurnosDePrueba.fijarInicio;

@EnabledIfSystemProperty(named = "vet.ui.tests", matches = "true")
class InterfazJavaFxTest {
    @TempDir Path temporal;
    private ContextoInterfaz contexto;
    private PrincipalController principal;
    private Stage ventana;

    @BeforeAll static void iniciarJavaFx() throws Exception {
        CountDownLatch inicio = new CountDownLatch(1);
        Platform.startup(inicio::countDown);
        assertTrue(inicio.await(20, TimeUnit.SECONDS));
        Platform.setImplicitExit(false);
    }

    @AfterAll static void cerrarJavaFx() { Platform.exit(); }

    @BeforeEach void abrir() throws Exception {
        Locale.setDefault(Locale.forLanguageTag("es-AR"));
        contexto = new ContextoInterfaz(ContextoAplicacion.abrir(Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "create", "hibernate.show_sql", "false")));
        fx(() -> {
            FXMLLoader fxml = new FXMLLoader(VeterinariaApp.class.getResource("principal.fxml"));
            Scene escena = new Scene(fxml.load(), 1280, 820);
            escena.getStylesheets().add(VeterinariaApp.class.getResource("veterinaria.css").toExternalForm());
            principal = fxml.getController();
            ventana = new Stage();
            ventana.setScene(escena);
            ventana.show();
            principal.configurar(contexto);
            return null;
        });
        esperarListo();
    }

    @AfterEach void cerrar() throws Exception {
        fx(() -> {
            for (Window ventana : List.copyOf(Window.getWindows())) ventana.hide();
            principal.cerrar();
            return null;
        });
    }

    @Test void inicioMuestraEstadosVaciosYAccesosFuncionales() throws Exception {
        List<List<Double>> tamanosAcciones = fx(() -> {
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            return List.of("inicio-cliente", "inicio-mascota", "inicio-turno").stream()
                    .map(id -> {
                        Button boton = control(id, Button.class);
                        return List.of(boton.getWidth(), boton.getHeight());
                    }).toList();
        });
        assertTrue(tamanosAcciones.stream().allMatch(t -> Math.abs(t.get(0) - 300) < 1),
                "Las acciones deben conservar el mismo ancho.");
        assertTrue(tamanosAcciones.stream().allMatch(t -> t.get(1) >= 58 && t.get(1) <= 61),
                "Las acciones deben tener una altura compacta y uniforme.");

        List<String> indicadores = fx(() -> control("inicio-resumen", Parent.class)
                .lookupAll(".stat-value").stream()
                .map(n -> ((Label) n).getText()).toList());
        assertEquals(List.of("0", "0", "0", "0"), indicadores);
        assertTrue(fx(() -> tabla("agenda-inicio").getItems().isEmpty()));
        assertEquals("No hay vacunas vencidas ni próximas a vencer.",
                fx(() -> control("inicio-sin-alertas", Label.class).getText()));

        pulsar("inicio-cliente");
        assertTrue(fx(() -> existe("cliente-nombre")));
        cerrarDialogo();

        pulsar("ver-agenda");
        assertTrue(fx(() -> existe("tabla-turnos")),
                "La navegación desde la agenda debe mostrar Turnos; seleccionado="
                        + fx(() -> control("nav-turnos", ToggleButton.class).isSelected()));
        pulsar("nav-inicio");
        pulsar("inicio-vacunaciones");
        assertTrue(fx(() -> existe("tabla-vacunaciones")));
        assertEquals("Todavía no hay vacunaciones registradas.",
                fx(() -> ((Label) tabla("tabla-vacunaciones").getPlaceholder()).getText()));
        assertFalse(fx(() -> existe("historial-pestanas")));
        pulsar("nav-historial");
        assertTrue(fx(() -> existe("historial-mascota")));
        assertFalse(fx(() -> existe("tabla-vacunaciones")));
    }

    @Test void actualizarRecargaLaPersistenciaYExplicaLaFechaActual() throws Exception {
        assertEquals("Actualizar datos",
                fx(() -> control("actualizar", Button.class).getText()));
        assertEquals("Volver a consultar la información guardada",
                fx(() -> control("actualizar", Button.class).getTooltip().getText()));
        assertEquals("Hoy: " + LocalDate.now().format(Componentes.FECHA),
                fx(() -> control("fecha-actual", Label.class).getText()));

        Cliente nuevo = contexto.clientes().registrarCliente(
                "Rita", "Ficticia", "98765432", "3764000000", "");
        assertFalse(fx(() -> principal.datos().clientes().stream()
                .anyMatch(cliente -> cliente.getId().equals(nuevo.getId()))));

        pulsar("actualizar");
        esperarListo();

        assertTrue(fx(() -> principal.datos().clientes().stream()
                .anyMatch(cliente -> cliente.getId().equals(nuevo.getId()))));
        assertEquals("Hoy: " + LocalDate.now().format(Componentes.FECHA),
                fx(() -> control("fecha-actual", Label.class).getText()));
    }

    @Test void inicioListaTurnosFuturosNoCanceladosConTodosSusDatos() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "Julia", "López", "45678901", "3764000000", "");
        Opcion<Servicio> peluqueria = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Peluqueria).findFirst().orElseThrow();
        LocalDate dia = LocalDate.now().plusDays(2);
        List<Turno> turnosEsperados = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            String ficha = "INI-" + i;
            contexto.clientes().registrarMascota(cliente.getId(), ficha, "Mascota " + i,
                    Especie.PERRO, "", LocalDate.now().minusYears(2));
            Turno turno = contexto.turnos().registrarTurno(cliente.getId(), ficha, null,
                    List.of(new ServicioSolicitado(peluqueria.id(), null)),
                    dia.atTime(10 + i * 2, 0));
            Long turnoId = contexto.id(turno);
            if (i == 1 || i == 2) {
                contexto.turnos().confirmarTurno(turnoId);
            }
            if (i == 2) {
                try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                        "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                        "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"));
                        var em = fabrica.createEntityManager()) {
                    em.getTransaction().begin();
                    fijarInicio(em.find(Turno.class, turnoId), LocalDateTime.now().minusSeconds(1));
                    em.getTransaction().commit();
                }
                contexto.turnos().marcarAtendido(turnoId);
            }
            if (i == 3) {
                contexto.turnos().cancelarTurno(turnoId, LocalDateTime.now());
            } else if (i != 2) {
                turnosEsperados.add(contexto.turnos().consultarTurno(turnoId));
            }
        }

        refrescar();
        TableView<Opcion<Turno>> agenda = fx(() -> {
            @SuppressWarnings("unchecked")
            TableView<Opcion<Turno>> tabla = (TableView<Opcion<Turno>>) tabla("agenda-inicio");
            return tabla;
        });
        assertEquals(2, fx(() -> agenda.getItems().size()));
        for (int i = 0; i < turnosEsperados.size(); i++) {
            int indice = i;
            Turno turno = turnosEsperados.get(i);
            List<String> valores = fx(() -> {
                Opcion<Turno> fila = agenda.getItems().get(indice);
                return agenda.getColumns().stream()
                        .map(columna -> (String) columna.getCellObservableValue(fila).getValue())
                        .toList();
            });
            assertEquals(turno.getFechaHoraInicio().format(Componentes.FECHA_HORA), valores.get(0));
            assertEquals(turno.getMascota().getNombre(), valores.get(1));
            assertEquals(TurnosController.servicios(turno), valores.get(2));
            assertEquals("Sin asignar", valores.get(3));
            assertEquals(turno.getEstado().toString(), valores.get(4));
        }
    }

    @Test void clientesPermiteBuscarEditarContactoYConsultarMascotasPorPropietario() throws Exception {
        Cliente ana = contexto.clientes().registrarCliente(
                "Lucía", "Pérez", "30123456", "3764000000", "lucia@example.com");
        Cliente bruno = contexto.clientes().registrarCliente(
                "Bruno", "Díaz", "30987654", "3764555555", "bruno@example.com");
        contexto.clientes().registrarMascota(ana.getId(), "CLI-01", "Mora",
                Especie.PERRO, "Mestiza", LocalDate.now().minusYears(4));
        contexto.clientes().registrarMascota(ana.getId(), "CLI-02", "Nube",
                Especie.GATO, "", LocalDate.now().minusYears(2));
        contexto.clientes().darDeBajaMascota(ana.getId(), "CLI-02");
        contexto.clientes().registrarMascota(bruno.getId(), "CLI-03", "Tilo",
                Especie.PERRO, "", LocalDate.now().minusYears(1));
        refrescar();

        pulsar("nav-clientes");
        texto("buscar-clientes", "lucia@example.com");
        assertEquals(1, fx(() -> tabla("tabla-clientes").getItems().size()));
        fx(() -> { tabla("tabla-clientes").getSelectionModel().selectFirst(); return null; });
        assertTrue(fx(() -> {
            TableView<?> tabla = tabla("tabla-clientes");
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Cliente c
                            && c.getId().equals(ana.getId()))
                    .findFirst().orElseThrow();
            return fila.lookupAll(".table-action-button").size() == 3
                    && List.of("editar-cliente", "ver-mascotas-cliente",
                            "nueva-mascota-cliente").stream()
                            .allMatch(id -> fila.lookup("#" + id) instanceof Button boton
                                    && boton.getTooltip() != null);
        }), "Las tres acciones deben aparecer como iconos con tooltip en cada fila.");
        pulsarAccionCliente("30123456", "ver-mascotas-cliente");
        assertEquals(0, fx(() -> control("clientes-pestanas", TabPane.class)
                .getSelectionModel().getSelectedIndex()));

        @SuppressWarnings("unchecked")
        TableView<FichaMascota> tablaMascotas = fx(() -> (TableView<FichaMascota>) tabla("tabla-mascotas"));
        assertEquals(2, fx(() -> tablaMascotas.getItems().size()));
        assertTrue(fx(() -> tablaMascotas.getItems().stream()
                .allMatch(f -> f.clienteId().equals(ana.getId()))));
        fx(() -> {
            ComboBox<String> filtroEstado = control("estado-mascotas", ComboBox.class);
            filtroEstado.setValue("Inactivas");
            return null;
        });
        assertEquals(1, fx(() -> tablaMascotas.getItems().size()));
        assertFalse(fx(() -> tablaMascotas.getItems().get(0).mascota().estaActiva()));
        fx(() -> {
            ComboBox<String> filtroEstado = control("estado-mascotas", ComboBox.class);
            filtroEstado.setValue("Todas");
            return null;
        });
        pulsar("limpiar-filtro-propietario");
        assertEquals(3, fx(() -> tablaMascotas.getItems().size()));

        fx(() -> {
            control("clientes-pestanas", TabPane.class).getSelectionModel().select(1);
            return null;
        });
        texto("buscar-clientes", "");
        assertEquals(2, fx(() -> tabla("tabla-clientes").getItems().size()));
        fx(() -> {
            TableView<Cliente> tablaClientes = (TableView<Cliente>) tabla("tabla-clientes");
            tablaClientes.getItems().stream().filter(c -> c.getId().equals(ana.getId()))
                    .findFirst().ifPresent(tablaClientes.getSelectionModel()::select);
            return null;
        });
        assertFalse(fx(() -> control("nueva-mascota-cliente", Button.class).isDisabled()));
        pulsarAccionCliente("30123456", "nueva-mascota-cliente");
        assertEquals(ana.getId(), fx(() -> {
            ComboBox<Opcion<Cliente>> selectorPropietario =
                    control("mascota-propietario", ComboBox.class);
            return selectorPropietario.getValue().id();
        }));
        cerrarDialogo();

        pulsarAccionCliente("30123456", "editar-cliente");
        texto("cliente-telefono", "3764999999");
        texto("cliente-email", "lucia.actualizada@example.com");
        pulsar("guardar-formulario");
        esperarListo();
        Cliente actualizado = contexto.clientes().listarClientes().stream()
                .filter(c -> c.getId().equals(ana.getId())).findFirst().orElseThrow();
        assertEquals("3764999999", actualizado.getTelefono().orElseThrow());
        assertEquals("lucia.actualizada@example.com", actualizado.getEmail().orElseThrow());
    }

    @Test void accionesDeFilaMuestranElDetalleYEditanLaMascotaCorrespondiente() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "María", "López", "40123456", "3764000000", "");
        contexto.clientes().registrarMascota(cliente.getId(), "ROW-01", "Lila",
                Especie.GATO, "Siamés", LocalDate.now().minusYears(3));
        contexto.clientes().registrarMascota(cliente.getId(), "ROW-02", "Tango",
                Especie.PERRO, "Mestizo", LocalDate.now().minusYears(5));
        refrescar();
        pulsar("nav-clientes");

        assertEquals(8, fx(() -> tabla("tabla-mascotas").getColumns().size()));
        assertEquals("Acciones", fx(() ->
                tabla("tabla-mascotas").getColumns().get(7).getText()));
        pulsarAccionMascota("Tango", "ver-detalles-mascota");
        assertEquals("Tango", fx(() -> control("detalle-mascota-nombre", Label.class).getText()));
        assertTrue(fx(() -> control("detalle-mascota-dialog", DialogPane.class)
                .lookupAll(".label").stream().map(n -> ((Label) n).getText())
                .anyMatch(t -> t.equals("ROW-02"))));
        assertTrue(fx(() -> control("detalle-mascota-dialog", DialogPane.class)
                .lookupAll(".label").stream().map(n -> ((Label) n).getText())
                .anyMatch(t -> t.equals("López, María"))));
        pulsar("historial-mascota-detalle");
        assertTrue(fx(() -> control("historial-mascota", ComboBox.class)
                .getValue().toString().contains("ROW-02")));

        pulsar("nav-clientes");
        pulsarAccionMascota("Tango", "editar-mascota");
        assertEquals("Tango", fx(() -> control("mascota-nombre", TextField.class).getText()));
        assertEquals("ROW-02", fx(() -> control("mascota-ficha", TextField.class).getText()));
        cerrarDialogo();
        pulsarAccionMascotaConfirmando("Tango", "desactivar-mascota");
        esperarListo();
        List<Mascota> mascotasGuardadas = contexto.clientes().listarClientes().stream()
                .flatMap(c -> c.getMascotas().stream()).toList();
        assertTrue(mascotasGuardadas.stream()
                .filter(m -> m.getNumeroFicha().equals("ROW-02"))
                .noneMatch(Mascota::estaActiva));
        assertTrue(mascotasGuardadas.stream()
                .filter(m -> m.getNumeroFicha().equals("ROW-01"))
                .allMatch(Mascota::estaActiva));
    }

    @Test void turnosFiltraPorPropietarioYAccionesDeFilaUsanElTurnoCorrespondiente() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "María", "Turno", "50123456", "3764000000", "");
        contexto.clientes().registrarMascota(cliente.getId(), "TUR-01", "Paciente Uno",
                Especie.PERRO, "", LocalDate.now().minusYears(3));
        contexto.clientes().registrarMascota(cliente.getId(), "TUR-02", "Paciente Dos",
                Especie.GATO, "", LocalDate.now().minusYears(2));
        Opcion<Servicio> peluqueria = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Peluqueria).findFirst().orElseThrow();
        LocalDate dia = LocalDate.now().plusDays(3);
        contexto.turnos().registrarTurno(cliente.getId(), "TUR-01", null,
                List.of(new ServicioSolicitado(peluqueria.id(), null)), dia.atTime(9, 0));
        contexto.turnos().registrarTurno(cliente.getId(), "TUR-02", null,
                List.of(new ServicioSolicitado(peluqueria.id(), null)), dia.atTime(11, 0));
        refrescar();
        pulsar("nav-turnos");

        assertEquals(8, fx(() -> tabla("tabla-turnos").getColumns().size()));
        texto("buscar-turnos", "maría turno");
        assertEquals(2, fx(() -> tabla("tabla-turnos").getItems().size()));
        texto("buscar-turnos", "paciente dos");
        assertEquals(1, fx(() -> tabla("tabla-turnos").getItems().size()));
        texto("buscar-turnos", "");

        pulsarAccionTurno("Paciente Dos", "detalle-turno");
        assertTrue(fx(() -> {
            TableView<?> tabla = tabla("tabla-turnos");
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Opcion<?> opcion
                            && opcion.valor() instanceof Turno turno
                            && turno.getMascota().getNombre().equals("Paciente Dos"))
                    .findFirst().orElseThrow();
            long botonesAccion = fila.lookupAll(".table-action-button").size();
            return botonesAccion == 1
                    && fila.lookup("#detalle-turno") != null
                    && fila.lookup("#confirmar-turno") == null
                    && fila.lookup("#resultado-turno") == null
                    && fila.lookup("#vacuna-turno") == null
                    && fila.lookup("#atender-turno") == null
                    && fila.lookup("#cancelar-turno") == null;
        }), "La tabla debe conservar únicamente la acción de ver detalle.");
        assertTrue(fx(() -> control("detalle-turno-dialog", DialogPane.class)
                .lookupAll(".label").stream().map(n -> ((Label) n).getText())
                .anyMatch(t -> t.contains("Paciente Dos · TUR-02"))));
        assertTrue(fx(() -> control("detalle-turno-dialog", DialogPane.class)
                .lookupAll(".label").stream().map(n -> ((Label) n).getText())
                .anyMatch(t -> t.contains("María Turno"))));
        Stage detalle = fx(this::dialogStage);
        fx(() -> {
            detalle.fireEvent(new WindowEvent(detalle, WindowEvent.WINDOW_CLOSE_REQUEST));
            return null;
        });
        assertFalse(fx(detalle::isShowing), "La X debe cerrar el detalle.");
        pulsar("nav-clientes");
        assertTrue(fx(() -> control("clientes-pestanas", TabPane.class) != null),
                "La ventana principal debe recuperar interacción al cerrar el modal.");
        pulsar("nav-turnos");
        pulsarAccionTurno("Paciente Dos", "detalle-turno");
        Stage detalleEscape = fx(this::dialogStage);
        fx(() -> {
            Event.fireEvent(detalleEscape.getScene(), new KeyEvent(KeyEvent.KEY_PRESSED,
                    "", "", KeyCode.ESCAPE, false, false, false, false));
            return null;
        });
        assertFalse(fx(detalleEscape::isShowing), "Escape debe cerrar el detalle.");
        pulsarAccionTurno("Paciente Dos", "detalle-turno");
        Stage detalleAlCerrarAplicacion = fx(this::dialogStage);
        fx(() -> {
            ventana.fireEvent(new WindowEvent(ventana, WindowEvent.WINDOW_CLOSE_REQUEST));
            return null;
        });
        assertFalse(fx(detalleAlCerrarAplicacion::isShowing),
                "Cerrar la ventana propietaria debe cerrar el diálogo dependiente.");
        assertFalse(fx(ventana::isShowing),
                "La ventana principal debe poder completar su propio cierre.");
        fx(() -> {
            ventana.show();
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            return null;
        });

        pulsarAccionTurno("Paciente Dos", "confirmar-turno");
        esperarListo();
        List<Turno> turnos = contexto.turnos().listarTurnos();
        assertEquals(EstadoTurno.PENDIENTE, turnos.stream()
                .filter(t -> t.getMascota().getNumeroFicha().equals("TUR-01"))
                .findFirst().orElseThrow().getEstado());
        assertEquals(EstadoTurno.CONFIRMADO, turnos.stream()
                .filter(t -> t.getMascota().getNumeroFicha().equals("TUR-02"))
                .findFirst().orElseThrow().getEstado());
    }

    @Test void filtrosDeTurnosSeReorganizanAlReducirLaVentana() throws Exception {
        pulsar("nav-turnos");
        long filas = fx(() -> {
            ventana.setWidth(1000);
            ventana.setHeight(680);
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            return control("filtros-turnos", FlowPane.class).getChildren().stream()
                    .map(n -> Math.round(n.getLayoutY()))
                    .distinct()
                    .count();
        });

        assertTrue(filas > 1, "Los filtros deben ocupar más de una fila si falta ancho.");
        capturar("turnos-1000");
    }

    @Test void cancelarTurnoDesdeElDetalleConservaLaConfirmacionExistente() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "Ana", "Ruiz", "30123458", "3764000000", "");
        contexto.clientes().registrarMascota(cliente.getId(), "CAN-01", "Tilo",
                Especie.PERRO, "", LocalDate.now().minusYears(2));
        Opcion<Servicio> peluqueria = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Peluqueria).findFirst().orElseThrow();
        Turno turno = contexto.turnos().registrarTurno(cliente.getId(), "CAN-01", null,
                List.of(new ServicioSolicitado(peluqueria.id(), null)),
                LocalDate.now().plusDays(4).atTime(10, 0));
        Long idTurno = contexto.id(turno);
        refrescar();
        pulsar("nav-turnos");
        seleccionarFila("tabla-turnos", 0);

        fx(() -> {
            TableRow<?> fila = tabla("tabla-turnos").lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Opcion<?> opcion
                            && opcion.id().equals(idTurno))
                    .findFirst().orElseThrow();
            ((Button) fila.lookup("#detalle-turno")).fire();
            Button cancelar = (Button) control("detalle-turno-dialog", DialogPane.class)
                    .lookup("#cancelar-turno");
            assertNotNull(cancelar);
            assertTrue(cancelar.isVisible());
            Platform.runLater(cancelar::fire);
            return null;
        });

        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < limite && !fx(this::hayConfirmacionAbierta)) {
            Thread.sleep(25);
        }
        assertTrue(fx(this::hayConfirmacionAbierta),
                "La acción de cancelar debe conservar su confirmación.");
        fx(() -> {
            DialogPane alerta = ventanasDialogo().stream()
                    .filter(p -> p.getButtonTypes().contains(ButtonType.OK))
                    .findFirst().orElseThrow();
            ((Button) alerta.lookupButton(ButtonType.OK)).fire();
            return null;
        });
        esperarListo();
        assertEquals(EstadoTurno.CANCELADO,
                contexto.turnos().consultarTurno(idTurno).getEstado());
    }

    @Test void distribucionDelHistorialSeAdaptaAlAnchoDeLaVentana() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "Mara", "Gómez", "30123456", "3764000000", "");
        contexto.clientes().registrarMascota(cliente.getId(), "LAY-01", "Lila",
                Especie.GATO, "Siamés", LocalDate.now().minusYears(3));
        refrescar();
        pulsar("nav-historial");

        for (double[] dimensiones : List.of(
                new double[] {1280, 820}, new double[] {1000, 680})) {
            List<Boolean> distribucion = fx(() -> {
                ventana.setWidth(dimensiones[0]);
                ventana.setHeight(dimensiones[1]);
                Parent raiz = ventana.getScene().getRoot();
                raiz.applyCss();
                raiz.layout();
                Node lateral = raiz.lookup(".sidebar");
                Node centro = control("contenido", Node.class);
                Bounds limitesLateral = lateral.localToScene(lateral.getBoundsInLocal());
                Bounds limitesCentro = centro.localToScene(centro.getBoundsInLocal());
                ComboBox<?> selector = control("historial-mascota", ComboBox.class);
                Label etiquetaMascota = (Label) selector.getParent().lookup(".field-label");
                FlowPane ficha = (FlowPane) control("historial-ficha", Parent.class)
                        .lookup(".medical-patient-card");
                ficha.applyCss();
                ficha.layout();
                return List.of(
                        limitesLateral.getMaxX() <= limitesCentro.getMinX() + 1,
                        etiquetaMascota.getWidth() >= 60,
                        flujoSinDesbordes(ficha));
            });
            assertTrue(distribucion.get(0),
                    "El contenido central no debe superponerse al panel lateral.");
            assertTrue(distribucion.get(1),
                    "La etiqueta del selector debe conservar un ancho legible.");
            assertTrue(distribucion.get(2),
                    "Los datos del paciente y propietario deben reubicarse sin desbordarse.");
            capturar("historial-" + (int) dimensiones[0]);
        }
    }

    @Test void formulariosSeDimensionanAlContenidoYNuevoTurnoPermiteDesplazamiento()
            throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente(
                "Julia", "López", "30123457", "3764000000", "julia@example.com");
        contexto.clientes().registrarMascota(cliente.getId(), "FORM-01", "Milo",
                Especie.PERRO, "Mestizo", LocalDate.now().minusYears(2));
        refrescar();
        fx(() -> {
            ventana.setWidth(1000);
            ventana.setHeight(680);
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            return null;
        });
        pulsar("nav-clientes");
        fx(() -> {
            control("clientes-pestanas", TabPane.class).getSelectionModel().select(1);
            tabla("tabla-clientes").getSelectionModel().selectFirst();
            return null;
        });
        pulsar("editar-cliente");
        double[] formularioCorto = fx(() -> medidasFormulario(false));
        capturar(fx(this::dialogStage), "formulario-corto-1000");
        cerrarDialogo();

        pulsar("nav-turnos");
        pulsar("nuevo-turno");
        double[] formularioLargo = fx(() -> medidasFormulario(true));
        capturar(fx(this::dialogStage), "nuevo-turno-1000");
        cerrarDialogo();

        assertTrue(formularioCorto[0] < formularioLargo[0],
                "El formulario corto debe ocupar menos alto que Nuevo turno.");
        assertTrue(formularioLargo[1] > formularioLargo[2],
                "Nuevo turno debe poder desplazarse verticalmente.");
        assertTrue(formularioLargo[3] > 0,
                "La rueda debe desplazar el contenido de Nuevo turno.");
        assertEquals(1, formularioCorto[4],
                "Guardar y Cancelar deben permanecer accesibles fuera del scroll.");
        assertEquals(1, formularioLargo[4],
                "Guardar y Cancelar deben permanecer accesibles fuera del scroll.");
    }

    @Test void registraCorrigeAtiendeYSeparaElHistorialPorMascota() throws Exception {
        pulsar("nav-clientes");
        pulsar("nuevo-cliente");
        texto("cliente-nombre", "Ana");
        texto("cliente-apellido", "Pérez");
        texto("cliente-dni", "30123456");
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(0, contexto.clientes().listarClientes().size());
        assertTrue(fx(() -> existe("cliente-nombre")), "El formulario debe conservarse ante un error.");
        texto("cliente-telefono", "+54 376 4123456");
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(1, contexto.clientes().listarClientes().size());

        crearMascotaDesdeFormulario("HC-001", "Milo");
        crearMascotaDesdeFormulario("HC-002", "Olivia");
        assertEquals(2, fx(() -> tabla("tabla-mascotas").getItems().size()));
        fx(() -> {
            TableView<?> tabla = tabla("tabla-mascotas");
            tabla.getSortOrder().add((TableColumn) tabla.getColumns().get(1));
            tabla.sort();
            return null;
        });
        texto("buscar-mascotas", "milo");
        assertEquals(1, fx(() -> tabla("tabla-mascotas").getItems().size()));
        capturar("clientes-mascotas");

        pulsar("nav-turnos");
        pulsar("nuevo-turno");
        seleccionar("turno-mascota", o -> o.toString().contains("HC-001"));
        seleccionarServicio(ConsultaMedica.class);
        pulsar("turno-agregar-servicio");
        seleccionarServicio(Guarderia.class);
        texto("turno-observaciones", "Retiro por la propietaria");
        pulsar("turno-agregar-servicio");
        assertTrue(fx(() -> control("turno-resumen", TextArea.class).getText().contains("09:30")),
                "La guardería debe comenzar al terminar la consulta.");
        seleccionarPrimero("turno-veterinario");
        fx(() -> { control("turno-fecha", DatePicker.class).setValue(LocalDate.now().plusDays(3)); return null; });
        pulsar("guardar-formulario");
        esperarListo();
        Opcion<Turno> opcion = contexto.turnos().listarOpcionesTurnos().get(0);
        assertEquals(EstadoTurno.PENDIENTE, opcion.valor().getEstado());
        assertEquals(270, opcion.valor().calcularDuracionTotal());
        assertEquals("Retiro por la propietaria", opcion.valor().getDetalles().get(1).getObservaciones().orElseThrow());
        seleccionarFila("tabla-turnos", 0);
        pulsar("confirmar-turno");
        esperarListo();
        seleccionarFila("tabla-turnos", 0);
        pulsarAccionTurno("Milo", "detalle-turno");
        assertFalse(fx(() -> accionTurnoVisible("resultado-turno")));
        assertFalse(fx(() -> accionTurnoVisible("atender-turno")));
        cerrarDialogo();
        try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"))) {
            transcurrirReserva(fabrica, opcion.id());
        }
        refrescar();
        seleccionarFila("tabla-turnos", 0);
        pulsarAccionTurno("Milo", "resultado-turno");
        textoArea("consulta-diagnostico", "Sin alteraciones");
        textoArea("consulta-tratamiento", "Control anual");
        pulsar("guardar-formulario");
        esperarListo();
        seleccionarFila("tabla-turnos", 0);
        pulsar("atender-turno");
        esperarListo();
        assertEquals(EstadoTurno.ATENDIDO, contexto.turnos().consultarTurno(opcion.id()).getEstado());
        capturar("turnos");

        pulsar("nav-historial");
        seleccionar("historial-mascota", o -> o.toString().contains("HC-001"));
        assertTrue(fx(() -> textosHistorial().contains("Sin alteraciones")));
        capturar("historial");
        seleccionar("historial-mascota", o -> o.toString().contains("HC-002"));
        assertFalse(fx(() -> textosHistorial().contains("Sin alteraciones")));
        assertTrue(fx(() -> textosHistorial().contains("Sin atenciones")));

        try (var otra = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"))) {
            Turno guardado = new ServicioTurnos(otra).consultarTurno(opcion.id());
            assertEquals("Sin alteraciones", guardado.getDetalles().get(0).getDiagnostico().orElseThrow());
        }
    }

    @Test void registraVacunasDirectasYConTurnoSinDuplicarUnaDosisVigente() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Laura", "Gómez", "12345", "3764000000", "");
        contexto.clientes().registrarMascota(cliente.getId(), "V-01", "Luna", Especie.GATO, "", LocalDate.now().minusYears(3));
        contexto.clientes().registrarMascota(cliente.getId(), "V-02", "Sol", Especie.PERRO, "", LocalDate.now().minusYears(2));
        refrescar();
        pulsar("nav-vacunaciones");
        pulsar("registrar-vacunacion");
        seleccionarPrimero("vacunacion-veterinario");
        seleccionarPrimero("vacunacion-vacuna");
        assertTrue(fx(() -> control("vacunacion-proxima-dosis", Label.class).getText()
                .contains(LocalDate.now().plusMonths(12).format(Componentes.FECHA))));
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(1, contexto.vacunaciones().listarAplicaciones().size());
        assertEquals(1, fx(() -> tabla("tabla-vacunaciones").getItems().size()));
        assertEquals("1", fx(() -> control("vacunaciones-al-dia", Label.class).getText()));
        assertEquals(1, fx(() -> {
            ComboBox filtro = control("filtro-estado-vacunas", ComboBox.class);
            filtro.setValue("Al día");
            return tabla("tabla-vacunaciones").getItems().size();
        }));
        assertEquals(0, fx(() -> {
            ComboBox filtro = control("filtro-estado-vacunas", ComboBox.class);
            filtro.setValue("Vencida");
            return tabla("tabla-vacunaciones").getItems().size();
        }));
        assertEquals("No hay vacunaciones que coincidan con los filtros.",
                fx(() -> ((Label) tabla("tabla-vacunaciones").getPlaceholder()).getText()));
        fx(() -> {
            ComboBox filtro = control("filtro-estado-vacunas", ComboBox.class);
            filtro.setValue("Todos los estados");
            return null;
        });
        capturar("vacunaciones");
        pulsar("nav-historial");
        seleccionar("historial-mascota", o -> o.toString().contains("V-01"));
        assertEquals(1, fx(() -> {
            String texto = textosHistorial();
            return texto.split("Vacunación ·", -1).length - 1;
        }));
        pulsar("nav-vacunaciones");
        pulsar("registrar-vacunacion");
        seleccionarPrimero("vacunacion-veterinario");
        seleccionarPrimero("vacunacion-vacuna");
        pulsar("guardar-formulario");
        esperarListo();
        assertTrue(fx(() -> existe("vacunacion-vacuna")));
        assertEquals(1, contexto.vacunaciones().listarAplicaciones().size());
        cerrarDialogo();

        Opcion<Servicio> vacunacion = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Vacunacion).findFirst().orElseThrow();
        Long veterinarioId = contexto.catalogos().listarVeterinarios().get(0).id();
        Turno turno = contexto.turnos().registrarTurno(cliente.getId(), "V-02", veterinarioId,
                List.of(new ServicioSolicitado(vacunacion.id(), null)), LocalDate.now().plusDays(4).atTime(10, 0));
        Long id = contexto.id(turno);
        contexto.turnos().confirmarTurno(id);
        refrescar();
        pulsar("nav-turnos");
        seleccionarFila("tabla-turnos", 0);
        pulsarAccionTurno("Sol", "detalle-turno");
        assertFalse(fx(() -> accionTurnoVisible("vacuna-turno")));
        cerrarDialogo();
        try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"))) {
            transcurrirReserva(fabrica, id);
        }
        refrescar();
        seleccionarFila("tabla-turnos", 0);
        pulsar("vacuna-turno");
        assertTrue(fx(() -> control("vacunacion-mascota", ComboBox.class).isDisabled()));
        assertTrue(fx(() -> control("vacunacion-veterinario", ComboBox.class).isDisabled()));
        seleccionarPrimero("vacunacion-vacuna");
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(2, contexto.vacunaciones().listarAplicaciones().size());
        AplicacionVacuna vinculada = contexto.turnos().consultarTurno(id).getDetalles().get(0).getAplicacionVacuna().orElseThrow();
        assertEquals("V-02", vinculada.getMascota().getNumeroFicha());
        assertEquals(veterinarioId, contexto.id(vinculada.getVeterinario()));
    }

    @Test void seleccionaIngresoYRetiroYCalculaLaEstadiaSinPedirMinutos() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Ana", "Pérez", "123", "123456", "");
        contexto.clientes().registrarMascota(cliente.getId(), "HG-1", "Milo", Especie.PERRO, "",
                LocalDate.now().minusYears(3));
        refrescar();
        pulsar("nav-turnos");
        pulsar("nuevo-turno");
        seleccionarPrimero("turno-mascota");
        seleccionarHora(9, 0);
        seleccionarServicio(Guarderia.class);
        assertTrue(fx(() -> control("turno-duracion-guarderia", Label.class).isVisible()));
        assertEquals(8, fx(() -> ((SpinnerValueFactory.IntegerSpinnerValueFactory)
                control("turno-hora-horas", Spinner.class).getValueFactory()).getMin()));
        assertEquals(20, fx(() -> ((SpinnerValueFactory.IntegerSpinnerValueFactory)
                control("turno-hora-horas", Spinner.class).getValueFactory()).getMax()));
        seleccionarRetiroGuarderia(9, 0);
        pulsar("turno-agregar-servicio");
        assertEquals(0, fx(() -> control("turno-prestaciones", ListView.class).getItems().size()));
        assertTrue(fx(() -> control("turno-error-servicio", Label.class).getText().contains("posterior al ingreso")));
        seleccionarRetiroGuarderia(14, 0);
        assertEquals("Estadía: 5 h", fx(() -> control("turno-duracion-guarderia", Label.class).getText()));
        pulsar("turno-agregar-servicio");
        seleccionarHora(10, 0);
        assertEquals("Estadía: 4 h", fx(() -> control("turno-duracion-guarderia", Label.class).getText()));
        assertEquals(14, fx(() -> control("turno-retiro-guarderia-horas", Spinner.class).getValue()));
        // El retiro se puede corregir después de agregar el servicio y se refleja al guardar.
        seleccionarRetiroGuarderia(21, 45);
        assertEquals(0, fx(() -> control("turno-retiro-guarderia-minutos", Spinner.class).getValue()));
        seleccionarRetiroGuarderia(14, 30);
        seleccionarHora(20, 0);
        pulsar("guardar-formulario");
        esperarListo();
        assertTrue(contexto.turnos().listarTurnos().isEmpty());
        assertTrue(fx(() -> existe("turno-mascota")), "El formulario se conserva para corregir el retiro.");
        seleccionarHora(7, 0);
        assertEquals(8, fx(() -> control("turno-hora-horas", Spinner.class).getValue()));
        seleccionarHora(10, 0);
        assertEquals("Estadía: 4 h 30 min", fx(() -> control("turno-duracion-guarderia", Label.class).getText()));
        assertTrue(fx(() -> control("turno-resumen", TextArea.class).getText().contains("14:30")));
        assertFalse(fx(() -> control("turno-resumen", TextArea.class).getText().contains("270 min")));
        capturar(dialogStage(), "guarderia-ingreso-retiro");
        pulsar("guardar-formulario");
        esperarListo();
        Turno guardado = contexto.turnos().listarTurnos().get(0);
        assertEquals(270, guardado.getDetalles().get(0).getDuracionMinutos());
        assertEquals(guardado.getFechaHoraInicio().toLocalDate().atTime(14, 30), guardado.calcularFechaHoraFin());
        assertTrue(guardado.getVeterinario().isEmpty());
        assertTrue(fx(() -> textoCelda("tabla-turnos", 0, 0).contains("4 h 30 min")));
    }

    @Test void calculaElIngresoTrasLaConsultaYConservaElRetiroAlReordenar() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Ana", "Pérez", "123", "123456", "");
        for (int i = 1; i <= 2; i++) contexto.clientes().registrarMascota(cliente.getId(), "HG-" + i,
                "Mascota " + i, Especie.PERRO, "", LocalDate.now().minusYears(3));
        refrescar();
        pulsar("nav-turnos");
        pulsar("nuevo-turno");
        seleccionar("turno-mascota", o -> o.toString().contains("(HG-1)"));
        seleccionarHora(9, 0);
        seleccionarServicio(ConsultaMedica.class);
        pulsar("turno-agregar-servicio");
        seleccionarServicio(Guarderia.class);
        seleccionarRetiroGuarderia(14, 0);
        assertTrue(fx(() -> control("turno-ingreso-guarderia", Label.class).getText().contains("09:30")));
        assertEquals("Estadía: 4 h 30 min", fx(() -> control("turno-duracion-guarderia", Label.class).getText()));
        pulsar("turno-agregar-servicio");
        pulsar("turno-subir-servicio");
        assertTrue(fx(() -> control("turno-ingreso-guarderia", Label.class).getText().contains("09:00")));
        assertEquals("Estadía: 5 h", fx(() -> control("turno-duracion-guarderia", Label.class).getText()));
        pulsar("turno-bajar-servicio");
        assertTrue(fx(() -> control("turno-ingreso-guarderia", Label.class).getText().contains("09:30")));
        assertEquals(14, fx(() -> control("turno-retiro-guarderia-horas", Spinner.class).getValue()));
        seleccionarPrimero("turno-veterinario");
        capturar(dialogStage(), "consulta-y-guarderia");
        pulsar("guardar-formulario");
        esperarListo();
        Turno turno = contexto.turnos().listarTurnos().get(0);
        assertEquals(270, turno.getDetalles().get(1).getDuracionMinutos());
        assertEquals(300, turno.calcularDuracionTotal());
        assertEquals(turno.getFechaHoraInicio().toLocalDate().atTime(14, 0), turno.calcularFechaHoraFin());
        Opcion<Servicio> consulta = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof ConsultaMedica).findFirst().orElseThrow();
        assertDoesNotThrow(() -> contexto.turnos().registrarTurno(cliente.getId(), "HG-2",
                contexto.id(turno.getVeterinario().orElseThrow()),
                List.of(new ServicioSolicitado(consulta.id(), null)), turno.getFechaHoraInicio().plusMinutes(30)),
                "La guardería no debe ocupar el tiempo del veterinario.");
    }

    @Test void consultaMascotasInactivasYUsaDisponibilidadRealDeGuarderia() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Ana", "Ruiz", "999", "3764000000", "");
        Opcion<Servicio> guarderia = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Guarderia).findFirst().orElseThrow();
        LocalDate dia = LocalDate.now().plusDays(5);
        for (int i = 0; i < 11; i++) {
            String ficha = "G-" + i;
            contexto.clientes().registrarMascota(cliente.getId(), ficha, "Mascota " + i,
                    Especie.PERRO, "", LocalDate.now().minusYears(1));
            if (i < 10) contexto.turnos().registrarTurno(cliente.getId(), ficha, null,
                    List.of(new ServicioSolicitado(guarderia.id(), 60)), dia.atTime(14, 0));
        }
        refrescar();
        pulsar("nav-turnos");
        pulsar("nuevo-turno");
        seleccionar("turno-mascota", o -> o.toString().contains("(G-10)"));
        fx(() -> { control("turno-fecha", DatePicker.class).setValue(dia); return null; });
        seleccionarHora(14, 0);
        seleccionarServicio(Guarderia.class);
        seleccionarRetiroGuarderia(15, 0);
        pulsar("turno-agregar-servicio");
        pulsar("guardar-formulario");
        esperarListo();
        assertTrue(fx(() -> existe("turno-mascota")));
        assertEquals(10, contexto.turnos().listarTurnos().size());
        seleccionarHora(15, 0);
        seleccionarRetiroGuarderia(16, 0);
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(11, contexto.turnos().listarTurnos().size(), "Un intervalo contiguo debe reutilizar el cupo.");
        contexto.clientes().darDeBajaMascota(cliente.getId(), "G-10");
        refrescar();
        pulsar("nav-historial");
        seleccionar("historial-mascota", o -> o.toString().contains("(G-10)"));
        assertTrue(fx(() -> control("historial-ficha", Parent.class).lookupAll(".label").stream()
                .map(n -> ((Label) n).getText())
                .anyMatch(texto -> texto.contains("Mascota inactiva"))));
        pulsar("nav-vacunaciones");
        pulsar("registrar-vacunacion");
        assertFalse(fx(() -> {
            ComboBox<?> selector = control("vacunacion-mascota", ComboBox.class);
            return selector.getItems().stream()
                    .map(FichaMascota.class::cast)
                    .anyMatch(ficha -> ficha.mascota().getNumeroFicha().equals("G-10"));
        }));
        cerrarDialogo();
        pulsar("nav-catalogos");
        assertEquals(4, fx(() -> tabla("catalogo-servicios").getItems().size()));
        capturar("catalogos");
    }

    @Test void configuracionConsultaLosCatalogosRealesYPermiteFiltrar() throws Exception {
        List<Opcion<Veterinario>> veterinarios = contexto.catalogos().listarVeterinarios();
        List<Opcion<Servicio>> servicios = contexto.catalogos().listarServicios();
        List<Opcion<Vacuna>> vacunas = contexto.catalogos().listarVacunas();

        pulsar("nav-catalogos");
        assertEquals("Configuración",
                fx(() -> control("nav-catalogos", ToggleButton.class).getText()));
        assertTrue(fx(() -> control("nav-catalogos", ToggleButton.class).isSelected()));
        assertEquals(veterinarios.size(), fx(() -> tabla("catalogo-veterinarios").getItems().size()));
        assertEquals(servicios.size(), fx(() -> tabla("catalogo-servicios").getItems().size()));
        assertEquals(vacunas.size(), fx(() -> tabla("catalogo-vacunas").getItems().size()));
        assertEquals(Integer.toString(veterinarios.size()),
                fx(() -> control("configuracion-cantidad-veterinarios", Label.class).getText()));
        assertEquals(Integer.toString(servicios.size()),
                fx(() -> control("configuracion-cantidad-servicios", Label.class).getText()));
        assertEquals(Integer.toString(vacunas.size()),
                fx(() -> control("configuracion-cantidad-vacunas", Label.class).getText()));
        assertEquals(4, servicios.size());
        double[] anchosTablaServicio = new double[2];
        double[] anchosVentana = {1280, 1000};
        for (int i = 0; i < anchosVentana.length; i++) {
            double ancho = anchosVentana[i];
            fx(() -> {
                ventana.setWidth(ancho);
                ventana.setHeight(ancho == 1280 ? 820 : 680);
                return null;
            });
            Thread.sleep(100);
            anchosTablaServicio[i] = fx(() -> {
                Parent raiz = ventana.getScene().getRoot();
                raiz.applyCss();
                raiz.layout();
                TableView<?> tabla = tabla("catalogo-servicios");
                tabla.applyCss();
                tabla.layout();
                double sumaColumnas = tabla.getColumns().stream()
                        .mapToDouble(TableColumn::getWidth).sum();
                double anchoTabla = tabla.getWidth();
                assertTrue(sumaColumnas <= tabla.getWidth() + 2,
                        "Las columnas deben mantenerse dentro del ancho de la tabla "
                                + "(suma: " + sumaColumnas + ", tabla: "
                                + tabla.getWidth() + ", columnas: "
                                + tabla.getColumns().stream()
                                        .map(TableColumn::getWidth).toList()
                                + ", ventana: " + ventana.getWidth() + ").");
                return anchoTabla;
            });
        }
        fx(() -> {
            assertEquals(javafx.geometry.Pos.CENTER_RIGHT,
                    ((Label) tabla("catalogo-servicios").getColumns().get(1)
                            .getGraphic()).getAlignment());
            assertEquals(javafx.geometry.Pos.CENTER_RIGHT,
                    ((Label) tabla("catalogo-servicios").getColumns().get(2)
                            .getGraphic()).getAlignment());
            assertEquals(javafx.geometry.Pos.CENTER,
                    ((Label) tabla("catalogo-servicios").getColumns().get(3)
                            .getGraphic()).getAlignment());
            return null;
        });
        assertTrue(anchosTablaServicio[0] > anchosTablaServicio[1],
                "La tabla de Servicios debe adaptarse al ancho disponible (1280: "
                        + anchosTablaServicio[0] + ", 1000: " + anchosTablaServicio[1] + ").");

        if (!veterinarios.isEmpty()) {
            Veterinario veterinario = veterinarios.get(0).valor();
            assertEquals(veterinario.getNombre() + " " + veterinario.getApellido(),
                    fx(() -> textoCelda("catalogo-veterinarios", 0, 0)));
            assertEquals(veterinario.getMatricula(),
                    fx(() -> textoCelda("catalogo-veterinarios", 0, 1)));
        }
        Servicio servicio = servicios.get(0).valor();
        assertEquals(servicio.getNombre(), fx(() -> textoCelda("catalogo-servicios", 0, 0)));
        assertEquals(servicio.getDuracionMinutos() + " min",
                fx(() -> textoCelda("catalogo-servicios", 0, 1)));
        assertEquals(Componentes.dinero(servicio.calcularImporte()),
                fx(() -> textoCelda("catalogo-servicios", 0, 2)));
        if (!vacunas.isEmpty()) {
            Vacuna vacuna = vacunas.get(0).valor();
            assertEquals(vacuna.getNombreComercial(),
                    fx(() -> textoCelda("catalogo-vacunas", 0, 0)));
            assertEquals(vacuna.getEnfermedadQuePreviene(),
                    fx(() -> textoCelda("catalogo-vacunas", 0, 1)));
            assertEquals(vacuna.getPeriodicidadMeses() + " meses",
                    fx(() -> textoCelda("catalogo-vacunas", 0, 2)));
        }

        texto("buscar-veterinarios", "sin-coincidencias");
        texto("buscar-servicios", "sin-coincidencias");
        texto("buscar-vacunas", "sin-coincidencias");
        assertEquals("No hay veterinarios que coincidan con la búsqueda.",
                fx(() -> ((Label) tabla("catalogo-veterinarios").getPlaceholder()).getText()));
        assertEquals("No hay servicios que coincidan con la búsqueda.",
                fx(() -> ((Label) tabla("catalogo-servicios").getPlaceholder()).getText()));
        assertEquals("No hay vacunas que coincidan con la búsqueda.",
                fx(() -> ((Label) tabla("catalogo-vacunas").getPlaceholder()).getText()));
        assertTrue(fx(() -> tabla("catalogo-veterinarios").getItems().isEmpty()));
        assertTrue(fx(() -> tabla("catalogo-servicios").getItems().isEmpty()));
        assertTrue(fx(() -> tabla("catalogo-vacunas").getItems().isEmpty()));
        assertTrue(fx(() -> List.of("catalogo-veterinarios", "catalogo-servicios",
                "catalogo-vacunas").stream().allMatch(id -> {
                    Parent tarjeta = (Parent) tabla(id).getParent();
                    return tarjeta.getStyleClass().contains("catalog-card");
                })), "Las tres tarjetas de catálogos deben usar padding interno.");

        assertEquals(30, fx(() -> control("dias-alerta-vacunas", Spinner.class)
                .getValueFactory().getValue()));
        fx(() -> {
            Spinner<Integer> dias = control("dias-alerta-vacunas", Spinner.class);
            SpinnerValueFactory.IntegerSpinnerValueFactory rangoDias =
                    (SpinnerValueFactory.IntegerSpinnerValueFactory) dias.getValueFactory();
            assertTrue(dias.isEditable());
            assertEquals(1, rangoDias.getMin());
            assertEquals(365, rangoDias.getMax());
            dias.getEditor().replaceText(0, dias.getEditor().getLength(), "1x7");
            assertFalse(dias.getEditor().getText().contains("x"));
            dias.getEditor().setText("999");
            dias.commitValue();
            assertEquals(365, dias.getValue());
            dias.getEditor().setText("17");
            dias.commitValue();
            assertEquals(17, dias.getValue());
            return null;
        });
        pulsar("aplicar-dias-alerta");
        esperarListo();
        assertEquals(17, principal.diasAlerta());
        pulsar("nav-vacunaciones");
        assertFalse(fx(() -> existe("dias-alerta-vacunas")),
                "La configuración del plazo debe estar en Configuración, no en Vacunaciones.");
    }

    @Test void editarPrecioDesdeConfiguracionPermiteCancelarValidarYGuardar()
            throws Exception {
        Servicio servicio = contexto.catalogos().listarServicios().stream()
                .filter(opcion -> opcion.valor() instanceof ConsultaMedica)
                .findFirst().orElseThrow().valor();
        Long servicioId = contexto.id(servicio);
        BigDecimal precioAnterior = servicio.calcularImporte();
        String nombreServicio = servicio.getNombre();

        pulsar("nav-catalogos");
        pulsarAccionServicio(nombreServicio, "editar-precio-servicio");
        Stage editorCancelado = fx(this::dialogStage);
        assertEquals("Editar precio del servicio", fx(editorCancelado::getTitle));
        assertTrue(fx(() -> editorCancelado.getScene().getRoot().lookupAll(".label").stream()
                .filter(Label.class::isInstance)
                .map(Label.class::cast)
                .anyMatch(label -> label.getText().equals("Servicio: " + nombreServicio))));
        assertEquals(Componentes.dinero(precioAnterior),
                fx(() -> control("servicio-precio-actual", Label.class).getText()));
        assertEquals(precioAnterior.toPlainString(),
                fx(() -> control("servicio-precio-nuevo", TextField.class).getText()));
        fx(() -> {
            DialogPane panel = (DialogPane) editorCancelado.getScene().getRoot();
            ((Button) panel.lookupButton(ButtonType.CANCEL)).fire();
            return null;
        });
        assertFalse(fx(editorCancelado::isShowing));
        assertEquals(0, precioAnterior.compareTo(precioCatalogo(servicioId)));

        pulsarAccionServicio(nombreServicio, "editar-precio-servicio");
        Stage editor = fx(this::dialogStage);
        texto("servicio-precio-nuevo", "importe inválido");
        pulsar("guardar-formulario");
        assertTrue(fx(editor::isShowing),
                "Un importe inválido debe dejar abierto el modal.");
        assertTrue(fx(() -> mensajeErrorFormulario(editor)
                .contains("importe válido")));

        texto("servicio-precio-nuevo", "-1");
        pulsar("guardar-formulario");
        esperarListo();
        assertTrue(fx(editor::isShowing),
                "El rechazo del dominio debe dejar abierto el modal.");
        assertTrue(fx(() -> mensajeErrorFormulario(editor)
                .contains("no puede ser negativo")));
        assertEquals(0, precioAnterior.compareTo(precioCatalogo(servicioId)));

        BigDecimal precioNuevo = new BigDecimal("25000.75");
        texto("servicio-precio-nuevo", "25000,75");
        pulsar("guardar-formulario");
        esperarListo();
        assertFalse(fx(editor::isShowing));
        assertEquals(0, precioNuevo.compareTo(precioCatalogo(servicioId)));
        assertEquals(Componentes.dinero(precioNuevo),
                fx(() -> textoCelda("catalogo-servicios",
                        indiceServicio(servicioId), 2)));
    }

    @Test void placeholdersYSelectoresDeHoraOrientanLaEntrada() throws Exception {
        pulsar("nav-clientes");
        pulsar("nuevo-cliente");
        assertEquals("Nombre", fx(() -> control("cliente-nombre", TextField.class).getPromptText()));
        assertEquals("Apellido", fx(() -> control("cliente-apellido", TextField.class).getPromptText()));
        assertEquals("Ej.: 30123456",
                fx(() -> control("cliente-dni", TextField.class).getPromptText()));
        assertEquals("nombre@ejemplo.com",
                fx(() -> control("cliente-email", TextField.class).getPromptText()));
        cerrarDialogo();

        Cliente cliente = contexto.clientes().registrarCliente(
                "Mara", "Gómez", "30123457", "3764000000", "");
        refrescar();
        pulsar("nav-clientes");
        pulsar("nueva-mascota");
        assertEquals("Ej.: HC-001",
                fx(() -> control("mascota-ficha", TextField.class).getPromptText()));
        assertEquals("Nombre de la mascota",
                fx(() -> control("mascota-nombre", TextField.class).getPromptText()));
        assertEquals("Ej.: Mestizo",
                fx(() -> control("mascota-raza", TextField.class).getPromptText()));
        assertEquals("dd/mm/aaaa",
                fx(() -> control("mascota-nacimiento", DatePicker.class).getPromptText()));
        cerrarDialogo();

        contexto.clientes().registrarMascota(cliente.getId(), "PH-01", "Lila",
                Especie.GATO, "", LocalDate.now().minusYears(2));
        refrescar();
        pulsar("nav-turnos");
        assertTrue(fx(() -> control("buscar-turnos", TextField.class).getPromptText()
                .contains("mascota, ficha o propietario")));
        pulsar("nuevo-turno");
        int[] rangoHora = fx(() -> {
            Spinner<Integer> horas = control("turno-hora-horas", Spinner.class);
            Spinner<Integer> minutos = control("turno-hora-minutos", Spinner.class);
            SpinnerValueFactory.IntegerSpinnerValueFactory rangoHoras =
                    (SpinnerValueFactory.IntegerSpinnerValueFactory) horas.getValueFactory();
            SpinnerValueFactory.IntegerSpinnerValueFactory rangoMinutos =
                    (SpinnerValueFactory.IntegerSpinnerValueFactory) minutos.getValueFactory();
            assertTrue(horas.isEditable());
            assertTrue(minutos.isEditable());
            assertEquals(0, rangoHoras.getMin());
            assertEquals(23, rangoHoras.getMax());
            assertEquals(0, rangoMinutos.getMin());
            assertEquals(59, rangoMinutos.getMax());
            assertEquals("09", horas.getEditor().getText());
            assertEquals("00", minutos.getEditor().getText());
            horas.getEditor().setText("99");
            horas.commitValue();
            minutos.getEditor().setText("99");
            minutos.commitValue();
            horas.getEditor().replaceText(0, horas.getEditor().getLength(), "1x");
            assertFalse(horas.getEditor().getText().contains("x"));
            return new int[] {horas.getValue(), minutos.getValue()};
        });
        assertEquals(LocalTime.of(23, 59), LocalTime.of(rangoHora[0], rangoHora[1]));
        cerrarDialogo();
        pulsar("nav-vacunaciones");
        assertTrue(fx(() -> control("filtro-vacunas", TextField.class).getPromptText()
                .contains("mascota, vacuna o propietario")));
    }

    @Test void habilitaLaAtencionAlLlegarLaHoraSinReseleccionarElTurno() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Ana", "Pérez", "123", "123456", "");
        contexto.clientes().registrarMascota(cliente.getId(), "TI-1", "Milo", Especie.PERRO,
                "", LocalDate.now().minusYears(2));
        Opcion<Servicio> consulta = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof ConsultaMedica).findFirst().orElseThrow();
        Turno turno = contexto.turnos().registrarTurno(cliente.getId(), "TI-1",
                contexto.catalogos().listarVeterinarios().get(0).id(),
                List.of(new ServicioSolicitado(consulta.id(), null)), LocalDateTime.now().plusDays(1));
        Long id = contexto.id(turno);
        contexto.turnos().confirmarTurno(id);
        try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"));
                var em = fabrica.createEntityManager()) {
            em.getTransaction().begin();
            fijarInicio(em.find(Turno.class, id), LocalDateTime.now().plusSeconds(4));
            em.getTransaction().commit();
        }
        refrescar();
        pulsar("nav-turnos");
        seleccionarFila("tabla-turnos", 0);
        pulsarAccionTurno("Milo", "detalle-turno");
        assertFalse(fx(() -> accionTurnoVisible("resultado-turno")));
        assertFalse(fx(() -> accionTurnoVisible("atender-turno")));
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < limite && !fx(() -> accionTurnoVisible("resultado-turno"))) {
            Thread.sleep(50);
        }
        assertTrue(fx(() -> accionTurnoVisible("resultado-turno")));
        assertTrue(fx(() -> accionTurnoVisible("atender-turno")));
        pulsar("resultado-turno");
        textoArea("consulta-diagnostico", "Sin alteraciones");
        pulsar("guardar-formulario");
        esperarListo();
        seleccionarFila("tabla-turnos", 0);
        pulsar("atender-turno");
        esperarListo();
        assertEquals(EstadoTurno.ATENDIDO, contexto.turnos().consultarTurno(id).getEstado());
    }

    @Test void habilitaVacunacionConTurnoAlLlegarLaHoraDeInicio() throws Exception {
        Cliente cliente = contexto.clientes().registrarCliente("Ana", "Pérez", "123", "123456", "");
        contexto.clientes().registrarMascota(cliente.getId(), "VI-1", "Milo", Especie.PERRO,
                "", LocalDate.now().minusYears(2));
        Opcion<Servicio> vacunacion = contexto.catalogos().listarServicios().stream()
                .filter(o -> o.valor() instanceof Vacunacion).findFirst().orElseThrow();
        Turno turno = contexto.turnos().registrarTurno(cliente.getId(), "VI-1",
                contexto.catalogos().listarVeterinarios().get(0).id(),
                List.of(new ServicioSolicitado(vacunacion.id(), null)), LocalDateTime.now().plusDays(1));
        Long id = contexto.id(turno);
        contexto.turnos().confirmarTurno(id);
        try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"));
                var em = fabrica.createEntityManager()) {
            em.getTransaction().begin();
            fijarInicio(em.find(Turno.class, id), LocalDateTime.now().plusSeconds(4));
            em.getTransaction().commit();
        }
        refrescar();
        pulsar("nav-turnos");
        seleccionarFila("tabla-turnos", 0);
        pulsarAccionTurno("Milo", "detalle-turno");
        assertFalse(fx(() -> accionTurnoVisible("vacuna-turno")));
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < limite && !fx(() -> accionTurnoVisible("vacuna-turno"))) {
            Thread.sleep(50);
        }
        assertTrue(fx(() -> accionTurnoVisible("vacuna-turno")));
        pulsar("vacuna-turno");
        seleccionarPrimero("vacunacion-vacuna");
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(1, contexto.vacunaciones().listarAplicaciones().size());
        assertTrue(contexto.turnos().consultarTurno(id).getDetalles().get(0).getAplicacionVacuna().isPresent());
    }

    private void crearMascotaDesdeFormulario(String ficha, String nombre) throws Exception {
        pulsar("nueva-mascota");
        seleccionarPrimero("mascota-propietario");
        texto("mascota-ficha", ficha);
        texto("mascota-nombre", nombre);
        fx(() -> { control("mascota-nacimiento", DatePicker.class).setValue(LocalDate.now().minusYears(2)); return null; });
        pulsar("guardar-formulario");
        esperarListo();
    }

    private void refrescar() throws Exception { fx(() -> { principal.actualizar(); return null; }); esperarListo(); }
    private void seleccionarServicio(Class<? extends Servicio> clase) throws Exception {
        seleccionar("turno-servicio", o -> clase.isInstance(((Opcion<?>) o).valor()));
    }
    private void pulsar(String id) throws Exception {
        if (Set.of("confirmar-turno", "resultado-turno", "vacuna-turno",
                "atender-turno", "cancelar-turno").contains(id)) {
            if (fx(() -> accionTurnoVisible(id))) {
                fx(() -> { control(id, Button.class).fire(); return null; });
            } else {
                String nombre = fx(() -> {
                    Opcion<?> seleccionada = (Opcion<?>) tabla("tabla-turnos")
                            .getSelectionModel().getSelectedItem();
                    if (seleccionada == null) {
                        throw new AssertionError("Seleccioná un turno antes de realizar la acción.");
                    }
                    return ((Turno) seleccionada.valor()).getMascota().getNombre();
                });
                pulsarAccionTurno(nombre, id);
            }
            return;
        }
        fx(() -> { control(id, ButtonBase.class).fire(); return null; });
    }
    private void texto(String id, String valor) throws Exception { fx(() -> { control(id, TextField.class).setText(valor); return null; }); }
    private void textoArea(String id, String valor) throws Exception { fx(() -> { control(id, TextArea.class).setText(valor); return null; }); }
    private void seleccionarPrimero(String id) throws Exception { fx(() -> { control(id, ComboBox.class).getSelectionModel().selectFirst(); return null; }); }
    private void seleccionar(String id, Predicate<Object> condicion) throws Exception {
        fx(() -> {
            ComboBox<Object> combo = control(id, ComboBox.class);
            combo.setValue(combo.getItems().stream().filter(condicion).findFirst().orElseThrow());
            return null;
        });
    }
    private void seleccionarFila(String id, int indice) throws Exception { fx(() -> { tabla(id).getSelectionModel().select(indice); return null; }); }
    private void pulsarAccionMascota(String nombre, String id) throws Exception {
        fx(() -> {
            TableView<?> tabla = tabla("tabla-mascotas");
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof FichaMascota ficha
                            && ficha.mascota().getNombre().equals(nombre))
                    .findFirst().orElseThrow(() -> new AssertionError(
                            "No se encontró la fila de la mascota " + nombre));
            Button accion = (Button) fila.lookup("#" + id);
            assertNotNull(accion, "No se encontró la acción " + id + " en la fila de " + nombre);
            accion.fire();
            return null;
        });
    }

    private void pulsarAccionCliente(String dni, String id) throws Exception {
        fx(() -> {
            TableView<?> tabla = tabla("tabla-clientes");
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Cliente cliente
                            && cliente.getDni().equals(dni))
                    .findFirst().orElseThrow(() -> new AssertionError(
                            "No se encontró la fila del cliente con DNI " + dni));
            Button accion = (Button) fila.lookup("#" + id);
            assertNotNull(accion, "No se encontró la acción " + id + " en la fila del cliente.");
            accion.fire();
            return null;
        });
    }

    private void pulsarAccionServicio(String nombre, String id) throws Exception {
        fx(() -> {
            Parent raiz = ventana.getScene().getRoot();
            raiz.applyCss();
            raiz.layout();
            TableView<?> tabla = tabla("catalogo-servicios");
            int indice = -1;
            for (int i = 0; i < tabla.getItems().size(); i++) {
                Object item = tabla.getItems().get(i);
                if (item instanceof Opcion<?> opcion
                        && opcion.valor() instanceof Servicio servicio
                        && servicio.getNombre().equals(nombre)) {
                    indice = i;
                    break;
                }
            }
            assertTrue(indice >= 0, "No se encontró el servicio " + nombre);
            tabla.scrollTo(indice);
            raiz.layout();
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Opcion<?> opcion
                            && opcion.valor() instanceof Servicio servicio
                            && servicio.getNombre().equals(nombre))
                    .findFirst().orElseThrow(() -> new AssertionError(
                            "No se encontró la fila del servicio " + nombre));
            Button accion = (Button) fila.lookup("#" + id);
            assertNotNull(accion, "No se encontró la acción " + id);
            assertEquals("Editar precio", accion.getTooltip().getText());
            accion.fire();
            return null;
        });
    }

    private BigDecimal precioCatalogo(Long servicioId) {
        return contexto.catalogos().listarServicios().stream()
                .filter(opcion -> opcion.id().equals(servicioId))
                .findFirst().orElseThrow().valor().calcularImporte();
    }

    private int indiceServicio(Long servicioId) {
        TableView<?> tabla = tabla("catalogo-servicios");
        for (int i = 0; i < tabla.getItems().size(); i++) {
            Object item = tabla.getItems().get(i);
            if (item instanceof Opcion<?> opcion && opcion.id().equals(servicioId)) {
                return i;
            }
        }
        throw new AssertionError("No se encontró el servicio actualizado.");
    }

    private String mensajeErrorFormulario(Stage dialogo) {
        Node nodo = dialogo.getScene().getRoot().lookup(".error-message");
        assertTrue(nodo instanceof Label, "El formulario debe mostrar el mensaje de error.");
        return ((Label) nodo).getText();
    }

    private void pulsarAccionMascotaConfirmando(String nombre, String id) throws Exception {
        fx(() -> {
            TableView<?> tabla = tabla("tabla-mascotas");
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof FichaMascota ficha
                            && ficha.mascota().getNombre().equals(nombre))
                    .findFirst().orElseThrow(() -> new AssertionError(
                            "No se encontró la fila de la mascota " + nombre));
            Button accion = (Button) fila.lookup("#" + id);
            assertNotNull(accion);
            Platform.runLater(() -> {
                for (Window modal : List.copyOf(Window.getWindows())) {
                    if (modal != ventana && modal.isShowing()
                            && modal.getScene().getRoot() instanceof DialogPane dialogPane
                            && dialogPane.lookupButton(ButtonType.OK) instanceof Button confirmar) {
                        confirmar.fire();
                        return;
                    }
                }
            });
            accion.fire();
            return null;
        });
    }

    private void pulsarAccionTurno(String nombreMascota, String id) throws Exception {
        fx(() -> {
            TableView<?> tabla = tabla("tabla-turnos");
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            TableRow<?> fila = tabla.lookupAll(".table-row-cell").stream()
                    .filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast)
                    .filter(r -> r.getItem() instanceof Opcion<?> opcion
                            && opcion.valor() instanceof Turno turno
                            && turno.getMascota().getNombre().equals(nombreMascota))
                    .findFirst().orElseThrow(() -> new AssertionError(
                            "No se encontró el turno de " + nombreMascota));
            Button detalle = (Button) fila.lookup("#detalle-turno");
            assertNotNull(detalle, "La fila debe ofrecer el acceso al detalle.");
            detalle.fire();
            if (!id.equals("detalle-turno")) {
                DialogPane panel = control("detalle-turno-dialog", DialogPane.class);
                Node accion = panel.lookup("#" + id);
                assertTrue(accion instanceof Button && accion.isVisible() && accion.isManaged(),
                        "No está disponible la acción " + id + " para el estado actual.");
                ((Button) accion).fire();
            }
            return null;
        });
    }

    private boolean accionTurnoVisible(String id) {
        return Window.getWindows().stream().filter(Window::isShowing)
                .filter(w -> w != ventana)
                .map(w -> w.getScene().getRoot().lookup("#" + id))
                .anyMatch(n -> n != null && n.isVisible() && n.isManaged());
    }

    private void seleccionarHora(int horas, int minutos) throws Exception {
        fx(() -> {
            control("turno-hora-horas", Spinner.class).getValueFactory().setValue(horas);
            control("turno-hora-minutos", Spinner.class).getValueFactory().setValue(minutos);
            return null;
        });
    }

    private void seleccionarRetiroGuarderia(int horas, int minutos) throws Exception {
        fx(() -> {
            control("turno-retiro-guarderia-horas", Spinner.class).getValueFactory().setValue(horas);
            control("turno-retiro-guarderia-minutos", Spinner.class).getValueFactory().setValue(minutos);
            return null;
        });
    }

    private TableView<?> tabla(String id) { return control(id, TableView.class); }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private String textoCelda(String tablaId, int fila, int columna) {
        TableView tabla = tabla(tablaId);
        TableColumn celda = (TableColumn) tabla.getColumns().get(columna);
        return String.valueOf(celda.getCellObservableValue(tabla.getItems().get(fila)).getValue());
    }

    private boolean existe(String id) {
        return Window.getWindows().stream().filter(Window::isShowing).anyMatch(w -> {
            Parent raiz = w.getScene().getRoot();
            raiz.applyCss();
            return raiz.lookup("#" + id) != null;
        });
    }

    private <T> T control(String id, Class<T> tipo) {
        for (Window ventana : List.copyOf(Window.getWindows())) {
            if (!ventana.isShowing()) continue;
            ventana.getScene().getRoot().applyCss();
            Node nodo = ventana.getScene().getRoot().lookup("#" + id);
            if (nodo != null) return tipo.cast(nodo);
        }
        throw new AssertionError("No se encontró el control " + id);
    }

    private Stage dialogStage() {
        return Window.getWindows().stream()
                .filter(w -> w != ventana && w.isShowing())
                .filter(Stage.class::isInstance)
                .map(Stage.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontró el diálogo abierto."));
    }

    private List<DialogPane> ventanasDialogo() {
        return Window.getWindows().stream()
                .filter(Window::isShowing)
                .filter(w -> w != ventana)
                .map(w -> w.getScene().getRoot())
                .filter(DialogPane.class::isInstance)
                .map(DialogPane.class::cast)
                .toList();
    }

    private boolean hayConfirmacionAbierta() {
        return ventanasDialogo().stream()
                .anyMatch(p -> p.getButtonTypes().contains(ButtonType.OK));
    }

    private double[] medidasFormulario(boolean desplazarConRueda) {
        Stage stage = dialogStage();
        DialogPane panel = (DialogPane) stage.getScene().getRoot();
        panel.applyCss();
        panel.layout();
        ScrollPane scroll = (ScrollPane) panel.lookup(".scroll-pane");
        scroll.applyCss();
        scroll.layout();
        double alturaContenido = scroll.getContent()
                .prefHeight(scroll.getViewportBounds().getWidth());
        double alturaViewport = scroll.getViewportBounds().getHeight();
        Button guardar = (Button) panel.lookup("#guardar-formulario");
        Button cancelar = (Button) panel.lookupButton(ButtonType.CANCEL);
        boolean accionesExternas = guardar != null && guardar.isVisible() && guardar.isManaged()
                && cancelar.isVisible() && cancelar.isManaged()
                && scroll.getContent().lookup("#guardar-formulario") == null;
        if (desplazarConRueda) {
            scroll.setVvalue(0);
            Event.fireEvent(scroll, new ScrollEvent(ScrollEvent.SCROLL,
                    0, 0, 0, 0, false, false, false, false, false, false,
                    0, -120, 0, -120,
                    ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                    ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
        }
        return new double[] {stage.getHeight(), alturaContenido, alturaViewport,
                scroll.getVvalue(), accionesExternas ? 1 : 0};
    }

    private boolean flujoSinDesbordes(FlowPane flujo) {
        flujo.layout();
        List<Bounds> limites = flujo.getChildren().stream()
                .map(Node::getBoundsInParent)
                .toList();
        for (int i = 0; i < limites.size(); i++) {
            Bounds actual = limites.get(i);
            if (actual.getMinX() < 0 || actual.getMaxX() > flujo.getWidth() + 1) return false;
            for (int j = i + 1; j < limites.size(); j++) {
                if (actual.intersects(limites.get(j))) return false;
            }
        }
        return flujo.getWidth() > 0;
    }

    private String textosHistorial() {
        return control("historial-eventos", Parent.class).lookupAll(".label").stream()
                .map(n -> ((Label) n).getText()).collect(java.util.stream.Collectors.joining(" "));
    }

    private void cerrarDialogo() throws Exception {
        fx(() -> {
            Window.getWindows().stream().filter(w -> w != ventana && w.isShowing()).findFirst().orElseThrow().hide();
            return null;
        });
    }

    private void esperarListo() throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
        while (System.nanoTime() < limite) {
            if (fx(() -> !principal.estaOcupado() && principal.datos() != null)) return;
            Thread.sleep(25);
        }
        fail("La operación no terminó a tiempo.");
    }

    private void capturar(String nombre) throws Exception {
        capturar(ventana, nombre);
    }

    private void capturar(Window objetivo, String nombre) throws Exception {
        String ruta = System.getProperty("vet.ui.capturas");
        if (ruta == null) return;
        fx(() -> {
            objetivo.getScene().getRoot().applyCss();
            objetivo.getScene().getRoot().layout();
            WritableImage imagen = objetivo.getScene().snapshot(null);
            BufferedImage copia = new BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < copia.getHeight(); y++) for (int x = 0; x < copia.getWidth(); x++)
                copia.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
            Files.createDirectories(Path.of(ruta));
            ImageIO.write(copia, "png", Path.of(ruta, nombre + ".png").toFile());
            return null;
        });
    }

    private static <T> T fx(Callable<T> accion) throws Exception {
        FutureTask<T> tarea = new FutureTask<>(accion);
        Platform.runLater(tarea);
        return tarea.get(25, TimeUnit.SECONDS);
    }
}
