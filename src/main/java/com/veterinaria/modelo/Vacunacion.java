package com.veterinaria.modelo;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("VACUNACION")
public class Vacunacion extends Servicio {

    protected Vacunacion() {
        // Constructor requerido por JPA.
    }

    public Vacunacion(String nombre, BigDecimal precioBase, int duracionMinutos) {
        super(nombre, precioBase, duracionMinutos);
    }

    @Override
    public boolean requiereVeterinario() {
        return true;
    }
}