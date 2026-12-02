package com.veterinaria.modelo;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("CONSULTA_MEDICA")
public class ConsultaMedica extends Servicio {

    protected ConsultaMedica() {
        // Constructor requerido por JPA.
    }

    public ConsultaMedica(String nombre, BigDecimal precioBase, int duracionMinutos) {
        super(nombre, precioBase, duracionMinutos);
    }

    @Override
    public boolean requiereRegistroMedico() {
        return true;
    }

    @Override
    public boolean requiereVeterinario() {
        return true;
    }
}