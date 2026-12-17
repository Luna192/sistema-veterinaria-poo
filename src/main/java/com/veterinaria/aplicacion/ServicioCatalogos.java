package com.veterinaria.aplicacion;

import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.Especialidad;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Vacunacion;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.persistencia.RepositorioCatalogos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;


// Clase de servicio para manejar operaciones relacionadas con los catálogos de la veterinaria.
public class ServicioCatalogos {

    private final EntityManagerFactory fabrica;

    public ServicioCatalogos(EntityManagerFactory fabrica) {
        this.fabrica = Objects.requireNonNull(
                fabrica,
                "La fábrica de EntityManager es obligatoria.");
    }

    public List<Opcion<Veterinario>> listarVeterinarios() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return opciones(
                    new RepositorioCatalogos(em).listarVeterinarios(),
                    veterinario -> veterinario.getApellido() + ", "
                            + veterinario.getNombre() + " ("
                            + veterinario.getMatricula() + ")");
        }
    }

    public List<Opcion<Servicio>> listarServicios() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return opciones(
                    new RepositorioCatalogos(em).listarServicios(),
                    Servicio::getNombre);
        }
    }

    public List<Opcion<Vacuna>> listarVacunas() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return opciones(
                    new RepositorioCatalogos(em).listarVacunas(),
                    vacuna -> vacuna.getNombreComercial() + " ("
                            + vacuna.getEnfermedadQuePreviene() + ")");
        }
    }

    public void inicializarDatos() {                                // Método para inicializar datos en la base de datos si no existen registros
        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {                                                    // Se verifica si ya existen datos en la base de datos antes de agregar nuevos registros
                RepositorioCatalogos repositorio =
                        new RepositorioCatalogos(em);

                if (repositorio.listarVeterinarios().isEmpty()) {
                    Veterinario veterinario = new Veterinario(
                            "MAT-123", "Laura", "Sosa");

                    veterinario.agregarEspecialidad(
                            Especialidad.CLINICA_GENERAL);

                    em.persist(veterinario);
                }

                List<Servicio> servicios = repositorio.listarServicios(); // Verifica si los servicios ya existen antes de agregarlos

                if (servicios.stream().noneMatch(                        // Si no existe un servicio de consulta médica, se agrega uno nuevo
                        ConsultaMedica.class::isInstance)) {
                    em.persist(new ConsultaMedica(
                            "Consulta médica",
                            new BigDecimal("20000"),
                            30));
                }

                if (servicios.stream().noneMatch(
                        Vacunacion.class::isInstance)) {
                    em.persist(new Vacunacion(
                            "Vacunación",
                            new BigDecimal("15000"),
                            15));
                }

                if (servicios.stream().noneMatch(
                        Peluqueria.class::isInstance)) {
                    em.persist(new Peluqueria(
                            "Peluquería",
                            new BigDecimal("10000"),
                            45));
                }

                if (servicios.stream().noneMatch(
                        Guarderia.class::isInstance)) {
                    em.persist(new Guarderia(
                            "Guardería",
                            new BigDecimal("15000"),
                            60,
                            10));
                }

                if (repositorio.listarVacunas().isEmpty()) {
                    em.persist(new Vacuna(
                            "Antirrábica", "Rabia", 12));
                }

                em.getTransaction().commit();

            } catch (RuntimeException e) {                // Si ocurre un error durante la transacción, se realiza un rollback para mantener la integridad de los datos
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private <T> List<Opcion<T>> opciones(
            List<T> entidades,
            Function<T, String> descripcion) {

        return entidades.stream()
                .map(entidad -> new Opcion<>(
                        (Long) fabrica.getPersistenceUnitUtil()
                                .getIdentifier(entidad),
                        descripcion.apply(entidad),
                        entidad))
                .toList();
    }
}