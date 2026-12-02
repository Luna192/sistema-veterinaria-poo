package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class RegistroClientesTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rechazaFichaDeOtroClienteYConservaDatos(boolean darDeBaja) {
        RegistroClientes registro = new RegistroClientes();

        Cliente ana = new Cliente(
            "Ana", "Perez", "123", "123456", ""
        );

        Cliente bruno = new Cliente(
            "Bruno", "Lopez", "456", "654321", ""
        );

        registro.registrar(ana);
        registro.registrar(bruno);

        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        Mascota original = registro.registrarMascota(
            ana, "F-1", "Toby", Especie.PERRO, "", nacimiento
        );

        if (darDeBaja) {
            original.darDeBaja();
        }

        assertThrows(DatosInvalidosException.class,
            () -> registro.registrarMascota(
                bruno, " F-1 ", "Luna", Especie.GATO, "", nacimiento
            )
        );

        assertEquals(List.of(original), ana.getMascotas());
        assertTrue(bruno.getMascotas().isEmpty());
        assertEquals("Toby", original.getNombre());
        assertEquals("F-1", original.getNumeroFicha());
        assertEquals(!darDeBaja, original.estaActiva());
    }

    @Test
    void permiteFichasDistintasAunqueLosNombresCoincidan() {
        RegistroClientes registro = new RegistroClientes();

        Cliente ana = new Cliente(
            "Ana", "Perez", "123", "123456", ""
        );

        Cliente bruno = new Cliente(
            "Bruno", "Lopez", "456", "654321", ""
        );

        registro.registrar(ana);
        registro.registrar(bruno);

        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        Mascota primera = registro.registrarMascota(
            ana, "F-1", "Toby", Especie.PERRO, "", nacimiento
        );

        Mascota segunda = registro.registrarMascota(
            bruno, "F-2", "Toby", Especie.PERRO, "", nacimiento
        );

        assertNotSame(primera, segunda);
        assertEquals(List.of(primera), ana.getMascotas());
        assertEquals(List.of(segunda), bruno.getMascotas());
        assertSame(ana, primera.getCliente());
        assertSame(bruno, segunda.getCliente());
    }

    @Test
    void rechazaClienteQueTraeUnaFichaYaRegistrada() {
        RegistroClientes registro = new RegistroClientes();

        Cliente ana = new Cliente(
            "Ana", "Perez", "123", "123456", ""
        );

        Cliente bruno = new Cliente(
            "Bruno", "Lopez", "456", "654321", ""
        );

        LocalDate nacimiento = LocalDate.of(2020, 3, 15);

        ana.registrarMascota(
            "F-1", "Toby", Especie.PERRO, "", nacimiento
        );

        bruno.registrarMascota(
            "F-1", "Luna", Especie.GATO, "", nacimiento
        );

        registro.registrar(ana);

        assertThrows(DatosInvalidosException.class,
            () -> registro.registrar(bruno)
        );

        assertEquals(List.of(ana), registro.getClientes());
    }
}