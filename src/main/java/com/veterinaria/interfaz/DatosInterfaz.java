package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import java.util.List;

public record DatosInterfaz(
        List<Cliente> clientes,
        List<Opcion<Turno>> turnos,
        List<Opcion<Veterinario>> veterinarios,
        List<Opcion<Servicio>> servicios,
        List<Opcion<Vacuna>> vacunas,
        List<AplicacionVacuna> aplicaciones,
        List<AplicacionVacuna> alertas) {
    public DatosInterfaz {
        clientes = List.copyOf(clientes);
        turnos = List.copyOf(turnos);
        veterinarios = List.copyOf(veterinarios);
        servicios = List.copyOf(servicios);
        vacunas = List.copyOf(vacunas);
        aplicaciones = List.copyOf(aplicaciones);
        alertas = List.copyOf(alertas);
    }

    public List<FichaMascota> mascotas() {
        return clientes.stream().flatMap(cliente -> cliente.getMascotas().stream()
                .map(mascota -> new FichaMascota(cliente.getId(),
                        cliente.getApellido() + ", " + cliente.getNombre(), mascota)))
                .toList();
    }
}
