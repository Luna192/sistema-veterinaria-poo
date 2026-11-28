package com.veterinaria.persistencia;

import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Vacunacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ServicioPersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void recuperaLosCuatroTiposDeServicioYConservaSusDatos() {
        List<Servicio> originales = List.of(
            new ConsultaMedica("Consulta", new BigDecimal("20000.125"), 30),
            new Vacunacion("Vacunacion", new BigDecimal("15000.50"), 15),
            new Peluqueria("Peluqueria", new BigDecimal("10000.25"), 45),
            new Guarderia("Guarderia", new BigDecimal("12000.75"), 60, 10)
        );

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            guardar(em, originales);
        }

        List<Servicio> recuperados;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperados = em.createQuery(
                "select s from Servicio s order by s.nombre",
                Servicio.class
            ).getResultList();
        }

        assertEquals(4, recuperados.size());

        ConsultaMedica consulta = buscarServicio(recuperados, ConsultaMedica.class);

        assertEquals("Consulta", consulta.getNombre());
        assertEquals(30, consulta.getDuracionMinutos());
        assertEquals(
            0,
            new BigDecimal("20000.125").compareTo(consulta.calcularImporte())
        );
        assertTrue(consulta.requiereVeterinario());
        assertTrue(consulta.requiereRegistroMedico());

        Vacunacion vacunacion = buscarServicio(recuperados, Vacunacion.class);

        assertEquals("Vacunacion", vacunacion.getNombre());
        assertEquals(15, vacunacion.getDuracionMinutos());
        assertEquals(
            0,
            new BigDecimal("15000.50").compareTo(vacunacion.calcularImporte())
        );
        assertTrue(vacunacion.requiereVeterinario());
        assertFalse(vacunacion.requiereRegistroMedico());

        Peluqueria peluqueria = buscarServicio(recuperados, Peluqueria.class);

        assertEquals("Peluqueria", peluqueria.getNombre());
        assertEquals(45, peluqueria.getDuracionMinutos());
        assertEquals(
            0,
            new BigDecimal("10000.25").compareTo(peluqueria.calcularImporte())
        );
        assertFalse(peluqueria.requiereVeterinario());
        assertFalse(peluqueria.requiereRegistroMedico());
        assertTrue(peluqueria.admiteEspecie(Especie.PERRO));
        assertTrue(peluqueria.admiteEspecie(Especie.GATO));
        assertFalse(peluqueria.admiteEspecie(null));

        Guarderia guarderia = buscarServicio(recuperados, Guarderia.class);

        assertEquals("Guarderia", guarderia.getNombre());
        assertEquals(60, guarderia.getDuracionMinutos());
        assertEquals(
            0,
            new BigDecimal("12000.75").compareTo(guarderia.calcularImporte())
        );
        assertEquals(10, guarderia.getCupoMaximo());
        assertTrue(guarderia.tieneCupo(9));
        assertFalse(guarderia.tieneCupo(10));
        assertFalse(guarderia.requiereVeterinario());
        assertFalse(guarderia.requiereRegistroMedico());
    }

    @Test
    void conservaLaActualizacionDePrecioAlReabrir() {
        Object identificador;

        try (
            EntityManagerFactory fabrica = crearFabrica("create");
            EntityManager em = fabrica.createEntityManager()
        ) {
            Servicio original = new ConsultaMedica(
                "Consulta", new BigDecimal("20000.125"), 30
            );

            guardar(em, List.of(original));

            identificador = fabrica.getPersistenceUnitUtil()
                .getIdentifier(original);

            assertNotNull(identificador);

            em.clear();
            em.getTransaction().begin();

            try {
                Servicio servicio = em.find(Servicio.class, identificador);

                servicio.actualizarPrecio(new BigDecimal("25000.875"));

                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }

        Servicio recuperado;

        try (
            EntityManagerFactory fabrica = crearFabrica("validate");
            EntityManager em = fabrica.createEntityManager()
        ) {
            recuperado = em.find(Servicio.class, identificador);
        }

        assertNotNull(recuperado);
        assertInstanceOf(ConsultaMedica.class, recuperado);
        assertEquals("Consulta", recuperado.getNombre());
        assertEquals(30, recuperado.getDuracionMinutos());
        assertEquals(
            0,
            new BigDecimal("25000.875").compareTo(recuperado.calcularImporte())
        );
    }

    private void guardar(EntityManager em, List<Servicio> servicios) {
        em.getTransaction().begin();

        try {
            for (Servicio servicio : servicios) {
                em.persist(servicio);
            }

            em.getTransaction().commit();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }

            throw e;
        }
    }

    private <T extends Servicio> T buscarServicio(
            List<Servicio> servicios, Class<T> tipo) {

        return servicios.stream()
            .filter(tipo::isInstance)
            .map(tipo::cast)
            .findFirst()
            .orElseThrow();
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
            + carpetaTemporal.resolve("servicios")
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