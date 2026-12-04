package com.veterinaria.aplicacion;

public record Opcion<T>(Long id, String descripcion, T valor) {

    @Override
    public String toString() {
        return descripcion;
    }
}
