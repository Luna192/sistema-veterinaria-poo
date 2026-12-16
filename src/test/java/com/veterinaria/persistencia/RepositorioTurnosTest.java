package com.veterinaria.persistencia;

import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Peluqueria;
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
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RepositorioTurnosTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaBuscaYListaTurnosCompletosEnOrdenCronologico() {
        LocalDate hoy = LocalDate.now();
        LocalDate fecha = hoy.plusDays(3);

        Cliente ana = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Mascota toby = ana.registrarMascota(
                "F-1", "Toby", Especie.PERRO, "",
                hoy.minusYears(3));

        Mascota luna = ana.registrarMascota(
                "F-2", "Luna", Especie.GATO, "",
                hoy.minusYears(2));

        DetalleTurno consulta = new DetalleTurno(
                new ConsultaMedica(
                        "Consulta",
                        new BigDecimal("20000.125"),
                        30));

        DetalleTurno vacunacion = new DetalleTurno(
                new Vacunacion(
                        "Vacunación",
                        new BigDecimal("15000.50"),
                        15));

        Turno posterior = new Turno(
                toby,
                new Veterinario("MAT-123", "Laura", "Sosa"),
                List.of(consulta, vacunacion),
                fecha.atTime(10, 0));

        posterior.confirmar();
        transcurrirReserva(posterior);

        posterior.registrarResultado(
                consulta, "Sin alteraciones", "");

        posterior.registrarVacunacion(
                vacunacion,
                new Vacuna("Antirrábica", "Rabia", 12),
                hoy,
                Optional.empty());

        posterior.marcarAtendido();

        Turno anterior = new Turno(
                luna,
                null,
                List.of(new DetalleTurno(new Peluqueria(
                        "Baño",
                        new BigDecimal("8000.75"),
                        45))),
                fecha.atTime(9, 0));

        anterior.cancelar(
                anterior.getFechaHoraInicio().minusDays(2));
        transcurrirReserva(anterior);
        fecha = fecha.minusDays(30);

        Long posteriorId;

        try (EntityManagerFactory fabrica = crearFabrica("create");
             EntityManager em = fabrica.createEntityManager()) {

            guardarConReferencias(em, posterior, anterior);

            posteriorId = (Long) fabrica.getPersistenceUnitUtil()
                    .getIdentifier(posterior);

            assertNotNull(posteriorId);
        }

        List<Turno> turnos;
        Turno encontrado;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
             EntityManager em = fabrica.createEntityManager()) {

            RepositorioTurnos repositorio =
                    new RepositorioTurnos(em);

            turnos = repositorio.listar();

            encontrado = repositorio.buscarPorId(posteriorId)
                    .orElseThrow();

            assertTrue(
                    repositorio.buscarPorId(Long.MAX_VALUE).isEmpty());
        }

        assertEquals(2, turnos.size());

        assertEquals(
                fecha.atTime(9, 0),
                turnos.get(0).getFechaHoraInicio());

        assertEquals(
                fecha.atTime(10, 0),
                turnos.get(1).getFechaHoraInicio());

        assertSame(turnos.get(1), encontrado);

        Turno cancelado = turnos.get(0);

        assertEquals(
                EstadoTurno.CANCELADO,
                cancelado.getEstado());

        assertTrue(cancelado.getVeterinario().isEmpty());

        assertTrue(
                cancelado.getDetalles().get(0)
                        .getAplicacionVacuna().isEmpty());

        assertEquals(
                "Luna",
                cancelado.getMascota().getNombre());

        assertEquals(
                EstadoTurno.ATENDIDO,
                encontrado.getEstado());

        assertEquals(
                "Toby",
                encontrado.getMascota().getNombre());

        assertEquals(
                "Ana",
                encontrado.getMascota().getCliente().getNombre());

        assertEquals(2, encontrado.getDetalles().size());

        assertInstanceOf(
                ConsultaMedica.class,
                encontrado.getDetalles().get(0).getServicio());

        assertInstanceOf(
                Vacunacion.class,
                encontrado.getDetalles().get(1).getServicio());

        assertEquals(
                "Sin alteraciones",
                encontrado.getDetalles().get(0)
                        .getDiagnostico().orElseThrow());

        assertEquals(
                0,
                new BigDecimal("35000.625")
                        .compareTo(encontrado.calcularImporte()));

        AplicacionVacuna aplicacion = encontrado.getDetalles().get(1)
                .getAplicacionVacuna()
                .orElseThrow();

        assertEquals(hoy, aplicacion.getFechaAplicacion());

        assertEquals(
                "Antirrábica",
                aplicacion.getVacuna().getNombreComercial());

        assertSame(
                encontrado.getMascota(),
                aplicacion.getMascota());

        assertSame(
                encontrado.getVeterinario().orElseThrow(),
                aplicacion.getVeterinario());

        assertThrows(
                UnsupportedOperationException.class,
                () -> turnos.clear());
    }

    @Test
    void actualizaTurnoDesvinculadoSinDuplicarSusDetalles() {
        Cliente ana = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Mascota toby = ana.registrarMascota(
                "F-1", "Toby", Especie.PERRO, "",
                LocalDate.now().minusYears(3));

        Turno original = new Turno(
                toby,
                null,
                List.of(
                        new DetalleTurno(new Peluqueria(
                                "Baño",
                                new BigDecimal("8000.75"),
                                45)),
                        new DetalleTurno(
                                new Guarderia(
                                        "Guardería",
                                        new BigDecimal("12000.25"),
                                        60,
                                        10),
                                120)),
                LocalDate.now().plusDays(3).atTime(9, 0));

        Long identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create");
             EntityManager em = fabrica.createEntityManager()) {

            guardarConReferencias(em, original);

            identificador = (Long) fabrica.getPersistenceUnitUtil()
                    .getIdentifier(original);
        }

        original.confirmar();

        original.getDetalles().get(0)
                .registrarObservaciones("Corte corto");

        try (EntityManagerFactory fabrica = crearFabrica("validate");
             EntityManager em = fabrica.createEntityManager()) {

            RepositorioTurnos repositorio =
                    new RepositorioTurnos(em);

            ejecutarEnTransaccion(
                    em,
                    () -> repositorio.guardar(original));

            assertNotSame(
                    original,
                    repositorio.buscarPorId(identificador)
                            .orElseThrow());
        }

        List<Turno> turnos;
        long cantidadDetalles;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
             EntityManager em = fabrica.createEntityManager()) {

            turnos = new RepositorioTurnos(em).listar();

            cantidadDetalles = em.createQuery(
                    "select count(d) from DetalleTurno d",
                    Long.class)
                    .getSingleResult();
        }

        assertEquals(1, turnos.size());
        assertEquals(2L, cantidadDetalles);

        Turno recuperado = turnos.get(0);

        assertEquals(
                EstadoTurno.CONFIRMADO,
                recuperado.getEstado());

        assertEquals(2, recuperado.getDetalles().size());

        assertInstanceOf(
                Peluqueria.class,
                recuperado.getDetalles().get(0).getServicio());

        assertInstanceOf(
                Guarderia.class,
                recuperado.getDetalles().get(1).getServicio());

        assertEquals(
                "Corte corto",
                recuperado.getDetalles().get(0)
                        .getObservaciones().orElseThrow());

        assertEquals(
                120,
                recuperado.getDetalles().get(1)
                        .getDuracionMinutos());

        assertEquals(
                60,
                recuperado.getDetalles().get(1)
                        .getServicio().getDuracionMinutos());

        assertEquals(
                0,
                new BigDecimal("20001.00")
                        .compareTo(recuperado.calcularImporte()));
    }

    private void guardarConReferencias(
            EntityManager em,
            Turno... turnos) {

        ejecutarEnTransaccion(em, () -> {
            RepositorioTurnos repositorio =
                    new RepositorioTurnos(em);

            for (Turno turno : turnos) {
                em.persist(turno.getMascota().getCliente());

                turno.getVeterinario().ifPresent(
                        veterinario -> em.persist(veterinario));

                for (DetalleTurno detalle : turno.getDetalles()) {
                    em.persist(detalle.getServicio());

                    detalle.getAplicacionVacuna().ifPresent(
                            aplicacion -> em.persist(
                                    aplicacion.getVacuna()));
                }

                repositorio.guardar(turno);
            }
        });
    }

    private void ejecutarEnTransaccion(
            EntityManager em,
            Runnable tarea) {

        em.getTransaction().begin();

        try {
            tarea.run();
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }

            throw e;
        }
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("repositorio-turnos")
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
