package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("GUARDERIA")
public class Guarderia extends Servicio {

    @Column(name = "cupo_maximo")
    private int cupoMaximo;

    protected Guarderia() {
        // Constructor requerido por JPA.
    }

    public Guarderia(String nombre, BigDecimal precioBase,
                     int duracionMinutos, int cupoMaximo) {
        super(nombre, precioBase, duracionMinutos);

        if (cupoMaximo != 10) {
            throw new DatosInvalidosException(
                "El cupo máximo de guardería debe ser de 10 mascotas."
            );
        }

        this.cupoMaximo = cupoMaximo;
    }

    public int getCupoMaximo() {
        return cupoMaximo;
    }

    public boolean tieneCupo(int cantidadOcupada) {
        return cantidadOcupada < cupoMaximo;
    }

    @Override
    public boolean requiereVeterinario() {
        return false;
    }
}