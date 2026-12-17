package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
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

class AltaTurnosTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void registraServiciosConsecutivosYDuracionDeGuarderia() {
        LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(9, 0);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);

            new ServicioTurnos(fabrica).registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(
                            new ServicioSolicitado(datos.peluqueriaId(), null),
                            new ServicioSolicitado(datos.consultaId(), null),
                            new ServicioSolicitado(datos.guarderiaId(), 180)),
                    inicio);
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            List<Turno> turnos = new ServicioTurnos(fabrica).listarTurnos();

            assertEquals(1, turnos.size());
            recuperado = turnos.get(0);
        }

        assertEquals(EstadoTurno.PENDIENTE, recuperado.getEstado());
        assertEquals("F-1", recuperado.getMascota().getNumeroFicha());

        assertEquals(
                "MAT-123",
                recuperado.getVeterinario().orElseThrow().getMatricula());

        assertEquals(3, recuperado.getDetalles().size());

        assertInstanceOf(
                Peluqueria.class,
                recuperado.getDetalles().get(0).getServicio());

        assertInstanceOf(
                ConsultaMedica.class,
                recuperado.getDetalles().get(1).getServicio());

        assertInstanceOf(
                Guarderia.class,
                recuperado.getDetalles().get(2).getServicio());

        assertEquals(
                180,
                recuperado.getDetalles().get(2).getDuracionMinutos());

        assertEquals(
                60,
                recuperado.getDetalles().get(2)
                        .getServicio().getDuracionMinutos());

        assertEquals(
                inicio.plusMinutes(75),
                recuperado.calcularInicioDetalle(
                        recuperado.getDetalles().get(2)));

        assertEquals(255, recuperado.calcularDuracionTotal());

        assertEquals(
                inicio.plusMinutes(255),
                recuperado.calcularFechaHoraFin());

        assertEquals(
                0,
                new BigDecimal("45000.375")
                        .compareTo(recuperado.calcularImporte()));
    }

    @Test
    void controlaSolapamientosPorMascotaYPorTramosDelVeterinario() {
        LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(9, 0);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(
                            new ServicioSolicitado(datos.peluqueriaId(), null),
                            new ServicioSolicitado(datos.consultaId(), null)),
                    inicio);

            servicio.registrarTurno(
                    datos.clienteId(), "F-2", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null)),
                    inicio);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-1", null,
                            List.of(new ServicioSolicitado(
                                    datos.peluqueriaId(), null)),
                            inicio.plusMinutes(10)));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-3", datos.veterinarioId(),
                            List.of(new ServicioSolicitado(
                                    datos.consultaId(), null)),
                            inicio.plusMinutes(60)));

            servicio.registrarTurno(
                    datos.clienteId(), "F-3", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null)),
                    inicio.plusMinutes(75));
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            assertEquals(
                    3,
                    new ServicioTurnos(fabrica).listarTurnos().size());
        }
    }

    @Test
    void controlaCupoGlobalYRecuperaEspacioCanceladoAlReabrir() {
        LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(9, 0);
        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            Turno primero = servicio.registrarTurno(
                    datos.clienteId(), "F-1", null,
                    List.of(new ServicioSolicitado(
                            datos.guarderiaId(), 180)),
                    inicio);

            Long primeroId = identificador(fabrica, primero);

            for (int i = 2; i <= 10; i++) {
                Long guarderiaId = i % 2 == 0
                        ? datos.otraGuarderiaId()
                        : datos.guarderiaId();

                servicio.registrarTurno(
                        datos.clienteId(), "F-" + i, null,
                        List.of(new ServicioSolicitado(guarderiaId, 180)),
                        inicio);
            }

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-11", null,
                            List.of(new ServicioSolicitado(
                                    datos.otraGuarderiaId(), 60)),
                            inicio.plusHours(1)));

            servicio.cancelarTurno(
                    primeroId,
                    inicio.minusHours(48));
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            servicio.registrarTurno(
                    datos.clienteId(), "F-11", null,
                    List.of(new ServicioSolicitado(
                            datos.otraGuarderiaId(), 60)),
                    inicio.plusHours(1));

            List<Turno> turnos = servicio.listarTurnos();

            assertEquals(11, turnos.size());

            assertEquals(
                    10L,
                    turnos.stream()
                            .filter(Turno::ocupaHorario)
                            .count());

            assertEquals(
                    1L,
                    turnos.stream()
                            .filter(turno ->
                                    turno.getEstado() == EstadoTurno.CANCELADO)
                            .count());
        }
    }

    @Test
    void conservaReservasDeMascotasInactivasAlComprobarDisponibilidad() {
        LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(9, 0);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null)),
                    inicio);

            new ServicioClientes(fabrica).darDeBajaMascota(
                    datos.clienteId(), "F-1");

            DatosInvalidosException conflicto = assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-2", datos.veterinarioId(),
                            List.of(new ServicioSolicitado(
                                    datos.consultaId(), null)),
                            inicio));

            assertTrue(conflicto.getMessage().contains("veterinario"));

            servicio.registrarTurno(
                    datos.clienteId(), "F-2", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null)),
                    inicio.plusHours(1));

            assertThrows(
                    EntidadInactivaException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-1", datos.veterinarioId(),
                            List.of(new ServicioSolicitado(
                                    datos.consultaId(), null)),
                            inicio.plusHours(2)));
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            assertEquals(
                    2,
                    new ServicioTurnos(fabrica).listarTurnos().size());
        }
    }

    @Test
    void rechazaServiciosRepetidosYDuracionPersonalizadaFueraDeGuarderia() {
        LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(9, 0);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-1", datos.veterinarioId(),
                            List.of(
                                    new ServicioSolicitado(
                                            datos.consultaId(), null),
                                    new ServicioSolicitado(
                                            datos.consultaId(), null)),
                            inicio));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarTurno(
                            datos.clienteId(), "F-1", datos.veterinarioId(),
                            List.of(new ServicioSolicitado(
                                    datos.consultaId(), 10)),
                            inicio));

            assertTrue(servicio.listarTurnos().isEmpty());

            servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null)),
                    inicio);
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            assertEquals(
                    1,
                    new ServicioTurnos(fabrica).listarTurnos().size());
        }
    }

    @Test
    void conservaLaEstadiaCompletaHastaElCierreAlReabrirLaBase() {
        LocalDate fecha = LocalDate.now().plusDays(3);
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);
            servicio.registrarTurno(datos.clienteId(), "F-1", null,
                    List.of(new ServicioSolicitado(datos.guarderiaId(), 780)), fecha.atTime(8, 0));
            servicio.registrarTurno(datos.clienteId(), "F-2", null,
                    List.of(new ServicioSolicitado(datos.guarderiaId(), 1)), fecha.atTime(20, 59));
        }
        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            List<Turno> turnos = new ServicioTurnos(fabrica).listarTurnos();
            assertEquals(2, turnos.size());
            for (Turno turno : turnos) {
                assertEquals(fecha.atTime(21, 0), turno.calcularFechaHoraFin());
                assertEquals(0, new BigDecimal("15000").compareTo(turno.calcularImporte()));
                assertTrue(turno.getVeterinario().isEmpty());
            }
            assertEquals(List.of(780, 1), turnos.stream().map(Turno::calcularDuracionTotal).toList());
        }
    }

    @Test
    void rechazaHorariosInvalidosDesdeLaBaseYPermiteOtraReserva() {
        LocalDate fecha = LocalDate.now().plusDays(3);
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);
            ServicioTurnos servicio = new ServicioTurnos(fabrica);
            assertThrows(DatosInvalidosException.class, () -> servicio.registrarTurno(
                    datos.clienteId(), "F-1", null,
                    List.of(new ServicioSolicitado(datos.guarderiaId(), 120)), fecha.atTime(7, 59)));
            assertThrows(DatosInvalidosException.class, () -> servicio.registrarTurno(
                    datos.clienteId(), "F-1", null,
                    List.of(new ServicioSolicitado(datos.guarderiaId(), 61)), fecha.atTime(20, 0)));
            // Se valida el comienzo real de la guardería, después de la consulta.
            assertThrows(DatosInvalidosException.class, () -> servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null),
                            new ServicioSolicitado(datos.guarderiaId(), 60)), fecha.atTime(19, 31)));
            assertTrue(servicio.listarTurnos().isEmpty());
            servicio.registrarTurno(datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(datos.consultaId(), null),
                            new ServicioSolicitado(datos.guarderiaId(), 60)), fecha.atTime(19, 30));
        }
        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            Turno turno = new ServicioTurnos(fabrica).listarTurnos().get(0);
            assertEquals(fecha.atTime(20, 0), turno.calcularInicioDetalle(turno.getDetalles().get(1)));
            assertEquals(fecha.atTime(21, 0), turno.calcularFechaHoraFin());
        }
    }

    private Datos prepararDatos(EntityManagerFactory fabrica) {
        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                Cliente cliente = new Cliente(
                        "Ana", "Perez", "123", "123456", "");

                for (int i = 1; i <= 12; i++) {
                    cliente.registrarMascota(
                            "F-" + i,
                            "Mascota " + i,
                            Especie.PERRO,
                            "",
                            LocalDate.now().minusYears(3));
                }

                Veterinario veterinario = new Veterinario(
                        "MAT-123", "Laura", "Sosa");

                ConsultaMedica consulta = new ConsultaMedica(
                        "Consulta",
                        new BigDecimal("20000.125"),
                        30);

                Peluqueria peluqueria = new Peluqueria(
                        "Peluquería",
                        new BigDecimal("10000.25"),
                        45);

                Guarderia guarderia = new Guarderia(
                        "Guardería",
                        new BigDecimal("15000"),
                        60,
                        10);

                Guarderia otraGuarderia = new Guarderia(
                        "Guardería extendida",
                        new BigDecimal("17000"),
                        120,
                        10);

                em.persist(cliente);
                em.persist(veterinario);
                em.persist(consulta);
                em.persist(peluqueria);
                em.persist(guarderia);
                em.persist(otraGuarderia);

                em.getTransaction().commit();

                return new Datos(
                        cliente.getId(),
                        identificador(fabrica, veterinario),
                        identificador(fabrica, consulta),
                        identificador(fabrica, peluqueria),
                        identificador(fabrica, guarderia),
                        identificador(fabrica, otraGuarderia));

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private Long identificador(
            EntityManagerFactory fabrica,
            Object entidad) {

        return (Long) fabrica.getPersistenceUnitUtil()
                .getIdentifier(entidad);
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("alta-turnos")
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

    private record Datos(
            Long clienteId,
            Long veterinarioId,
            Long consultaId,
            Long peluqueriaId,
            Long guarderiaId,
            Long otraGuarderiaId) {
    }
}