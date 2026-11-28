package com.veterinaria.persistencia;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AplicacionVacunaPersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaAplicacionYRecuperaSusFechasYReferenciasAlReabrir() {
        LocalDate fecha = LocalDate.now().minusMonths(2);
        AplicacionVacuna original = crearAplicacion(fecha);
        Object identificador;

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            guardar(em, original);

            identificador = fabrica.getPersistenceUnitUtil()
                .getIdentifier(original);

            assertNotNull(identificador);
        }

        AplicacionVacuna recuperada;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperada = buscarAplicacion(em, identificador);
        }

        assertNotSame(original, recuperada);
        assertEquals(fecha, recuperada.getFechaAplicacion());
        assertEquals(
            fecha.plusMonths(12),
            recuperada.getFechaProximaDosis()
        );

        assertEquals("F-1", recuperada.getMascota().getNumeroFicha());
        assertEquals("Toby", recuperada.getMascota().getNombre());
        assertEquals(
            "Ana",
            recuperada.getMascota().getCliente().getNombre()
        );
        assertEquals(
            "Antirrábica",
            recuperada.getVacuna().getNombreComercial()
        );
        assertEquals(
            "Rabia",
            recuperada.getVacuna().getEnfermedadQuePreviene()
        );
        assertEquals(12, recuperada.getVacuna().getPeriodicidadMeses());
        assertEquals(
            "MAT-123",
            recuperada.getVeterinario().getMatricula()
        );
        assertEquals("Laura", recuperada.getVeterinario().getNombre());

        assertTrue(
            recuperada.estaVigente(fecha.plusMonths(12).minusDays(1))
        );
        assertFalse(recuperada.estaVigente(fecha.plusMonths(12)));
    }

    @Test
    void conservaLaAplicacionCuandoLaMascotaSeDaDeBaja() {
        LocalDate fecha = LocalDate.now().minusMonths(2);
        AplicacionVacuna original = crearAplicacion(fecha);
        Object identificador;

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            guardar(em, original);

            identificador = fabrica.getPersistenceUnitUtil()
                .getIdentifier(original);

            em.getTransaction().begin();

            try {
                original.getMascota().darDeBaja();
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }

        AplicacionVacuna recuperada;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperada = buscarAplicacion(em, identificador);
        }

        assertFalse(recuperada.getMascota().estaActiva());
        assertEquals("Toby", recuperada.getMascota().getNombre());
        assertEquals(fecha, recuperada.getFechaAplicacion());
        assertEquals(
            fecha.plusMonths(12),
            recuperada.getFechaProximaDosis()
        );

        assertThrows(
            EntidadInactivaException.class,
            () -> new AplicacionVacuna(
                recuperada.getMascota(),
                recuperada.getVacuna(),
                recuperada.getVeterinario(),
                LocalDate.now()
            )
        );
    }

    private AplicacionVacuna crearAplicacion(LocalDate fecha) {
        Cliente ana = new Cliente(
            "Ana", "Perez", "123", "123456", ""
        );

        Mascota toby = ana.registrarMascota(
            "F-1", "Toby", Especie.PERRO, "",
            LocalDate.now().minusYears(3)
        );

        Veterinario veterinario = new Veterinario(
            "MAT-123", "Laura", "Sosa"
        );

        Vacuna vacuna = new Vacuna("Antirrábica", "Rabia", 12);

        return new AplicacionVacuna(
            toby, vacuna, veterinario, fecha
        );
    }

    private void guardar(
            EntityManager em, AplicacionVacuna aplicacion) {

        em.getTransaction().begin();

        try {
            em.persist(aplicacion.getMascota().getCliente());
            em.persist(aplicacion.getVeterinario());
            em.persist(aplicacion.getVacuna());
            em.persist(aplicacion);

            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }

            throw e;
        }
    }

    private AplicacionVacuna buscarAplicacion(
            EntityManager em, Object identificador) {

        return em.createQuery(
            "select a from AplicacionVacuna a "
                + "join fetch a.mascota m "
                + "join fetch m.cliente "
                + "join fetch a.vacuna "
                + "join fetch a.veterinario "
                + "where a.id = :id",
            AplicacionVacuna.class
        )
            .setParameter("id", identificador)
            .getSingleResult();
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
            + carpetaTemporal.resolve("aplicaciones")
                .toAbsolutePath()
                .toString()
                .replace('\\', '/');

        return Persistence.createEntityManagerFactory(
            "veterinariaPU",
            Map.of(
                "jakarta.persistence.jdbc.url", url,
                "hibernate.hbm2ddl.auto", accionEsquema,
                "hibernate.show_sql", "false"
            )
        );
    }
}