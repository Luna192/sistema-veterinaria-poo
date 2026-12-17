package com.veterinaria.aplicacion;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.Map;
import java.util.Objects;

public final class ContextoAplicacion implements AutoCloseable {      // Clase que representa el contexto de la aplicación, proporcionando acceso a los servicios y manejando la fábrica de EntityManager.

    private final EntityManagerFactory fabrica; // Fábrica de EntityManager utilizada para crear instancias de EntityManager para interactuar con la base de datos.
    private final ServicioClientes servicioClientes;  // Servicio para manejar operaciones relacionadas con los clientes de la veterinaria.
    private final ServicioTurnos servicioTurnos;
    private final ServicioVacunaciones servicioVacunaciones;
    private final ServicioCatalogos servicioCatalogos;

    private ContextoAplicacion(EntityManagerFactory fabrica) {      // Constructor privado que inicializa los servicios y la fábrica de EntityManager.
        this.fabrica = fabrica;
        this.servicioClientes = new ServicioClientes(fabrica);
        this.servicioTurnos = new ServicioTurnos(fabrica);
        this.servicioVacunaciones = new ServicioVacunaciones(fabrica);
        this.servicioCatalogos = new ServicioCatalogos(fabrica);
    }

    public static ContextoAplicacion abrir() {      // Método estático para abrir el contexto de la aplicación sin propiedades adicionales.
        return abrir(Map.of());
    }

    public static ContextoAplicacion abrir(     // Método estático para abrir el contexto de la aplicación con propiedades adicionales.
            Map<String, ?> propiedades) {

        Objects.requireNonNull(     // Verifica que las propiedades no sean nulas.
                propiedades,
                "Las propiedades son obligatorias.");

        EntityManagerFactory fabrica =
                Persistence.createEntityManagerFactory(
                        "veterinariaPU", propiedades);

        try {
            ContextoAplicacion contexto =
                    new ContextoAplicacion(fabrica);

            contexto.servicioCatalogos.inicializarDatos();
            return contexto;

        } catch (RuntimeException | Error error) {      // Maneja cualquier excepción o error que ocurra durante la inicialización del contexto de la aplicación.
            try {
                fabrica.close();
            } catch (RuntimeException | Error errorDeCierre) {
                error.addSuppressed(errorDeCierre);
            }

            throw error;
        }
    }

    public ServicioClientes getServicioClientes() {
        return servicioClientes;
    }

    public ServicioTurnos getServicioTurnos() {
        return servicioTurnos;
    }

    public ServicioVacunaciones getServicioVacunaciones() {
        return servicioVacunaciones;
    }

    public ServicioCatalogos getServicioCatalogos() {
        return servicioCatalogos;
    }

    public Long obtenerIdentificador(Object entidad) {
        Objects.requireNonNull(entidad, "La entidad es obligatoria.");
        return (Long) fabrica.getPersistenceUnitUtil().getIdentifier(entidad);
    }

    @Override
    public void close() {
        if (fabrica.isOpen()) {
            fabrica.close();
        }
    }
}
