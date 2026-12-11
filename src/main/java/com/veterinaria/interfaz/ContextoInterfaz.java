package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.*;
import java.time.LocalDate;
import java.util.Objects;

public final class ContextoInterfaz implements AutoCloseable {
    private final ContextoAplicacion servicios;

    public ContextoInterfaz(ContextoAplicacion servicios) {
        this.servicios = Objects.requireNonNull(servicios);
    }

    public ServicioClientes clientes() { return servicios.getServicioClientes(); }
    public ServicioTurnos turnos() { return servicios.getServicioTurnos(); }
    public ServicioVacunaciones vacunaciones() { return servicios.getServicioVacunaciones(); }
    public ServicioCatalogos catalogos() { return servicios.getServicioCatalogos(); }

    public Long id(Object entidad) {
        return servicios.obtenerIdentificador(entidad);
    }

    public DatosInterfaz cargar(int diasAlerta) {
        return new DatosInterfaz(clientes().listarClientes(), turnos().listarOpcionesTurnos(),
                catalogos().listarVeterinarios(), catalogos().listarServicios(),
                catalogos().listarVacunas(), vacunaciones().listarAplicaciones(),
                vacunaciones().consultarAlertas(LocalDate.now(), diasAlerta));
    }

    @Override
    public void close() {
        servicios.close();
    }
}
