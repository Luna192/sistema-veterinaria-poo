package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ServicioClientesTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void registraClienteYLoRecuperaAlReabrir() {
        Cliente original;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            original = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            assertNotNull(original.getId());
        }

        List<Cliente> recuperados;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            recuperados = servicio.listarClientes();
        }

        assertEquals(1, recuperados.size());

        Cliente recuperado = recuperados.get(0);

        assertNotSame(original, recuperado);
        assertEquals(original.getId(), recuperado.getId());
        assertEquals("Ana", recuperado.getNombre());
        assertEquals("Perez", recuperado.getApellido());
        assertEquals("123", recuperado.getDni());
        assertEquals(
            "123456",
            recuperado.getTelefono().orElseThrow()
        );
        assertTrue(recuperado.getEmail().isEmpty());
        assertTrue(recuperado.getMascotas().isEmpty());
    }

    @Test
    void rechazaClienteInvalidoYPermiteRegistrarOtro() {
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.registrarCliente(
                    "Ana", "Perez", "123", "", ""
                )
            );

            assertTrue(servicio.listarClientes().isEmpty());

            Cliente valido = servicio.registrarCliente(
                "Bruno", "Lopez", "456", "654321", ""
            );

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(1, clientes.size());
            assertEquals(
                valido.getId(),
                clientes.get(0).getId()
            );
        }
    }

    @Test
    void registraMascotaYLaRecuperaAlReabrir() {
        Long clienteId;
        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            clienteId = ana.getId();

            Mascota nueva = servicio.registrarMascota(
                clienteId,
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                nacimiento
            );

            assertEquals(clienteId, nueva.getCliente().getId());
            assertTrue(nueva.estaActiva());
        }

        List<Cliente> clientes;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            clientes = servicio.listarClientes();
        }

        assertEquals(1, clientes.size());

        Cliente recuperado = clientes.get(0);

        assertEquals(clienteId, recuperado.getId());
        assertEquals(1, recuperado.getMascotas().size());

        Mascota mascota = recuperado.getMascotas().get(0);

        assertEquals("F-1", mascota.getNumeroFicha());
        assertEquals("Toby", mascota.getNombre());
        assertEquals(Especie.PERRO, mascota.getEspecie());
        assertEquals(nacimiento, mascota.getFechaNacimiento());
        assertTrue(mascota.getRaza().isEmpty());
        assertTrue(mascota.estaActiva());
        assertSame(recuperado, mascota.getCliente());
    }

    @Test
    void rechazaFichaRepetidaEntreClientesSinAgregarMascota() {
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            Cliente bruno = servicio.registrarCliente(
                "Bruno", "Lopez", "456", "654321", ""
            );

            servicio.registrarMascota(
                ana.getId(),
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                LocalDate.of(2020, 3, 15)
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.registrarMascota(
                    bruno.getId(),
                    " F-1 ",
                    "Luna",
                    Especie.GATO,
                    "",
                    LocalDate.of(2021, 5, 10)
                )
            );

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(2, clientes.size());

            Cliente anaRecuperada = clientes.stream()
                .filter(cliente ->
                    cliente.getId().equals(ana.getId())
                )
                .findFirst()
                .orElseThrow();

            Cliente brunoRecuperado = clientes.stream()
                .filter(cliente ->
                    cliente.getId().equals(bruno.getId())
                )
                .findFirst()
                .orElseThrow();

            assertEquals(1, anaRecuperada.getMascotas().size());
            assertEquals(
                "Toby",
                anaRecuperada.getMascotas().get(0).getNombre()
            );
            assertTrue(brunoRecuperado.getMascotas().isEmpty());
        }
    }

    private EntityManagerFactory crearFabrica(
            String accionEsquema) {

        String url = "jdbc:h2:file:"
            + carpetaTemporal.resolve("veterinaria")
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