package com.veterinaria.aplicacion;

import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Especialidad;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Vacunacion;
import com.veterinaria.modelo.Veterinario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ServicioCatalogosTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void inicializaUnaSolaVezYRecuperaOpcionesAlReabrir() {
        List<Long> idsIniciales;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioCatalogos servicio = new ServicioCatalogos(fabrica);

            servicio.inicializarDatos();

            idsIniciales = servicio.listarServicios().stream()
                    .map(Opcion::id)
                    .toList();

            servicio.inicializarDatos();
        }

        List<Opcion<Veterinario>> veterinarios;
        List<Opcion<Servicio>> servicios;
        List<Opcion<Vacuna>> vacunas;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioCatalogos servicio = new ServicioCatalogos(fabrica);

            veterinarios = servicio.listarVeterinarios();
            servicios = servicio.listarServicios();
            vacunas = servicio.listarVacunas();
        }

        assertEquals(1, veterinarios.size());
        assertEquals(4, servicios.size());
        assertEquals(1, vacunas.size());

        assertEquals(
                idsIniciales,
                servicios.stream().map(Opcion::id).toList());

        assertNotNull(veterinarios.get(0).id());
        assertNotNull(vacunas.get(0).id());

        assertTrue(
                servicios.stream().allMatch(
                        opcion -> opcion.id() != null));

        assertEquals(
                "Sosa, Laura (MAT-123)",
                veterinarios.get(0).toString());

        assertEquals(
                Set.of(Especialidad.CLINICA_GENERAL),
                veterinarios.get(0).valor().getEspecialidades());

        assertEquals(
                "Antirrábica (Rabia)",
                vacunas.get(0).toString());

        assertTrue(servicios.stream().anyMatch(
                opcion -> opcion.valor() instanceof ConsultaMedica));

        assertTrue(servicios.stream().anyMatch(
                opcion -> opcion.valor() instanceof Vacunacion));

        assertTrue(servicios.stream().anyMatch(
                opcion -> opcion.valor() instanceof Peluqueria));

        Guarderia guarderia = servicios.stream()
                .map(Opcion::valor)
                .filter(Guarderia.class::isInstance)
                .map(Guarderia.class::cast)
                .findFirst()
                .orElseThrow();

        assertEquals(10, guarderia.getCupoMaximo());

        assertThrows(
                UnsupportedOperationException.class,
                servicios::clear);
    }

    @Test
    void conservaDatosExistentesYCompletaServiciosFaltantes() {
        Long veterinarioId;
        Long sinEspecialidadesId;
        Long consultaId;
        Long vacunaId;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            try (EntityManager em = fabrica.createEntityManager()) {
                em.getTransaction().begin();

                try {
                    Veterinario veterinario = new Veterinario(
                            "MAT-900", "Carla", "Ruiz");

                    veterinario.agregarEspecialidad(
                            Especialidad.CIRUGIA);

                    veterinario.agregarEspecialidad(
                            Especialidad.DERMATOLOGIA);

                    Veterinario sinEspecialidades = new Veterinario(
                            "MAT-901", "Bruno", "Lopez");

                    ConsultaMedica consulta = new ConsultaMedica(
                            "Consulta personalizada",
                            new BigDecimal("12345.678"),
                            35);

                    Vacuna vacuna = new Vacuna(
                            "Vacuna existente", "Enfermedad X", 6);

                    em.persist(veterinario);
                    em.persist(sinEspecialidades);
                    em.persist(consulta);
                    em.persist(vacuna);

                    em.getTransaction().commit();

                    veterinarioId = identificador(fabrica, veterinario);
                    sinEspecialidadesId =
                            identificador(fabrica, sinEspecialidades);
                    consultaId = identificador(fabrica, consulta);
                    vacunaId = identificador(fabrica, vacuna);

                } catch (RuntimeException e) {
                    if (em.getTransaction().isActive()) {
                        em.getTransaction().rollback();
                    }

                    throw e;
                }
            }

            new ServicioCatalogos(fabrica).inicializarDatos();
        }

        List<Opcion<Veterinario>> veterinarios;
        List<Opcion<Servicio>> servicios;
        List<Opcion<Vacuna>> vacunas;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioCatalogos servicio = new ServicioCatalogos(fabrica);

            veterinarios = servicio.listarVeterinarios();
            servicios = servicio.listarServicios();
            vacunas = servicio.listarVacunas();
        }

        assertEquals(2, veterinarios.size());
        assertEquals(4, servicios.size());
        assertEquals(1, vacunas.size());

        Veterinario recuperado = veterinarios.stream()
                .filter(opcion -> opcion.id().equals(veterinarioId))
                .findFirst()
                .orElseThrow()
                .valor();

        assertEquals(
                Set.of(
                        Especialidad.CIRUGIA,
                        Especialidad.DERMATOLOGIA),
                recuperado.getEspecialidades());

        assertTrue(
                veterinarios.stream()
                        .filter(opcion ->
                                opcion.id().equals(sinEspecialidadesId))
                        .findFirst()
                        .orElseThrow()
                        .valor()
                        .getEspecialidades()
                        .isEmpty());

        Servicio consulta = servicios.stream()
                .filter(opcion -> opcion.id().equals(consultaId))
                .findFirst()
                .orElseThrow()
                .valor();

        assertEquals("Consulta personalizada", consulta.getNombre());
        assertEquals(35, consulta.getDuracionMinutos());

        assertEquals(
                0,
                new BigDecimal("12345.678")
                        .compareTo(consulta.calcularImporte()));

        assertEquals(vacunaId, vacunas.get(0).id());

        assertEquals(
                "Vacuna existente",
                vacunas.get(0).valor().getNombreComercial());

        assertEquals(
                6,
                vacunas.get(0).valor().getPeriodicidadMeses());
    }

    @Test
    void opcionesPermitenRegistrarTurnoYVacunacionYRecuperarElHistorial() {
        LocalDate hoy = LocalDate.now();

        Long clienteId;
        Long turnoId;
        Long servicioId;
        Long veterinarioId;
        Long vacunaId;
        BigDecimal importe;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioCatalogos catalogos = new ServicioCatalogos(fabrica);

            catalogos.inicializarDatos();

            ServicioClientes clientes = new ServicioClientes(fabrica);

            Cliente cliente = clientes.registrarCliente(
                    "Ana", "Perez", "123", "123456", "");

            clienteId = cliente.getId();

            clientes.registrarMascota(
                    clienteId, "F-1", "Toby", Especie.PERRO, "",
                    hoy.minusYears(3));

            Opcion<Servicio> vacunacion = catalogos.listarServicios()
                    .stream()
                    .filter(opcion ->
                            opcion.valor() instanceof Vacunacion)
                    .findFirst()
                    .orElseThrow();

            servicioId = vacunacion.id();
            importe = vacunacion.valor().calcularImporte();
            veterinarioId = catalogos.listarVeterinarios().get(0).id();
            vacunaId = catalogos.listarVacunas().get(0).id();

            ServicioTurnos turnos = new ServicioTurnos(fabrica);

            Turno turno = turnos.registrarTurno(
                    clienteId,
                    "F-1",
                    veterinarioId,
                    List.of(new ServicioSolicitado(servicioId, null)),
                    hoy.plusDays(3).atTime(9, 0));

            turnoId = identificador(fabrica, turno);

            turnos.confirmarTurno(turnoId);

            transcurrirReserva(fabrica, turnoId);
            new ServicioVacunaciones(fabrica).registrarConTurno(
                    turnoId, 0, vacunaId, hoy);

            turnos.marcarAtendido(turnoId);
        }

        List<Turno> historial;
        List<AplicacionVacuna> aplicaciones;
        List<Opcion<Turno>> opcionesTurnos;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioTurnos turnos = new ServicioTurnos(fabrica);

            historial = turnos.consultarHistorial(clienteId, "F-1");
            opcionesTurnos = turnos.listarOpcionesTurnos();

            aplicaciones = new ServicioVacunaciones(fabrica)
                    .consultarAplicaciones(clienteId, "F-1");

            assertEquals(1, historial.size());
            assertEquals(1, aplicaciones.size());

            assertEquals(
                    servicioId,
                    identificador(
                            fabrica,
                            historial.get(0).getDetalles().get(0)
                                    .getServicio()));

            assertEquals(
                    veterinarioId,
                    identificador(
                            fabrica,
                            aplicaciones.get(0).getVeterinario()));

            assertEquals(
                    vacunaId,
                    identificador(
                            fabrica,
                            aplicaciones.get(0).getVacuna()));
        }

        assertEquals(1, opcionesTurnos.size());
        assertEquals(turnoId, opcionesTurnos.get(0).id());

        assertEquals(
                EstadoTurno.ATENDIDO,
                opcionesTurnos.get(0).valor().getEstado());

        assertEquals(
                EstadoTurno.ATENDIDO,
                historial.get(0).getEstado());

        assertEquals(
                0,
                importe.compareTo(historial.get(0).calcularImporte()));

        assertEquals(
                hoy,
                aplicaciones.get(0).getFechaAplicacion());

        assertEquals(
                "F-1",
                aplicaciones.get(0).getMascota().getNumeroFicha());

        assertTrue(
                historial.get(0).getDetalles().get(0)
                        .getAplicacionVacuna().isPresent());
    }

    private Long identificador(
            EntityManagerFactory fabrica,
            Object entidad) {

        return (Long) fabrica.getPersistenceUnitUtil()
                .getIdentifier(entidad);
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("catalogos")
                        .toAbsolutePath()
                        .toString()
                        .replace('\\', '/');

        return Persistence.createEntityManagerFactory(
                "veterinariaPU",
                Map.of(
                        "jakarta.persistence.jdbc.url", url,
                        "hibernate.hbm2ddl.auto", accionEsquema,
                        "hibernate.show_sql", "false"));
    }
}
