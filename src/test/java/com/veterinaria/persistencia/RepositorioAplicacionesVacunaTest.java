package com.veterinaria.persistencia;

import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RepositorioAplicacionesVacunaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaYRecuperaAplicacionSinTurnoAlReabrir() {
        LocalDate fecha = LocalDate.now().minusMonths(2);

        AplicacionVacuna original = crearAplicacion(fecha);
        Long identificador;

        try (EntityManagerFactory fabrica = crearFabrica("create");
             EntityManager em = fabrica.createEntityManager()) {

            ejecutarEnTransaccion(em, () -> {
                guardarReferencias(em, original);

                new RepositorioAplicacionesVacuna(em)
                        .guardar(original);
            });

            identificador = identificador(fabrica, original);

            assertNotNull(identificador);
        }

        AplicacionVacuna recuperada;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
             EntityManager em = fabrica.createEntityManager()) {

            RepositorioAplicacionesVacuna repositorio =
                    new RepositorioAplicacionesVacuna(em);

            recuperada = repositorio.buscarPorId(identificador)
                    .orElseThrow();

            assertTrue(
                    repositorio.buscarPorId(Long.MAX_VALUE).isEmpty());
        }

        assertNotSame(original, recuperada);

        assertEquals(
                fecha,
                recuperada.getFechaAplicacion());

        assertEquals(
                fecha.plusMonths(12),
                recuperada.getFechaProximaDosis());

        assertEquals(
                "F-1",
                recuperada.getMascota().getNumeroFicha());

        assertEquals(
                "Toby",
                recuperada.getMascota().getNombre());

        assertEquals(
                "Ana",
                recuperada.getMascota().getCliente().getNombre());

        assertEquals(
                "Antirrábica",
                recuperada.getVacuna().getNombreComercial());

        assertEquals(
                "Rabia",
                recuperada.getVacuna().getEnfermedadQuePreviene());

        assertEquals(
                "MAT-123",
                recuperada.getVeterinario().getMatricula());
    }

    @Test
    void listaAplicacionesConYSinTurnoEnOrdenCronologico() {
        LocalDate hoy = LocalDate.now();

        AplicacionVacuna antigua = crearAplicacion(
                hoy.minusYears(2));

        Vacunacion servicio = new Vacunacion(
                "Vacunación",
                new BigDecimal("15000.50"),
                15);

        DetalleTurno detalle = new DetalleTurno(servicio);

        Turno turno = new Turno(
                antigua.getMascota(),
                antigua.getVeterinario(),
                List.of(detalle),
                LocalDateTime.now().plusMinutes(5));

        turno.confirmar();
        transcurrirReserva(turno);

        AplicacionVacuna reciente = turno.registrarVacunacion(
                detalle,
                antigua.getVacuna(),
                hoy,
                Optional.of(antigua));

        Long turnoId;

        try (EntityManagerFactory fabrica = crearFabrica("create");
             EntityManager em = fabrica.createEntityManager()) {

            ejecutarEnTransaccion(em, () -> {
                guardarReferencias(em, antigua);
                em.persist(servicio);

                RepositorioAplicacionesVacuna repositorio =
                        new RepositorioAplicacionesVacuna(em);

                repositorio.guardar(reciente);
                repositorio.guardar(antigua);

                new RepositorioTurnos(em).guardar(turno);
            });

            turnoId = identificador(fabrica, turno);

            ejecutarEnTransaccion(
                    em,
                    () -> antigua.getMascota().darDeBaja());
        }

        List<AplicacionVacuna> aplicaciones;
        Turno recuperado;
        long cantidadDetalles;

        try (EntityManagerFactory fabrica = crearFabrica("validate");
             EntityManager em = fabrica.createEntityManager()) {

            aplicaciones = new RepositorioAplicacionesVacuna(em)
                    .listar();

            recuperado = new RepositorioTurnos(em)
                    .buscarPorId(turnoId)
                    .orElseThrow();

            cantidadDetalles = em.createQuery(
                    "select count(d) from DetalleTurno d",
                    Long.class)
                    .getSingleResult();
        }

        assertEquals(2, aplicaciones.size());

        assertEquals(
                hoy.minusYears(2),
                aplicaciones.get(0).getFechaAplicacion());

        assertEquals(
                hoy,
                aplicaciones.get(1).getFechaAplicacion());

        assertEquals(1L, cantidadDetalles);

        assertSame(
                aplicaciones.get(1),
                recuperado.getDetalles().get(0)
                        .getAplicacionVacuna().orElseThrow());

        assertSame(
                aplicaciones.get(0).getMascota(),
                aplicaciones.get(1).getMascota());

        assertSame(
                aplicaciones.get(0).getVacuna(),
                aplicaciones.get(1).getVacuna());

        assertSame(
                aplicaciones.get(0).getVeterinario(),
                aplicaciones.get(1).getVeterinario());

        assertFalse(
                aplicaciones.get(0).getMascota().estaActiva());

        assertEquals(
                "Ana",
                aplicaciones.get(1).getMascota()
                        .getCliente().getNombre());

        assertThrows(
                UnsupportedOperationException.class,
                () -> aplicaciones.clear());
    }

    private AplicacionVacuna crearAplicacion(LocalDate fecha) {
        Cliente cliente = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Mascota mascota = cliente.registrarMascota(
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                LocalDate.now().minusYears(3));

        return new AplicacionVacuna(
                mascota,
                new Vacuna("Antirrábica", "Rabia", 12),
                new Veterinario("MAT-123", "Laura", "Sosa"),
                fecha);
    }

    private void guardarReferencias(
            EntityManager em,
            AplicacionVacuna aplicacion) {

        em.persist(aplicacion.getMascota().getCliente());
        em.persist(aplicacion.getVeterinario());
        em.persist(aplicacion.getVacuna());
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

    private Long identificador(
            EntityManagerFactory fabrica,
            Object entidad) {

        return (Long) fabrica.getPersistenceUnitUtil()
                .getIdentifier(entidad);
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("repositorio-aplicaciones")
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
