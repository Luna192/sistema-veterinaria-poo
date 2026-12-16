package com.veterinaria.soporte;

import com.veterinaria.modelo.Turno;
import jakarta.persistence.EntityManagerFactory;
import java.lang.reflect.Field;
import java.time.LocalDateTime;

/** Prepara reservas históricas para las pruebas sin esperar al reloj real.
 * Solo modifica datos de prueba; no agrega formas de editar fechas en la aplicación.
 */
public final class TurnosDePrueba {
    private TurnosDePrueba() { }

    public static void fijarInicio(Turno turno, LocalDateTime fecha) {
        try {
            Field campo = Turno.class.getDeclaredField("fechaHoraInicio");
            campo.setAccessible(true);
            campo.set(turno, fecha);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("No se pudo preparar el turno de prueba.", e);
        }
    }

    public static void transcurrirReserva(Turno turno) {
        fijarInicio(turno, turno.getFechaHoraInicio().minusDays(30));
    }

    public static void transcurrirReserva(EntityManagerFactory fabrica, Long turnoId) {
        try (var em = fabrica.createEntityManager()) {
            em.getTransaction().begin();
            Turno turno = em.find(Turno.class, turnoId);
            fijarInicio(turno, turno.getFechaHoraInicio().minusDays(30));
            em.getTransaction().commit();
        }
    }
}
