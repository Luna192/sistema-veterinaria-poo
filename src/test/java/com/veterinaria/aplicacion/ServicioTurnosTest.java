package com.veterinaria.aplicacion;

import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
import com.veterinaria.persistencia.RepositorioTurnos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ServicioTurnosTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void rechazaAtencionAnticipadaSinGuardarResultadosNiCambiarElEstado() {
        LocalDateTime inicio = LocalDate.now().plusDays(1).atTime(9, 0);
        Long id;
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            id = guardarTurno(fabrica, crearTurno(inicio));
            ServicioTurnos servicio = new ServicioTurnos(fabrica);
            servicio.confirmarTurno(id);
            assertThrows(DatosInvalidosException.class,
                    () -> servicio.registrarResultado(id, 1, "Sin alteraciones", "Reposo"));
            DatosInvalidosException error = assertThrows(DatosInvalidosException.class,
                    () -> servicio.marcarAtendido(id));
            assertTrue(error.getMessage().contains("fecha y hora de inicio"));
        }
        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            Turno recuperado = new ServicioTurnos(fabrica).consultarTurno(id);
            assertEquals(inicio, recuperado.getFechaHoraInicio());
            assertEquals(EstadoTurno.CONFIRMADO, recuperado.getEstado());
            assertTrue(recuperado.getDetalles().get(1).getDiagnostico().isEmpty());
            assertTrue(recuperado.getDetalles().get(1).getTratamiento().isEmpty());
        }
    }

    @Test
    void confirmaRegistraResultadoYAtiendeConPersistencia() {
        LocalDateTime inicio = LocalDate.now()
                .plusDays(3)
                .atTime(9, 0);

        Long identificador;
        Turno confirmado;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            identificador = guardarTurno(
                    fabrica, crearTurno(inicio));

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            confirmado = servicio.confirmarTurno(identificador);
            transcurrirReserva(fabrica, identificador);

            servicio.registrarResultado(
                    identificador, 1, "Sin alteraciones", "");

            servicio.marcarAtendido(identificador);
        }

        Turno recuperado;
        List<Turno> listado;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            recuperado = servicio.consultarTurno(identificador);
            listado = servicio.listarTurnos();
        }

        assertEquals(
                EstadoTurno.CONFIRMADO,
                confirmado.getEstado());

        assertEquals(
                EstadoTurno.ATENDIDO,
                recuperado.getEstado());

        assertEquals(1, listado.size());

        assertEquals(
                EstadoTurno.ATENDIDO,
                listado.get(0).getEstado());

        assertEquals(inicio.minusDays(30), recuperado.getFechaHoraInicio());

        assertEquals(
                "Toby",
                recuperado.getMascota().getNombre());

        assertEquals(
                "Ana",
                recuperado.getMascota().getCliente().getNombre());

        assertEquals(2, recuperado.getDetalles().size());

        assertTrue(
                recuperado.getDetalles().get(0)
                        .getDiagnostico().isEmpty());

        assertEquals(
                "Sin alteraciones",
                recuperado.getDetalles().get(1)
                        .getDiagnostico().orElseThrow());

        assertTrue(
                recuperado.getDetalles().get(1)
                        .getTratamiento().isEmpty());

        assertEquals(
                0,
                new BigDecimal("30000.375")
                        .compareTo(recuperado.calcularImporte()));
    }

    @Test
    void respetaLimiteDeCancelacionYConservaElTurnoCancelado() {
        LocalDateTime inicio = LocalDate.now()
                .plusDays(3)
                .atTime(9, 0);

        Long identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            identificador = guardarTurno(
                    fabrica, crearTurno(inicio));

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.cancelarTurno(
                            identificador,
                            inicio.minusHours(24)));

            assertEquals(
                    EstadoTurno.PENDIENTE,
                    servicio.consultarTurno(identificador)
                            .getEstado());

            servicio.cancelarTurno(
                    identificador,
                    inicio.minusHours(48));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.confirmarTurno(identificador));
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            recuperado = new ServicioTurnos(fabrica)
                    .consultarTurno(identificador);
        }

        assertEquals(
                EstadoTurno.CANCELADO,
                recuperado.getEstado());

        assertFalse(recuperado.ocupaHorario());
        assertEquals(2, recuperado.getDetalles().size());

        assertEquals(
                "Toby",
                recuperado.getMascota().getNombre());
    }

    @Test
    void rechazaConfirmarMascotaInactivaYPermiteCancelacionAdministrativa() {
        LocalDateTime inicio = LocalDate.now()
                .plusDays(3)
                .atTime(9, 0);

        Turno original = crearTurno(inicio);
        original.getMascota().darDeBaja();

        Long identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            identificador = guardarTurno(fabrica, original);

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            assertThrows(
                    EntidadInactivaException.class,
                    () -> servicio.confirmarTurno(identificador));

            assertEquals(
                    EstadoTurno.PENDIENTE,
                    servicio.consultarTurno(identificador)
                            .getEstado());

            servicio.cancelarTurno(
                    identificador,
                    inicio.minusHours(48));
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            recuperado = new ServicioTurnos(fabrica)
                    .consultarTurno(identificador);
        }

        assertEquals(
                EstadoTurno.CANCELADO,
                recuperado.getEstado());

        assertFalse(recuperado.getMascota().estaActiva());
        assertEquals(2, recuperado.getDetalles().size());
    }

    @Test
    void rechazaResultadosInvalidosYConservaLosDatosAnteriores() {
        LocalDateTime inicio = LocalDate.now()
                .plusDays(3)
                .atTime(9, 0);

        Long identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            identificador = guardarTurno(
                    fabrica, crearTurno(inicio));

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            servicio.confirmarTurno(identificador);

            transcurrirReserva(fabrica, identificador);
            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.marcarAtendido(identificador));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarResultado(
                            identificador, -1, "Control normal", ""));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarResultado(
                            identificador, 2, "Control normal", ""));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarResultado(
                            identificador, 0, "Control normal", ""));

            servicio.registrarResultado(
                    identificador, 1, "Control normal", "Reposo");

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarResultado(
                            identificador,
                            1,
                            "   ",
                            "Nuevo tratamiento"));
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            recuperado = new ServicioTurnos(fabrica)
                    .consultarTurno(identificador);
        }

        assertEquals(
                EstadoTurno.CONFIRMADO,
                recuperado.getEstado());

        assertTrue(
                recuperado.getDetalles().get(0)
                        .getDiagnostico().isEmpty());

        assertEquals(
                "Control normal",
                recuperado.getDetalles().get(1)
                        .getDiagnostico().orElseThrow());

        assertEquals(
                "Reposo",
                recuperado.getDetalles().get(1)
                        .getTratamiento().orElseThrow());
    }

    private Turno crearTurno(LocalDateTime inicio) {
        Cliente cliente = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Mascota mascota = cliente.registrarMascota(
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                LocalDate.now().minusYears(3));

        return new Turno(
                mascota,
                new Veterinario("MAT-123", "Laura", "Sosa"),
                List.of(
                        new DetalleTurno(new Peluqueria(
                                "Baño",
                                new BigDecimal("10000.25"),
                                30)),
                        new DetalleTurno(new ConsultaMedica(
                                "Consulta",
                                new BigDecimal("20000.125"),
                                20))),
                inicio);
    }

    private Long guardarTurno(
            EntityManagerFactory fabrica,
            Turno turno) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                em.persist(turno.getMascota().getCliente());

                turno.getVeterinario().ifPresent(
                        veterinario -> em.persist(veterinario));

                for (DetalleTurno detalle : turno.getDetalles()) {
                    em.persist(detalle.getServicio());
                }

                new RepositorioTurnos(em).guardar(turno);

                em.getTransaction().commit();

                return (Long) fabrica.getPersistenceUnitUtil()
                        .getIdentifier(turno);

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("servicio-turnos")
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
