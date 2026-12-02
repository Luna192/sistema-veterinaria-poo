package com.veterinaria.persistencia;

import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class RepositorioTurnos {

    private static final String CONSULTA_COMPLETA =
            "select t from Turno t "
                    + "join fetch t.mascota m "
                    + "join fetch m.cliente "
                    + "left join fetch t.veterinario "
                    + "left join fetch t.detalles d "
                    + "left join fetch d.servicio "
                    + "left join fetch d.aplicacionVacuna a "
                    + "left join fetch a.mascota "
                    + "left join fetch a.veterinario "
                    + "left join fetch a.vacuna ";

    private final EntityManager em;

    public RepositorioTurnos(EntityManager em) {
        this.em = Objects.requireNonNull(
                em, "El EntityManager es obligatorio.");
    }

    public Turno guardar(Turno turno) {
        if (turno == null) {
            throw new DatosInvalidosException(
                    "El turno es obligatorio.");
        }

        Object id = em.getEntityManagerFactory()
                .getPersistenceUnitUtil()
                .getIdentifier(turno);

        if (id == null) {
            em.persist(turno);
            return turno;
        }

        return em.merge(turno);
    }

    public Optional<Turno> buscarPorId(Long id) {
        if (id == null) {
            throw new DatosInvalidosException(
                    "El identificador del turno es obligatorio.");
        }

        return em.createQuery(
                CONSULTA_COMPLETA + "where t.id = :id",
                Turno.class)
                .setParameter("id", id)
                .getResultList()
                .stream()
                .findFirst();
    }

    public List<Turno> listar() {
        List<Turno> resultado = em.createQuery(
                CONSULTA_COMPLETA
                        + "order by t.fechaHoraInicio, t.id",
                Turno.class)
                .getResultList();

        return List.copyOf(resultado);
    }
}