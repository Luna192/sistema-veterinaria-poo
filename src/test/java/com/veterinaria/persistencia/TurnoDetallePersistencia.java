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
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TurnoDetallePersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void conservaOrdenPreciosResultadosYVacunacionAlReabrir() {
        LocalDate fechaAplicacion = LocalDate.now();
        LocalDateTime inicio = fechaAplicacion.minusDays(27).atTime(9, 0);

        Mascota mascota = crearMascota();
        Veterinario veterinario = new Veterinario(
                "MAT-123", "Laura", "Sosa");

        Peluqueria peluqueria = new Peluqueria(
                "Peluquería", new BigDecimal("10000.25"), 45);

        ConsultaMedica consulta = new ConsultaMedica(
                "Consulta", new BigDecimal("20000.125"), 30);

        Vacunacion vacunacion = new Vacunacion(
                "Vacunación", new BigDecimal("15000.50"), 15);

        Guarderia guarderia = new Guarderia(
                "Guardería", new BigDecimal("12000.75"), 60, 10);

        DetalleTurno detallePeluqueria = new DetalleTurno(peluqueria);
        DetalleTurno detalleConsulta = new DetalleTurno(consulta);
        DetalleTurno detalleVacunacion = new DetalleTurno(vacunacion);
        DetalleTurno detalleGuarderia = new DetalleTurno(guarderia, 180);

        Turno original = new Turno(
                mascota,
                veterinario,
                List.of(
                        detallePeluqueria,
                        detalleConsulta,
                        detalleVacunacion,
                        detalleGuarderia),
                inicio.plusDays(30));

        String diagnostico = ("Control clínico: "
                + "sin alteraciones; ".repeat(30)).strip();

        detallePeluqueria.registrarObservaciones("Baño y corte");

        original.confirmar();
        transcurrirReserva(original);

        original.registrarResultado(
                detalleConsulta, diagnostico, "");

        original.registrarVacunacion(
                detalleVacunacion,
                new Vacuna("Antirrábica", "Rabia", 12),
                fechaAplicacion,
                Optional.empty());

        original.marcarAtendido();

        Object identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create");
                EntityManager em = fabrica.createEntityManager()) {

            guardar(em, original);

            identificador = fabrica.getPersistenceUnitUtil()
                    .getIdentifier(original);

            assertNotNull(identificador);

            ejecutarEnTransaccion(
                    em,
                    () -> consulta.actualizarPrecio(
                            new BigDecimal("99999.999")));
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
                EntityManager em = fabrica.createEntityManager()) {

            recuperado = buscarTurno(em, identificador);
        }

        assertNotSame(original, recuperado);
        assertEquals(EstadoTurno.ATENDIDO, recuperado.getEstado());
        assertEquals(inicio, recuperado.getFechaHoraInicio());
        assertEquals("Toby", recuperado.getMascota().getNombre());
        assertEquals(
                "Ana",
                recuperado.getMascota().getCliente().getNombre());

        List<DetalleTurno> detalles = recuperado.getDetalles();

        assertEquals(4, detalles.size());

        assertInstanceOf(
                Peluqueria.class, detalles.get(0).getServicio());
        assertInstanceOf(
                ConsultaMedica.class, detalles.get(1).getServicio());
        assertInstanceOf(
                Vacunacion.class, detalles.get(2).getServicio());
        assertInstanceOf(
                Guarderia.class, detalles.get(3).getServicio());

        assertEquals(
                0,
                new BigDecimal("20000.125")
                        .compareTo(detalles.get(1).getPrecioCongelado()));

        assertEquals(
                0,
                new BigDecimal("99999.999").compareTo(
                        detalles.get(1).getServicio().calcularImporte()));

        assertEquals(
                0,
                new BigDecimal("57001.625")
                        .compareTo(recuperado.calcularImporte()));

        assertEquals(
                List.of(45, 30, 15, 180),
                detalles.stream()
                        .map(DetalleTurno::getDuracionMinutos)
                        .toList());

        assertEquals(
                60,
                detalles.get(3).getServicio().getDuracionMinutos());

        assertEquals(270, recuperado.calcularDuracionTotal());

        assertEquals(
                inicio.plusMinutes(270),
                recuperado.calcularFechaHoraFin());

        long[] desplazamientos = { 0, 45, 75, 90 };

        for (int i = 0; i < detalles.size(); i++) {
            assertEquals(
                    inicio.plusMinutes(desplazamientos[i]),
                    recuperado.calcularInicioDetalle(detalles.get(i)));

            assertEquals(
                    inicio.plusMinutes(
                            desplazamientos[i]
                                    + detalles.get(i).getDuracionMinutos()),
                    recuperado.calcularFinDetalle(detalles.get(i)));
        }

        assertEquals(
                "Baño y corte",
                detalles.get(0).getObservaciones().orElseThrow());

        assertEquals(
                diagnostico,
                detalles.get(1).getDiagnostico().orElseThrow());

        assertTrue(detalles.get(1).getTratamiento().isEmpty());

        AplicacionVacuna aplicacion = detalles.get(2)
                .getAplicacionVacuna()
                .orElseThrow();

        assertEquals(
                fechaAplicacion,
                aplicacion.getFechaAplicacion());

        assertEquals(
                fechaAplicacion.plusMonths(12),
                aplicacion.getFechaProximaDosis());

        assertEquals(
                "Antirrábica",
                aplicacion.getVacuna().getNombreComercial());

        assertSame(
                recuperado.getMascota(),
                aplicacion.getMascota());

        assertSame(
                recuperado.getVeterinario().orElseThrow(),
                aplicacion.getVeterinario());

        assertThrows(
                UnsupportedOperationException.class,
                () -> detalles.clear());

        assertThrows(
                DatosInvalidosException.class,
                () -> new Turno(
                        recuperado.getMascota(),
                        recuperado.getVeterinario().orElseThrow(),
                        List.of(detalles.get(0)),
                        LocalDateTime.now().plusDays(1)));
    }

    @Test
    void conservaTurnoCanceladoSinVeterinarioNiAplicacion() {
        LocalDateTime inicio = LocalDateTime.now()
                .plusDays(3)
                .withNano(123456789);

        Turno original = new Turno(
                crearMascota(),
                null,
                List.of(new DetalleTurno(new Peluqueria(
                        "Baño", new BigDecimal("8000.75"), 45))),
                inicio);

        original.cancelar(inicio.minusDays(2));

        Object identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create");
                EntityManager em = fabrica.createEntityManager()) {

            guardar(em, original);

            identificador = fabrica.getPersistenceUnitUtil()
                    .getIdentifier(original);

            assertNotNull(identificador);
        }

        Turno recuperado;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
                EntityManager em = fabrica.createEntityManager()) {

            recuperado = buscarTurno(em, identificador);
        }

        assertEquals(EstadoTurno.CANCELADO, recuperado.getEstado());
        assertFalse(recuperado.ocupaHorario());
        assertEquals(inicio, recuperado.getFechaHoraInicio());
        assertTrue(recuperado.getVeterinario().isEmpty());
        assertEquals(1, recuperado.getDetalles().size());

        DetalleTurno detalle = recuperado.getDetalles().get(0);

        assertTrue(detalle.getAplicacionVacuna().isEmpty());
        assertEquals("Baño", detalle.getServicio().getNombre());
        assertEquals(45, detalle.getDuracionMinutos());

        assertEquals(
                0,
                new BigDecimal("8000.75")
                        .compareTo(detalle.getPrecioCongelado()));
    }

    @Test
    void persisteVacunacionRegistradaDespuesDeRecuperarElTurno() {
        LocalDate fecha = LocalDate.now();

        Vacuna vacuna = new Vacuna("Antirrábica", "Rabia", 12);

        Turno original = new Turno(
                crearMascota(),
                new Veterinario("MAT-123", "Laura", "Sosa"),
                List.of(new DetalleTurno(new Vacunacion(
                        "Vacunación",
                        new BigDecimal("15000.50"),
                        15))),
                fecha.plusDays(3).atTime(10, 0));

        original.confirmar();
        transcurrirReserva(original);

        Object turnoId;
        Object vacunaId;

        try (EntityManagerFactory fabrica = crearFabrica("create");
                EntityManager em = fabrica.createEntityManager()) {

            guardar(em, original, vacuna);

            turnoId = fabrica.getPersistenceUnitUtil()
                    .getIdentifier(original);

            vacunaId = fabrica.getPersistenceUnitUtil()
                    .getIdentifier(vacuna);
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate");
                EntityManager em = fabrica.createEntityManager()) {

            Turno cargado = em.find(Turno.class, turnoId);
            Vacuna vacunaCargada = em.find(Vacuna.class, vacunaId);

            assertNotNull(cargado);
            assertNotNull(vacunaCargada);

            DetalleTurno detalle = cargado.getDetalles().get(0);

            assertInstanceOf(Vacunacion.class, detalle.getServicio());
            assertTrue(detalle.getAplicacionVacuna().isEmpty());

            ejecutarEnTransaccion(
                    em,
                    () -> cargado.registrarVacunacion(
                            detalle,
                            vacunaCargada,
                            fecha,
                            Optional.empty()));

            AplicacionVacuna nueva = detalle
                    .getAplicacionVacuna()
                    .orElseThrow();

            assertNotNull(
                    fabrica.getPersistenceUnitUtil()
                            .getIdentifier(nueva));
        }

        Turno recuperado;
        long cantidadAplicaciones;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
                EntityManager em = fabrica.createEntityManager()) {

            recuperado = buscarTurno(em, turnoId);

            cantidadAplicaciones = em.createQuery(
                    "select count(a) from AplicacionVacuna a",
                    Long.class)
                    .getSingleResult();
        }

        AplicacionVacuna aplicacion = recuperado.getDetalles().get(0)
                .getAplicacionVacuna()
                .orElseThrow();

        assertEquals(EstadoTurno.CONFIRMADO, recuperado.getEstado());
        assertEquals(1L, cantidadAplicaciones);
        assertEquals(fecha, aplicacion.getFechaAplicacion());

        assertEquals(
                fecha.plusMonths(12),
                aplicacion.getFechaProximaDosis());

        assertEquals(
                "Antirrábica",
                aplicacion.getVacuna().getNombreComercial());

        assertSame(
                recuperado.getMascota(),
                aplicacion.getMascota());

        assertSame(
                recuperado.getVeterinario().orElseThrow(),
                aplicacion.getVeterinario());
    }

    private Mascota crearMascota() {
        Cliente cliente = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        return cliente.registrarMascota(
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                LocalDate.now().minusYears(3));
    }

    private void guardar(
            EntityManager em,
            Turno turno,
            Vacuna... vacunasAdicionales) {

        ejecutarEnTransaccion(em, () -> {
            em.persist(turno.getMascota().getCliente());

            turno.getVeterinario().ifPresent(
                    veterinario -> em.persist(veterinario));

            for (DetalleTurno detalle : turno.getDetalles()) {
                em.persist(detalle.getServicio());

                detalle.getAplicacionVacuna().ifPresent(
                        aplicacion -> em.persist(
                                aplicacion.getVacuna()));
            }

            for (Vacuna vacuna : vacunasAdicionales) {
                em.persist(vacuna);
            }

            em.persist(turno);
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

    private Turno buscarTurno(
            EntityManager em,
            Object identificador) {

        return em.createQuery(
                "select t from Turno t "
                        + "join fetch t.mascota m "
                        + "join fetch m.cliente "
                        + "left join fetch t.veterinario "
                        + "left join fetch t.detalles d "
                        + "left join fetch d.servicio "
                        + "left join fetch d.aplicacionVacuna a "
                        + "left join fetch a.mascota "
                        + "left join fetch a.veterinario "
                        + "left join fetch a.vacuna "
                        + "where t.id = :id order by d.id desc",
                Turno.class)
                .setParameter("id", identificador)
                .getSingleResult();
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("turnos")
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
