package com.veterinaria.persistencia;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ClienteMascotaPersistenciaTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaClienteYMascotaYLosRecuperaAlReabrir() {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("veterinaria")
                        .toAbsolutePath()
                        .toString()
                        .replace('\\', '/');

        Cliente ana = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Cliente bruno = new Cliente(
                "Bruno", "Lopez", "456", "654321", "");

        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        Mascota toby = ana.registrarMascota(
                "F-1", "Toby", Especie.PERRO, "", nacimiento);

        Mascota luna = ana.registrarMascota(
                "F-2", "Luna", Especie.GATO, "", nacimiento);

        luna.darDeBaja();

        Long clienteId;
        Long clienteSinMascotasId;

        // Guardar mediante el repositorio.
        try (
                EntityManagerFactory fabrica = Persistence.createEntityManagerFactory(
                        "veterinariaPU",
                        Map.of(
                                "jakarta.persistence.jdbc.url", url,
                                "hibernate.hbm2ddl.auto", "create",
                                "hibernate.show_sql", "false"));
                EntityManager em = fabrica.createEntityManager()) {
            RepositorioClientes repositorio = new RepositorioClientes(em);

            em.getTransaction().begin();

            try {
                repositorio.guardar(ana);
                repositorio.guardar(bruno);
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw e;
            }

            clienteId = ana.getId();
            clienteSinMascotasId = bruno.getId();

            assertNotNull(clienteId);
            assertNotNull(clienteSinMascotasId);
        }

        Cliente recuperado;
        List<Cliente> listado;

        // Reabrir y consultar mediante el repositorio.
        try (
                EntityManagerFactory fabrica = Persistence.createEntityManagerFactory(
                        "veterinariaPU",
                        Map.of(
                                "jakarta.persistence.jdbc.url", url,
                                "hibernate.hbm2ddl.auto", "validate",
                                "hibernate.show_sql", "false"));
                EntityManager em = fabrica.createEntityManager()) {
            RepositorioClientes repositorio = new RepositorioClientes(em);

            recuperado = repositorio.buscarPorId(clienteId)
                    .orElseThrow();

            listado = repositorio.listar();

            assertTrue(
                    repositorio.buscarPorId(Long.MAX_VALUE).isEmpty());
        }

        // Las comprobaciones se realizan con la sesión cerrada.
        assertNotSame(ana, recuperado);
        assertEquals("Ana", recuperado.getNombre());
        assertEquals("Perez", recuperado.getApellido());
        assertEquals("123", recuperado.getDni());
        assertEquals(
                "123456", recuperado.getTelefono().orElseThrow());
        assertTrue(recuperado.getEmail().isEmpty());

        assertEquals(2, listado.size());
        assertTrue(listado.contains(recuperado));

        Cliente sinMascotas = listado.stream()
                .filter(cliente -> cliente.getId().equals(clienteSinMascotasId))
                .findFirst()
                .orElseThrow();

        assertTrue(sinMascotas.getMascotas().isEmpty());

        List<Mascota> mascotas = recuperado.getMascotas();
        assertEquals(2, mascotas.size());

        Mascota tobyRecuperado = mascotas.stream()
                .filter(mascota -> mascota.getNumeroFicha().equals("F-1"))
                .findFirst()
                .orElseThrow();

        assertNotSame(toby, tobyRecuperado);
        assertEquals("Toby", tobyRecuperado.getNombre());
        assertEquals(Especie.PERRO, tobyRecuperado.getEspecie());
        assertEquals(nacimiento, tobyRecuperado.getFechaNacimiento());
        assertTrue(tobyRecuperado.getRaza().isEmpty());
        assertTrue(tobyRecuperado.estaActiva());
        assertSame(recuperado, tobyRecuperado.getCliente());

        Mascota lunaRecuperada = mascotas.stream()
                .filter(mascota -> mascota.getNumeroFicha().equals("F-2"))
                .findFirst()
                .orElseThrow();

        assertEquals(Especie.GATO, lunaRecuperada.getEspecie());
        assertFalse(lunaRecuperada.estaActiva());
    }

    @Test
    void actualizaClienteYMascotaSinDuplicarRegistros() {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("actualizacion")
                        .toAbsolutePath()
                        .toString()
                        .replace('\\', '/');

        Cliente ana = new Cliente(
                "Ana", "Perez", "123", "123456", "");

        Mascota toby = ana.registrarMascota(
                "F-1", "Toby", Especie.PERRO, "",
                LocalDate.of(2020, 3, 15));

        // Guardamos los datos iniciales.
        try (
                EntityManagerFactory fabrica = Persistence.createEntityManagerFactory(
                        "veterinariaPU",
                        Map.of(
                                "jakarta.persistence.jdbc.url", url,
                                "hibernate.hbm2ddl.auto", "create",
                                "hibernate.show_sql", "false"));
                EntityManager em = fabrica.createEntityManager()) {
            RepositorioClientes repositorio = new RepositorioClientes(em);

            em.getTransaction().begin();

            try {
                repositorio.guardar(ana);
                em.getTransaction().commit();
            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw e;
            }
        }

        Long idOriginal = ana.getId();
        assertNotNull(idOriginal);

        // Modificamos los objetos después de cerrar el EntityManager.
        ana.actualizarContacto("654321", "ana@ejemplo.com");
        toby.darDeBaja();

        Cliente recuperado;
        int cantidadClientes;

        try (
                EntityManagerFactory fabrica = Persistence.createEntityManagerFactory(
                        "veterinariaPU",
                        Map.of(
                                "jakarta.persistence.jdbc.url", url,
                                "hibernate.hbm2ddl.auto", "validate",
                                "hibernate.show_sql", "false"))) {
            // Guardamos las modificaciones en otro EntityManager.
            try (EntityManager em = fabrica.createEntityManager()) {
                RepositorioClientes repositorio = new RepositorioClientes(em);

                em.getTransaction().begin();

                try {
                    repositorio.guardar(ana);
                    em.getTransaction().commit();
                } catch (RuntimeException e) {
                    if (em.getTransaction().isActive()) {
                        em.getTransaction().rollback();
                    }
                    throw e;
                }
            }

            // Consultamos nuevamente desde la base de datos.
            try (EntityManager em = fabrica.createEntityManager()) {
                RepositorioClientes repositorio = new RepositorioClientes(em);

                recuperado = repositorio.buscarPorId(idOriginal)
                        .orElseThrow();

                cantidadClientes = repositorio.listar().size();
            }
        }

        assertEquals(1, cantidadClientes);
        assertEquals(idOriginal, recuperado.getId());
        assertEquals(
                "654321",
                recuperado.getTelefono().orElseThrow());
        assertEquals(
                "ana@ejemplo.com",
                recuperado.getEmail().orElseThrow());

        assertEquals(1, recuperado.getMascotas().size());

        Mascota mascotaRecuperada = recuperado.getMascotas().get(0);

        assertEquals("F-1", mascotaRecuperada.getNumeroFicha());
        assertEquals("Toby", mascotaRecuperada.getNombre());
        assertFalse(mascotaRecuperada.estaActiva());
        assertSame(recuperado, mascotaRecuperada.getCliente());
    }
}