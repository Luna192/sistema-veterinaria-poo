package com.veterinaria.persistencia;

import com.veterinaria.modelo.Especialidad;
import com.veterinaria.modelo.Veterinario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class VeterinarioPersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaVeterinariosYEspecialidadesYLosRecuperaAlReabrir() {
        Veterinario laura = new Veterinario("MAT-123", "Laura", "Sosa");
        laura.agregarEspecialidad(Especialidad.CLINICA_GENERAL);
        laura.agregarEspecialidad(Especialidad.DERMATOLOGIA);

        Veterinario bruno = new Veterinario("MAT-456", "Bruno", "Lopez");

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            em.getTransaction().begin();

            try {
                em.persist(laura);
                em.persist(bruno);
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw e;
            }

            assertNotNull(
                fabrica.getPersistenceUnitUtil().getIdentifier(laura)
            );
            assertNotNull(
                fabrica.getPersistenceUnitUtil().getIdentifier(bruno)
            );
        }

        List<Veterinario> recuperados;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperados = em.createQuery(
                "select distinct v from Veterinario v "
                    + "left join fetch v.especialidades "
                    + "order by v.matricula",
                Veterinario.class
            ).getResultList();
        }

        assertEquals(2, recuperados.size());

        Veterinario lauraRecuperada = recuperados.stream()
            .filter(veterinario ->
                veterinario.getMatricula().equals("MAT-123")
            )
            .findFirst()
            .orElseThrow();

        assertNotSame(laura, lauraRecuperada);
        assertEquals("Laura", lauraRecuperada.getNombre());
        assertEquals("Sosa", lauraRecuperada.getApellido());
        assertEquals(
            Set.of(
                Especialidad.CLINICA_GENERAL,
                Especialidad.DERMATOLOGIA
            ),
            lauraRecuperada.getEspecialidades()
        );

        Veterinario brunoRecuperado = recuperados.stream()
            .filter(veterinario ->
                veterinario.getMatricula().equals("MAT-456")
            )
            .findFirst()
            .orElseThrow();

        assertNotSame(bruno, brunoRecuperado);
        assertEquals("Bruno", brunoRecuperado.getNombre());
        assertEquals("Lopez", brunoRecuperado.getApellido());
        assertTrue(brunoRecuperado.getEspecialidades().isEmpty());
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
            + carpetaTemporal.resolve("veterinarios")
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
