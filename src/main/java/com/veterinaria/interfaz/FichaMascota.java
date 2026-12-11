package com.veterinaria.interfaz;

import com.veterinaria.modelo.Mascota;

public record FichaMascota(Long clienteId, String propietario, Mascota mascota) {
    @Override
    public String toString() {
        return mascota.getNombre() + " (" + mascota.getNumeroFicha() + ") — "
                + propietario + (mascota.estaActiva() ? "" : " [Inactiva]");
    }
}
