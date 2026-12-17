package  com.veterinaria.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import static com.veterinaria.soporte.TurnosDePrueba.fijarInicio;

class TurnoVacunacionTest {

    @Test
    void registrarPrimerAplicacionYLaVinculaAlDetalle(){

        Cliente ana = new Cliente ("Ana", "Pérez", "123", "+54 000 000000", "");

        Mascota toby = ana.registrarMascota("F-1", "Toby", Especie.PERRO, "",
            LocalDate.of(2020, 3, 15));

        Veterinario veterinario = new Veterinario("MAT-123", "Laura", "Sosa");

        Vacuna vacuna = new Vacuna("Antirrábica", "Rabia", 12);

        Vacunacion servicio = new Vacunacion("Aplicacion de vacuna", new BigDecimal("15000"), 15);

        DetalleTurno detalle = new DetalleTurno(servicio);

        Turno turno = new Turno(
            toby,
            veterinario,
            List.of(detalle),
            LocalDateTime.now().plusMinutes(5)
        );

        turno.confirmar();

        fijarInicio(turno, LocalDateTime.now().minusSeconds(1));
        AplicacionVacuna aplicacion = turno.registrarVacunacion(
            detalle,
            vacuna,
            LocalDate.now(),
            Optional.empty()
        );

        assertSame(
            aplicacion,
            detalle.getAplicacionVacuna().orElseThrow()
        );

        assertSame(toby, aplicacion.getMascota());
        assertSame(vacuna, aplicacion.getVacuna());
        assertSame(veterinario, aplicacion.getVeterinario());

        assertThrows(DatosInvalidosException.class,
            () -> turno.registrarVacunacion(
                detalle,
                vacuna,
                LocalDate.now(),
                Optional.empty()
            )
        );

        assertSame(
            aplicacion,
            detalle.getAplicacionVacuna().orElseThrow()
        );

    }

    @Test
    void rechazaVacunaVigenteSinModificarElDetalle() {
    LocalDate hoy = LocalDate.now();

    Cliente ana = new Cliente(
        "Ana", "Pérez", "123", "123456", ""
    );

    Mascota toby = ana.registrarMascota(
        "F-1", "Toby", Especie.PERRO, "",
        hoy.minusYears(3)
    );

    Veterinario veterinario = new Veterinario(
        "MAT-123", "Laura", "Sosa"
    );

    Vacuna vacuna = new Vacuna("Antirrábica", "Rabia", 12);

    AplicacionVacuna anterior = new AplicacionVacuna(
        toby, vacuna, veterinario, hoy.minusMonths(1)
    );

    Vacunacion servicio = new Vacunacion(
        "Aplicación de vacuna", new BigDecimal("15000"), 15
    );

    DetalleTurno detalle = new DetalleTurno(servicio);

    Turno turno = new Turno(
        toby, veterinario, List.of(detalle),
        hoy.plusDays(1).atTime(10, 0)
    );

    turno.confirmar();

    assertThrows(DatosInvalidosException.class,
        () -> turno.registrarVacunacion(
            detalle, vacuna, hoy, Optional.of(anterior)
        )
    );

    assertTrue(detalle.getAplicacionVacuna().isEmpty());
    assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
    
    }

    @Test
    void rechazaAplicacionAntesDelInicioSinVincularNiCambiarEstado() {
        for (LocalDateTime inicio : List.of(
                LocalDate.now().plusDays(1).atTime(10, 0),
                LocalDateTime.now().plusMinutes(5))) {
            Cliente cliente = new Cliente("Ana", "Pérez", "123", "123456", "");
            Mascota mascota = cliente.registrarMascota("F-1", "Milo", Especie.PERRO,
                    "", LocalDate.now().minusYears(3));
            Vacuna vacuna = new Vacuna("Antirrábica", "Rabia", 12);
            DetalleTurno detalle = new DetalleTurno(
                    new Vacunacion("Vacunación", new BigDecimal("15000"), 15));
            Turno turno = new Turno(mascota, new Veterinario("MAT-123", "Laura", "Sosa"),
                    List.of(detalle), inicio);
            turno.confirmar();
            DatosInvalidosException error = assertThrows(DatosInvalidosException.class,
                    () -> turno.registrarVacunacion(detalle, vacuna, LocalDate.now(), Optional.empty()));
            assertTrue(error.getMessage().contains("fecha y hora de inicio"));
            assertTrue(detalle.getAplicacionVacuna().isEmpty());
            assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
            fijarInicio(turno, LocalDateTime.now().minusSeconds(1));
            AplicacionVacuna nueva = assertDoesNotThrow(() -> turno.registrarVacunacion(
                    detalle, vacuna, LocalDate.now(), Optional.empty()));
            assertSame(nueva, detalle.getAplicacionVacuna().orElseThrow());
        }
    }

}
