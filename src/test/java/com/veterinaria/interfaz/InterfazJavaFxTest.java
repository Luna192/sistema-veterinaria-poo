package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.*;
import com.veterinaria.modelo.*;
import jakarta.persistence.Persistence;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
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
        assertTrue(fx(() -> control("resultado-turno", Button.class).isDisabled()));
        assertTrue(fx(() -> control("atender-turno", Button.class).isDisabled()));
        try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", Map.of(
                "jakarta.persistence.jdbc.url", "jdbc:h2:file:" + temporal.resolve("interfaz"),
                "hibernate.hbm2ddl.auto", "validate", "hibernate.show_sql", "false"))) {
            transcurrirReserva(fabrica, opcion.id());
        }
        refrescar();
        seleccionarFila("tabla-turnos", 0);
        assertFalse(fx(() -> control("resultado-turno", Button.class).isDisabled()));
        pulsar("resultado-turno");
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
        pulsar("nav-historial");
        fx(() -> { control("historial-pestanas", TabPane.class).getSelectionModel().select(1); return null; });
        pulsar("registrar-vacunacion");
        seleccionarPrimero("vacunacion-veterinario");
        seleccionarPrimero("vacunacion-vacuna");
        assertTrue(fx(() -> control("vacunacion-proxima-dosis", Label.class).getText()
                .contains(LocalDate.now().plusMonths(12).format(Componentes.FECHA))));
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(1, contexto.vacunaciones().listarAplicaciones().size());
        assertEquals(1, fx(() -> tabla("tabla-vacunaciones").getItems().size()));
        capturar("vacunaciones");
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
        seleccionarServicio(Guarderia.class);
        fx(() -> { control("turno-duracion-guarderia", Spinner.class).getValueFactory().setValue(60); return null; });
        pulsar("turno-agregar-servicio");
        fx(() -> { control("turno-fecha", DatePicker.class).setValue(dia); return null; });
        texto("turno-hora", "14:00");
        pulsar("guardar-formulario");
        esperarListo();
        assertTrue(fx(() -> existe("turno-mascota")));
        assertEquals(10, contexto.turnos().listarTurnos().size());
        texto("turno-hora", "15:00");
        pulsar("guardar-formulario");
        esperarListo();
        assertEquals(11, contexto.turnos().listarTurnos().size(), "Un intervalo contiguo debe reutilizar el cupo.");
        contexto.clientes().darDeBajaMascota(cliente.getId(), "G-10");
        refrescar();
        pulsar("nav-historial");
        seleccionar("historial-mascota", o -> o.toString().contains("(G-10)"));
        fx(() -> { control("historial-pestanas", TabPane.class).getSelectionModel().select(1); return null; });
        assertTrue(fx(() -> control("registrar-vacunacion", Button.class).isDisabled()));
        pulsar("nav-catalogos");
        assertEquals(4, fx(() -> tabla("catalogo-servicios").getItems().size()));
        capturar("catalogos");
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
        assertTrue(fx(() -> control("resultado-turno", Button.class).isDisabled()));
        assertTrue(fx(() -> control("atender-turno", Button.class).isDisabled()));
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < limite && fx(() -> control("resultado-turno", Button.class).isDisabled())) {
            Thread.sleep(50);
        }
        assertFalse(fx(() -> control("resultado-turno", Button.class).isDisabled()));
        assertFalse(fx(() -> control("atender-turno", Button.class).isDisabled()));
        pulsar("resultado-turno");
        textoArea("consulta-diagnostico", "Sin alteraciones");
        pulsar("guardar-formulario");
        esperarListo();
        seleccionarFila("tabla-turnos", 0);
        pulsar("atender-turno");
        esperarListo();
        assertEquals(EstadoTurno.ATENDIDO, contexto.turnos().consultarTurno(id).getEstado());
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
    private void pulsar(String id) throws Exception { fx(() -> { control(id, ButtonBase.class).fire(); return null; }); }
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
    private TableView<?> tabla(String id) { return control(id, TableView.class); }

    private boolean existe(String id) {
        return Window.getWindows().stream().filter(Window::isShowing)
                .anyMatch(w -> w.getScene().getRoot().lookup("#" + id) != null);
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
        String ruta = System.getProperty("vet.ui.capturas");
        if (ruta == null) return;
        fx(() -> {
            ventana.getScene().getRoot().applyCss();
            ventana.getScene().getRoot().layout();
            WritableImage imagen = ventana.getScene().snapshot(null);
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
