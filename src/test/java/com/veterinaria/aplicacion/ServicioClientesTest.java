package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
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
        assertEquals("123456", recuperado.getTelefono().orElseThrow());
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
            assertEquals(valido.getId(), clientes.get(0).getId());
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

    @Test
    void actualizaContactoYLoConservaAlReabrir() {
        Long clienteId;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            clienteId = ana.getId();

            servicio.registrarMascota(
                clienteId,
                "F-1",
                "Toby",
                Especie.PERRO,
                "",
                LocalDate.of(2020, 3, 15)
            );

            Cliente actualizado = servicio.actualizarContacto(
                clienteId,
                "654321",
                "ana@ejemplo.com"
            );

            assertEquals(clienteId, actualizado.getId());
        }

        List<Cliente> clientes;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            clientes = servicio.listarClientes();
        }

        assertEquals(1, clientes.size());

        Cliente recuperado = clientes.get(0);

        assertEquals(clienteId, recuperado.getId());
        assertEquals("654321", recuperado.getTelefono().orElseThrow());
        assertEquals("ana@ejemplo.com", recuperado.getEmail().orElseThrow());

        assertEquals(1, recuperado.getMascotas().size());
        assertEquals(
            "F-1",
            recuperado.getMascotas().get(0).getNumeroFicha()
        );
    }

    @Test
    void contactoInvalidoConservaLosDatosGuardados() {
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana",
                "Perez",
                "123",
                "123456",
                "ana@ejemplo.com"
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.actualizarContacto(
                    ana.getId(),
                    "654321",
                    "correo-invalido"
                )
            );

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(1, clientes.size());

            Cliente recuperado = clientes.get(0);

            assertEquals(ana.getId(), recuperado.getId());
            assertEquals("123456", recuperado.getTelefono().orElseThrow());
            assertEquals(
                "ana@ejemplo.com",
                recuperado.getEmail().orElseThrow()
            );
        }
    }

    @Test
    void editaMascotaYConservaLosCambiosAlReabrir() {
        Long clienteId;
        LocalDate nuevoNacimiento = LocalDate.of(2021, 5, 10);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            clienteId = ana.getId();

            servicio.registrarMascota(
                clienteId, "F-1", "Toby", Especie.PERRO,
                "", LocalDate.of(2020, 3, 15)
            );

            servicio.editarMascota(
                clienteId, " F-1 ", "Felix", Especie.GATO,
                "Siames", nuevoNacimiento
            );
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
        assertEquals("Felix", mascota.getNombre());
        assertEquals(Especie.GATO, mascota.getEspecie());
        assertEquals("Siames", mascota.getRaza().orElseThrow());
        assertEquals(nuevoNacimiento, mascota.getFechaNacimiento());
        assertTrue(mascota.estaActiva());
        assertSame(recuperado, mascota.getCliente());
    }

    @Test
    void edicionInvalidaConservaTodosLosDatosGuardados() {
        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            servicio.registrarMascota(
                ana.getId(), "F-1", "Toby", Especie.PERRO,
                "Labrador", nacimiento
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.editarMascota(
                    ana.getId(), "F-1", "Felix", Especie.GATO,
                    "Siames", LocalDate.now().plusDays(1)
                )
            );

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(1, clientes.size());

            Cliente recuperado = clientes.get(0);

            assertEquals(ana.getId(), recuperado.getId());
            assertEquals(1, recuperado.getMascotas().size());

            Mascota mascota = recuperado.getMascotas().get(0);

            assertEquals("F-1", mascota.getNumeroFicha());
            assertEquals("Toby", mascota.getNombre());
            assertEquals(Especie.PERRO, mascota.getEspecie());
            assertEquals("Labrador", mascota.getRaza().orElseThrow());
            assertEquals(nacimiento, mascota.getFechaNacimiento());
            assertTrue(mascota.estaActiva());
            assertSame(recuperado, mascota.getCliente());
        }
    }

    @Test
    void bajaPersisteConservaDatosYBloqueaEdicionYReusoDeFicha() {
        Long clienteId;
        Long otroClienteId;
        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            Cliente bruno = servicio.registrarCliente(
                "Bruno", "Lopez", "456", "654321", ""
            );

            clienteId = ana.getId();
            otroClienteId = bruno.getId();

            servicio.registrarMascota(
                clienteId, "F-1", "Toby", Especie.PERRO,
                "Labrador", nacimiento
            );

            servicio.darDeBajaMascota(clienteId, " F-1 ");
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(2, clientes.size());

            Cliente anaRecuperada = buscarCliente(clientes, clienteId);

            assertEquals(1, anaRecuperada.getMascotas().size());

            Mascota mascota = anaRecuperada.getMascotas().get(0);

            assertEquals("F-1", mascota.getNumeroFicha());
            assertEquals("Toby", mascota.getNombre());
            assertEquals(Especie.PERRO, mascota.getEspecie());
            assertEquals("Labrador", mascota.getRaza().orElseThrow());
            assertEquals(nacimiento, mascota.getFechaNacimiento());
            assertFalse(mascota.estaActiva());
            assertSame(anaRecuperada, mascota.getCliente());

            assertThrows(
                EntidadInactivaException.class,
                () -> servicio.editarMascota(
                    clienteId, "F-1", "Max", Especie.PERRO,
                    "Caniche", nacimiento
                )
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.registrarMascota(
                    otroClienteId, " F-1 ", "Luna", Especie.GATO,
                    "", nacimiento
                )
            );

            List<Cliente> posteriores = servicio.listarClientes();

            assertEquals(2, posteriores.size());

            Cliente anaPosterior = buscarCliente(posteriores, clienteId);
            Cliente brunoPosterior = buscarCliente(posteriores, otroClienteId);

            assertEquals(1, anaPosterior.getMascotas().size());
            assertEquals("Toby", anaPosterior.getMascotas().get(0).getNombre());
            assertFalse(anaPosterior.getMascotas().get(0).estaActiva());
            assertTrue(brunoPosterior.getMascotas().isEmpty());
        }
    }

    @Test
    void rechazaEditarODarDeBajaMascotaDeOtroCliente() {
        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            ServicioClientes servicio = new ServicioClientes(fabrica);

            Cliente ana = servicio.registrarCliente(
                "Ana", "Perez", "123", "123456", ""
            );

            Cliente bruno = servicio.registrarCliente(
                "Bruno", "Lopez", "456", "654321", ""
            );

            servicio.registrarMascota(
                ana.getId(), "F-1", "Toby", Especie.PERRO,
                "Labrador", nacimiento
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.editarMascota(
                    bruno.getId(), "F-1", "Max", Especie.GATO,
                    "Siames", nacimiento
                )
            );

            assertThrows(
                DatosInvalidosException.class,
                () -> servicio.darDeBajaMascota(bruno.getId(), "F-1")
            );

            List<Cliente> clientes = servicio.listarClientes();

            assertEquals(2, clientes.size());

            Cliente anaRecuperada = buscarCliente(clientes, ana.getId());
            Cliente brunoRecuperado = buscarCliente(clientes, bruno.getId());

            assertEquals(1, anaRecuperada.getMascotas().size());

            Mascota mascota = anaRecuperada.getMascotas().get(0);

            assertEquals("F-1", mascota.getNumeroFicha());
            assertEquals("Toby", mascota.getNombre());
            assertEquals(Especie.PERRO, mascota.getEspecie());
            assertEquals("Labrador", mascota.getRaza().orElseThrow());
            assertEquals(nacimiento, mascota.getFechaNacimiento());
            assertTrue(mascota.estaActiva());
            assertSame(anaRecuperada, mascota.getCliente());
            assertTrue(brunoRecuperado.getMascotas().isEmpty());
        }
    }

    private Cliente buscarCliente(List<Cliente> clientes, Long id) {
        return clientes.stream()
            .filter(cliente -> cliente.getId().equals(id))
            .findFirst()
            .orElseThrow();
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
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
