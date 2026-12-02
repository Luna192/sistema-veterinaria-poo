package com.veterinaria.persistencia;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class RepositorioAplicacionesVacuna {

    private static final String CONSULTA_COMPLETA =
            "select a from AplicacionVacuna a "
                    + "join fetch a.mascota m "
                    + "join fetch m.cliente "
                    + "join fetch a.vacuna "
                    + "join fetch a.veterinario ";

    private final EntityManager em;

    public RepositorioAplicacionesVacuna(EntityManager em) {
        this.em = Objects.requireNonNull(
                em, "El EntityManager es obligatorio.");
    }

    public AplicacionVacuna guardar(AplicacionVacuna aplicacion) {
        if (aplicacion == null) {
            throw new DatosInvalidosException(
                    "La aplicación de vacuna es obligatoria.");
        }

        Object id = em.getEntityManagerFactory()
                .getPersistenceUnitUtil()
                .getIdentifier(aplicacion);

        if (id == null) {
            em.persist(aplicacion);
            return aplicacion;
        }

        return em.merge(aplicacion);
    }

    public Optional<AplicacionVacuna> buscarPorId(Long id) {
        if (id == null) {
            throw new DatosInvalidosException(
                    "El identificador de la aplicación es obligatorio.");
        }

        return em.createQuery(
                CONSULTA_COMPLETA + "where a.id = :id",
                AplicacionVacuna.class)
                .setParameter("id", id)
                .getResultList()
                .stream()
                .findFirst();
    }

    public List<AplicacionVacuna> listar() {
        List<AplicacionVacuna> resultado = em.createQuery(
                CONSULTA_COMPLETA
                        + "order by a.fechaAplicacion, a.id",
                AplicacionVacuna.class)
                .getResultList();

        return List.copyOf(resultado);
    }
}