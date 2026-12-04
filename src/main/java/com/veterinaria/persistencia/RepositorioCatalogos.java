package com.veterinaria.persistencia;

import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Veterinario;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;

public class RepositorioCatalogos {

    private final EntityManager em;

    public RepositorioCatalogos(EntityManager em) {
        this.em = Objects.requireNonNull(
                em, "El EntityManager es obligatorio.");
    }

    public List<Veterinario> listarVeterinarios() {
        return List.copyOf(em.createQuery(
                "select distinct v from Veterinario v "
                        + "left join fetch v.especialidades "
                        + "order by v.apellido, v.nombre, v.matricula, v.id",
                Veterinario.class)
                .getResultList());
    }

    public List<Servicio> listarServicios() {
        return List.copyOf(em.createQuery(
                "select s from Servicio s order by s.nombre, s.id",
                Servicio.class)
                .getResultList());
    }

    public List<Vacuna> listarVacunas() {
        return List.copyOf(em.createQuery(
                "select v from Vacuna v order by v.nombreComercial, v.id",
                Vacuna.class)
                .getResultList());
    }
}