package com.veterinaria.aplicacion;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Horario de estadía compartido por el registro de turnos y su formulario. */
public final class HorarioGuarderia {
    public static final LocalTime APERTURA = LocalTime.of(8, 0);
    public static final LocalTime CIERRE = LocalTime.of(21, 0);

    private HorarioGuarderia() { }

    public static int calcularDuracion(LocalDateTime ingreso, LocalDateTime salida) {
        if (ingreso == null || salida == null) {
            throw new DatosInvalidosException("El ingreso y la salida de guardería son obligatorios.");
        }
        if (!ingreso.toLocalDate().equals(salida.toLocalDate())) {
            throw new DatosInvalidosException("El ingreso y la salida de guardería deben ser el mismo día.");
        }
        if (!salida.isAfter(ingreso)) {
            throw new DatosInvalidosException("El retiro de guardería debe ser posterior al ingreso.");
        }
        if (ingreso.toLocalTime().isBefore(APERTURA)
                || !ingreso.toLocalTime().isBefore(CIERRE)
                || salida.toLocalTime().isAfter(CIERRE)) {
            throw new DatosInvalidosException("La estadía de guardería debe estar dentro del horario de 08:00 a 21:00.");
        }
        int minutos = (int) Duration.between(ingreso, salida).toMinutes();
        if (minutos <= 0) {
            throw new DatosInvalidosException("La estadía de guardería debe durar al menos un minuto.");
        }
        return minutos;
    }
}
