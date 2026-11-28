package com.veterinaria.persistencia;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class RepositorioClientes {

    private final EntityManager em;

    public RepositorioClientes(EntityManager em) {
        this.em = Objects.requireNonNull(
            em, "El EntityManager es obligatorio."
        );
    }

    public Cliente guardar(Cliente cliente) {
        if (cliente == null) {
            throw new DatosInvalidosException(
                "El cliente es obligatorio."
            );
        }

        if (cliente.getId() == null) {
            em.persist(cliente);
            return cliente;
        }

        return em.merge(cliente);
    }

    public Optional<Cliente> buscarPorId(Long id) {
        if (id == null) {
            throw new DatosInvalidosException(
                "El identificador del cliente es obligatorio."
            );
        }

        return em.createQuery(
            "select distinct c from Cliente c "
                + "left join fetch c.mascotas "
                + "where c.id = :id",
            Cliente.class
        )
            .setParameter("id", id)
            .getResultList()
            .stream()
            .findFirst();
    }

    public List<Cliente> listar() {
        List<Cliente> resultado = em.createQuery(
            "select distinct c from Cliente c "
                + "left join fetch c.mascotas "
                + "order by c.apellido, c.nombre, c.id",
            Cliente.class
        ).getResultList();

        return List.copyOf(resultado);
    }
}