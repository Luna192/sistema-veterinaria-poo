package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.persistencia.RepositorioClientes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public class ServicioClientes {

    private final EntityManagerFactory fabrica;

    public ServicioClientes(EntityManagerFactory fabrica) {
        this.fabrica = Objects.requireNonNull(
            fabrica,
            "La fábrica de EntityManager es obligatoria."
        );
    }

    public Cliente registrarCliente(
            String nombre,
            String apellido,
            String dni,
            String telefono,
            String email) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                Cliente nuevo = new Cliente(
                    nombre, apellido, dni, telefono, email
                );

                RepositorioClientes repositorio =
                    new RepositorioClientes(em);

                repositorio.guardar(nuevo);

                em.getTransaction().commit();
                return nuevo;

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    public List<Cliente> listarClientes() {
        try (EntityManager em = fabrica.createEntityManager()) {
            RepositorioClientes repositorio =
                new RepositorioClientes(em);

            return repositorio.listar();
        }
    }

    public Mascota registrarMascota(
            Long clienteId,
            String numeroFicha,
            String nombre,
            Especie especie,
            String raza,
            LocalDate fechaNacimiento) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                RepositorioClientes repositorio =
                    new RepositorioClientes(em);

                Cliente cliente = repositorio
                    .buscarPorId(clienteId)
                    .orElseThrow(() ->
                        new DatosInvalidosException(
                            "El cliente no existe."
                        )
                    );

                RegistroClientes registro =
                    new RegistroClientes();

                for (Cliente existente : repositorio.listar()) {
                    registro.registrar(existente);
                }

                Mascota nueva = registro.registrarMascota(
                    cliente,
                    numeroFicha,
                    nombre,
                    especie,
                    raza,
                    fechaNacimiento
                );

                em.getTransaction().commit();
                return nueva;

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }
}