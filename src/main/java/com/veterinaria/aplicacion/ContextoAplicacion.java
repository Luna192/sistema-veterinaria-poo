package com.veterinaria.aplicacion;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class ContextoAplicacion implements AutoCloseable {

    private final EntityManagerFactory fabrica;
    private final ServicioClientes servicioClientes;
    private final ServicioTurnos servicioTurnos;
    private final ServicioVacunaciones servicioVacunaciones;
    private final ServicioCatalogos servicioCatalogos;

    private ContextoAplicacion(EntityManagerFactory fabrica) {
        this.fabrica = fabrica;
        this.servicioClientes = new ServicioClientes(fabrica);
        this.servicioTurnos = new ServicioTurnos(fabrica);
        this.servicioVacunaciones = new ServicioVacunaciones(fabrica);
        this.servicioCatalogos = new ServicioCatalogos(fabrica);
    }

    public static ContextoAplicacion abrir() {
        return abrir(Map.of());
    }

    public static ContextoAplicacion abrirEntornoDesarrollo() {
        return abrirEntornoDesarrollo(Map.of());
    }

    static ContextoAplicacion abrirEntornoDesarrollo(
            Map<String, ?> propiedadesConexion) {

        Objects.requireNonNull(
                propiedadesConexion,
                "Las propiedades de conexión son obligatorias.");

        Map<String, Object> propiedades = new HashMap<>(propiedadesConexion);
        propiedades.put("hibernate.hbm2ddl.auto", "create");
        propiedades.put("hibernate.show_sql", "false");
        return abrir(propiedades, true);
    }

    public static ContextoAplicacion abrir(
            Map<String, ?> propiedades) {

        return abrir(propiedades, false);
    }

    private static ContextoAplicacion abrir(
            Map<String, ?> propiedades,
            boolean cargarDemostracion) {

        Objects.requireNonNull(
                propiedades,
                "Las propiedades son obligatorias.");

        EntityManagerFactory fabrica =
                Persistence.createEntityManagerFactory(
                        "veterinariaPU", propiedades);

        try {
            ContextoAplicacion contexto =
                    new ContextoAplicacion(fabrica);

            contexto.servicioCatalogos.inicializarDatos();
            if (cargarDemostracion) {
                new InicializadorDatosDemostracion(
                        fabrica, contexto).cargar();
            }

            return contexto;

        } catch (RuntimeException | Error error) {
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
