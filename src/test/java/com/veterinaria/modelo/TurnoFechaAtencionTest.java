package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.veterinaria.soporte.TurnosDePrueba.fijarInicio;
import static org.junit.jupiter.api.Assertions.*;

class TurnoFechaAtencionTest {
    @Test void permiteConfirmarPeroRechazaDiagnosticoYTratamientoParaManana() {
        Turno turno = consulta(LocalDate.now().plusDays(1).atTime(9, 0));
        DetalleTurno detalle = turno.getDetalles().get(0);
        detalle.registrarObservaciones("Primera visita");
        assertDoesNotThrow(turno::confirmar);

        assertThrows(DatosInvalidosException.class,
                () -> turno.registrarResultado(detalle, "Sin alteraciones", "Reposo"));
        assertTrue(detalle.getDiagnostico().isEmpty());
        assertTrue(detalle.getTratamiento().isEmpty());
        assertEquals("Primera visita", detalle.getObservaciones().orElseThrow());
        assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
    }

    @Test void rechazaMarcarAtendidoAunqueUnaVersionAnteriorHayaGuardadoDiagnostico() {
        Turno turno = consulta(LocalDate.now().plusDays(1).atTime(9, 0));
        DetalleTurno detalle = turno.getDetalles().get(0);
        // Representa datos que pudo guardar la versión anterior con el error.
        detalle.registrarResultado("Control anterior", "Reposo");
        turno.confirmar();
        assertThrows(DatosInvalidosException.class, turno::marcarAtendido);
        assertThrows(DatosInvalidosException.class,
                () -> turno.registrarResultado(detalle, "Otro diagnóstico", "Otro tratamiento"));
        assertEquals("Control anterior", detalle.getDiagnostico().orElseThrow());
        assertEquals("Reposo", detalle.getTratamiento().orElseThrow());
        assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
    }

    @Test void rechazaAtencionSiFaltanMinutosParaElInicio() {
        Turno turno = consulta(LocalDateTime.now().plusMinutes(5));
        turno.confirmar();
        assertThrows(DatosInvalidosException.class,
                () -> turno.registrarResultado(turno.getDetalles().get(0), "Sin alteraciones", ""));
        assertThrows(DatosInvalidosException.class, turno::marcarAtendido);
    }

    @Test void bloqueaServiciosSinDiagnosticoHastaQueLlegueElInicio() {
        Cliente cliente = new Cliente("Ana", "Pérez", "123", "123456", "");
        Mascota mascota = cliente.registrarMascota("F-1", "Milo", Especie.PERRO, "", LocalDate.now().minusYears(3));
        Turno turno = new Turno(mascota, null,
                List.of(new DetalleTurno(new Peluqueria("Baño", new BigDecimal("10000"), 30))),
                LocalDateTime.now().plusDays(1));
        turno.confirmar();
        assertThrows(DatosInvalidosException.class, turno::marcarAtendido);
        fijarInicio(turno, LocalDateTime.now().minusSeconds(1));
        assertDoesNotThrow(turno::marcarAtendido);
        assertEquals(EstadoTurno.ATENDIDO, turno.getEstado());
    }

    @Test void permiteResultadosYAtencionCuandoElTurnoYaComenzo() {
        Turno turno = consulta(LocalDateTime.now().plusDays(1));
        turno.confirmar();
        fijarInicio(turno, LocalDateTime.now().minusSeconds(1));
        assertThrows(DatosInvalidosException.class, turno::marcarAtendido,
                "La fecha habilita la atención, pero el diagnóstico sigue siendo obligatorio.");
        turno.registrarResultado(turno.getDetalles().get(0), "Sin alteraciones", "Control anual");
        assertDoesNotThrow(turno::marcarAtendido);
        assertEquals(EstadoTurno.ATENDIDO, turno.getEstado());
    }

    private Turno consulta(LocalDateTime inicio) {
        Cliente cliente = new Cliente("Ana", "Pérez", "123", "123456", "");
        Mascota mascota = cliente.registrarMascota("F-1", "Milo", Especie.PERRO, "", LocalDate.now().minusYears(3));
        return new Turno(mascota, new Veterinario("MAT-123", "Laura", "Sosa"),
                List.of(new DetalleTurno(new ConsultaMedica("Consulta", new BigDecimal("20000"), 30))), inicio);
    }
}
