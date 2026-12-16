package com.veterinaria.aplicacion;

import jakarta.persistence.Persistence;
import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacunacion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ContextoAplicacionTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void configuracionNormalInicializaCatalogosSinDatosDemostrativosYConservaLosDatos() {
        Map<String, Object> conexion = propiedadesConexion();

        try (ContextoAplicacion contexto = ContextoAplicacion.abrir(conexion)) {
            assertEquals(4, contexto.getServicioCatalogos().listarServicios().size());
            assertEquals(1, contexto.getServicioCatalogos().listarVeterinarios().size());
            assertEquals(1, contexto.getServicioCatalogos().listarVacunas().size());
            assertTrue(contexto.getServicioClientes().listarClientes().isEmpty(),
                    "El modo normal no debe ejecutar el inicializador demostrativo.");
            contexto.getServicioClientes().registrarCliente(
                    "Dato", "Persistente", "900001", "3764000000", "");
        }

        try (ContextoAplicacion contexto = ContextoAplicacion.abrir(conexion)) {
            assertEquals(4, contexto.getServicioCatalogos().listarServicios().size());
            assertEquals(1, contexto.getServicioCatalogos().listarVeterinarios().size());
            assertEquals(1, contexto.getServicioCatalogos().listarVacunas().size());
            assertEquals(1, contexto.getServicioClientes().listarClientes().size(),
                    "El esquema update debe conservar los datos entre inicios normales.");
            assertEquals("900001", contexto.getServicioClientes()
                    .listarClientes().get(0).getDni());
        }
    }

    @Test
    void abreInicializaYCierraConservandoLosDatosAlReabrir() {
        LocalDate hoy = LocalDate.now();
        Long clienteId;
        Long turnoId;

        try (ContextoAplicacion contexto =
                ContextoAplicacion.abrir(propiedades("create"))) {

            ServicioCatalogos catalogos =
                    contexto.getServicioCatalogos();

            assertEquals(4, catalogos.listarServicios().size());

            ServicioClientes clientes =
                    contexto.getServicioClientes();

            Cliente cliente = clientes.registrarCliente(
                    "Ana", "Perez", "123", "123456", "");

            clienteId = cliente.getId();

            clientes.registrarMascota(
                    clienteId, "F-1", "Toby",
                    Especie.PERRO, "", hoy.minusYears(3));

            List<Opcion<Servicio>> servicios =
                    catalogos.listarServicios();

            Opcion<Servicio> vacunacion = servicios.stream()
                    .filter(opcion ->
                            opcion.valor() instanceof Vacunacion)
                    .findFirst()
                    .orElseThrow();

            Opcion<Servicio> peluqueria = servicios.stream()
                    .filter(opcion ->
                            opcion.valor() instanceof Peluqueria)
                    .findFirst()
                    .orElseThrow();

            Long veterinarioId =
                    catalogos.listarVeterinarios().get(0).id();

            Long vacunaId =
                    catalogos.listarVacunas().get(0).id();

            ServicioTurnos turnos =
                    contexto.getServicioTurnos();

            turnos.registrarTurno(
                    clienteId,
                    "F-1",
                    veterinarioId,
                    List.of(
                            new ServicioSolicitado(
                                    peluqueria.id(),
                                    null,
                                    "  Baño y corte  "),
                            new ServicioSolicitado(
                                    vacunacion.id(),
                                    null)),
                    hoy.plusDays(3).atTime(9, 0));

            turnoId = turnos.listarOpcionesTurnos().get(0).id();

            turnos.confirmarTurno(turnoId);

            contexto.getServicioVacunaciones().registrarConTurno(
                    turnoId, 1, vacunaId, hoy);

            try (var fabrica = Persistence.createEntityManagerFactory("veterinariaPU", propiedades("validate"))) {
                transcurrirReserva(fabrica, turnoId);
            }
            turnos.marcarAtendido(turnoId);
        }

        List<Turno> historial;
        List<AplicacionVacuna> aplicaciones;
        List<Cliente> clientes;

        try (ContextoAplicacion contexto =
                ContextoAplicacion.abrir(propiedades("validate"))) {

            assertEquals(
                    4,
                    contexto.getServicioCatalogos()
                            .listarServicios().size());

            assertEquals(
                    1,
                    contexto.getServicioCatalogos()
                            .listarVeterinarios().size());

            assertEquals(
                    1,
                    contexto.getServicioCatalogos()
                            .listarVacunas().size());

            clientes = contexto.getServicioClientes()
                    .listarClientes();

            historial = contexto.getServicioTurnos()
                    .consultarHistorial(clienteId, "F-1");

            aplicaciones = contexto.getServicioVacunaciones()
                    .consultarAplicaciones(clienteId, "F-1");

            assertEquals(
                    turnoId,
                    contexto.getServicioTurnos()
                            .listarOpcionesTurnos().get(0).id());
        }

        assertEquals(1, clientes.size());
        assertEquals(clienteId, clientes.get(0).getId());

        assertEquals(
                "Toby",
                clientes.get(0).getMascotas().get(0).getNombre());

        assertEquals(1, historial.size());

        assertEquals(
                EstadoTurno.ATENDIDO,
                historial.get(0).getEstado());

        assertEquals(1, aplicaciones.size());

        assertEquals(
                hoy,
                aplicaciones.get(0).getFechaAplicacion());

        assertEquals(
                "Baño y corte",
                historial.get(0).getDetalles().get(0)
                        .getObservaciones().orElseThrow());

        assertTrue(
                historial.get(0).getDetalles().get(1)
                        .getAplicacionVacuna().isPresent());
    }

    @Test
    void cierraLosRecursosYPermiteCerrarMasDeUnaVez() {
        try (ContextoAplicacion contexto =
                ContextoAplicacion.abrir(propiedades("create"))) {

            ServicioClientes clientes =
                    contexto.getServicioClientes();

            contexto.close();

            assertThrows(
                    IllegalStateException.class,
                    clientes::listarClientes);

            assertDoesNotThrow(contexto::close);
        }
    }

    private Map<String, Object> propiedades(
            String accionEsquema) {

        Map<String, Object> propiedades = new java.util.HashMap<>(propiedadesConexion());
        propiedades.put("hibernate.hbm2ddl.auto", accionEsquema);
        return Map.copyOf(propiedades);
    }

    private Map<String, Object> propiedadesConexion() {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("contexto-aplicacion")
                        .toAbsolutePath()
                        .toString()
                        .replace('\\', '/');

        return Map.of(
                "jakarta.persistence.jdbc.url", url,
                "hibernate.show_sql", "false");
    }
}
