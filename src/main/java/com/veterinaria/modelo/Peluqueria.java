package com.veterinaria.modelo;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("PELUQUERIA")
public class Peluqueria extends Servicio {

    protected Peluqueria() {
        // Constructor requerido por JPA.
    }

    public Peluqueria(String nombre, BigDecimal precioBase, int duracionMinutos) {
        super(nombre, precioBase, duracionMinutos);
    }

    @Override
    public boolean admiteEspecie(Especie especie) {
        return especie == Especie.PERRO || especie == Especie.GATO;
    }

    @Override
    public boolean requiereVeterinario() {
        return false;
    }
}