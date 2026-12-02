package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RegistroClientes {

    private final List<Cliente> clientes = new ArrayList<>();

    public void registrar(Cliente nuevo) {
        if (nuevo == null) {
            throw new DatosInvalidosException(
                "El cliente es obligatorio."
            );
        }

        if (clientes.contains(nuevo)) {
            throw new DatosInvalidosException(
                "El cliente ya está registrado."
            );
        }

        for (Mascota mascota : nuevo.getMascotas()) {
            exigirFichaDisponible(mascota.getNumeroFicha());
        }

        clientes.add(nuevo);
    }

    public Mascota registrarMascota(
            Cliente cliente, String numeroFicha,
            String nombre, Especie especie,
            String raza, LocalDate fechaNacimiento) {

        if (cliente == null || !clientes.contains(cliente)) {
            throw new DatosInvalidosException(
                "El cliente debe estar registrado."
            );
        }

        String ficha = numeroFicha == null
            ? null
            : numeroFicha.strip();

        exigirFichaDisponible(ficha);

        return cliente.registrarMascota(
            ficha, nombre, especie, raza, fechaNacimiento
        );
    }

    public List<Cliente> getClientes() {
        return List.copyOf(clientes);
    }

    private void exigirFichaDisponible(String ficha) {
        for (Cliente cliente : clientes) {
            for (Mascota mascota : cliente.getMascotas()) {
                if (mascota.getNumeroFicha().equals(ficha)) {
                    throw new DatosInvalidosException(
                        "Ya existe una mascota con el mismo "
                            + "número de ficha en el sistema."
                    );
                }
            }
        }
    }
}