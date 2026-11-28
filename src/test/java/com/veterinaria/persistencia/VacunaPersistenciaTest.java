package com.veterinaria.persistencia;

import com.veterinaria.modelo.Vacuna;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class VacunaPersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaVacunaYLaRecuperaAlReabrir() {
        Vacuna original = new Vacuna("Antirrábica", "Rabia", 12);
        Object identificador;

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            em.getTransaction().begin();

            try {
                em.persist(original);
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }

            identificador = fabrica.getPersistenceUnitUtil()
                .getIdentifier(original);

            assertNotNull(identificador);
        }

        Vacuna recuperada;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperada = em.find(Vacuna.class, identificador);
        }

        assertNotNull(recuperada);
        assertNotSame(original, recuperada);
        assertEquals("Antirrábica", recuperada.getNombreComercial());
        assertEquals("Rabia", recuperada.getEnfermedadQuePreviene());
        assertEquals(12, recuperada.getPeriodicidadMeses());
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
            + carpetaTemporal.resolve("vacunas")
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
