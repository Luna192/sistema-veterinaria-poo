package com.veterinaria.aplicacion;

import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.persistencia.RepositorioTurnos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class ServicioTurnos {

    private final EntityManagerFactory fabrica;

    public ServicioTurnos(EntityManagerFactory fabrica) {
        this.fabrica = Objects.requireNonNull(
                fabrica,
                "La fábrica de EntityManager es obligatoria.");
    }

    public List<Turno> listarTurnos() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return new RepositorioTurnos(em).listar();
        }
    }

    public Turno consultarTurno(Long turnoId) {
        try (EntityManager em = fabrica.createEntityManager()) {
            return buscarTurno(em, turnoId);
        }
    }

    public Turno confirmarTurno(Long turnoId) {
        return ejecutarCambio(turnoId, Turno::confirmar);
    }

    public Turno cancelarTurno(
            Long turnoId,
            LocalDateTime fechaActual) {

        return ejecutarCambio(
                turnoId,
                turno -> turno.cancelar(fechaActual));
    }

    public Turno marcarAtendido(Long turnoId) {
        return ejecutarCambio(turnoId, Turno::marcarAtendido);
    }

    public Turno registrarResultado(
            Long turnoId,
            int indiceDetalle,
            String diagnostico,
            String tratamiento) {

        return ejecutarCambio(turnoId, turno -> {
            List<DetalleTurno> detalles = turno.getDetalles();

            if (indiceDetalle < 0
                    || indiceDetalle >= detalles.size()) {
                throw new DatosInvalidosException(
                        "El detalle seleccionado no existe en el turno.");
            }

            turno.registrarResultado(
                    detalles.get(indiceDetalle),
                    diagnostico,
                    tratamiento);
        });
    }

    private Turno ejecutarCambio(
            Long turnoId,
            Consumer<Turno> cambio) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                Turno turno = buscarTurno(em, turnoId);

                cambio.accept(turno);

                em.getTransaction().commit();
                return turno;

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private Turno buscarTurno(
            EntityManager em,
            Long turnoId) {

        return new RepositorioTurnos(em).buscarPorId(turnoId)
                .orElseThrow(() -> new DatosInvalidosException(
                        "El turno no existe."));
    }
}