package com.veterinaria.aplicacion;

import com.veterinaria.modelo.*;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class HorarioGuarderiaTest {
    private final LocalDate fecha = LocalDate.now().plusDays(3);
    private final Cliente cliente = new Cliente("Ana", "Pérez", "123", "123456", "");
    private final Guarderia guarderia = new Guarderia("Guardería", new BigDecimal("15000"), 60, 10);

    @ParameterizedTest
    @CsvSource({"08:00, 780", "20:59, 1"})
    void admiteLosLimitesDeAperturaYCierre(String hora, int minutos) {
        RegistroTurnos registro = new RegistroTurnos();
        Turno turno = turnoGuarderia(hora, minutos);

        assertDoesNotThrow(() -> registro.registrar(turno));
        assertEquals(fecha.atTime(21, 0), turno.calcularFechaHoraFin());
        assertEquals(minutos, turno.calcularDuracionTotal());
        assertEquals(1, registro.getTurnos().size());
    }

    @ParameterizedTest
    @CsvSource({"07:59, 1", "07:59, 61", "20:59, 2", "21:00, 1", "22:00, 60"})
    void rechazaEstadiasFueraDelHorarioSinReservarCupo(String hora, int minutos) {
        RegistroTurnos registro = new RegistroTurnos();
        Turno turno = turnoGuarderia(hora, minutos);

        DatosInvalidosException error = assertThrows(DatosInvalidosException.class,
                () -> registro.registrar(turno));

        assertTrue(error.getMessage().contains("08:00 a 21:00"));
        assertTrue(registro.getTurnos().isEmpty());
        assertEquals(0, registro.calcularOcupacionMaxima(guarderia,
                fecha.atTime(8, 0), fecha.atTime(21, 0)));
    }

    @Test
    void validaElHorarioDelDetalleDeGuarderiaSinExtenderloALosOtrosServicios() {
        Mascota mascota = mascota();
        ConsultaMedica consulta = new ConsultaMedica("Consulta", new BigDecimal("20000"), 30);
        Veterinario veterinario = new Veterinario("MAT-123", "Laura", "Sosa");
        DetalleTurno estadia = new DetalleTurno(guarderia, 780);
        Turno combinado = new Turno(mascota, veterinario,
                List.of(new DetalleTurno(consulta), estadia), fecha.atTime(7, 30));

        assertDoesNotThrow(() -> new RegistroTurnos().registrar(combinado));
        assertEquals(fecha.atTime(8, 0), combinado.calcularInicioDetalle(estadia));
        assertEquals(fecha.atTime(21, 0), combinado.calcularFechaHoraFin());
    }

    private Turno turnoGuarderia(String hora, int minutos) {
        return new Turno(mascota(), null, List.of(new DetalleTurno(guarderia, minutos)),
                fecha.atTime(LocalTime.parse(hora)));
    }

    private Mascota mascota() {
        return cliente.registrarMascota("F-1", "Milo", Especie.PERRO, "", LocalDate.now().minusYears(3));
    }
}
