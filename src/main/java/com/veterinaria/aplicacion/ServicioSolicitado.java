package com.veterinaria.aplicacion;

public record ServicioSolicitado(
        Long servicioId,
        Integer duracionMinutos,
        String observaciones) {

    public ServicioSolicitado(
            Long servicioId,
            Integer duracionMinutos) {

        this(servicioId, duracionMinutos, "");
    }
}