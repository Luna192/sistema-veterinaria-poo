package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "vacunas")
public class Vacuna {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre_comercial", nullable = false)
    private String nombreComercial;

    @Column(name = "enfermedad_que_previene", nullable = false)
    private String enfermedadQuePreviene;

    @Column(name = "periodicidad_meses", nullable = false)
    private int periodicidadMeses;

    protected Vacuna() {
        // Constructor requerido por JPA.
    }

    public Vacuna(
            String nombreComercial,
            String enfermedadQuePreviene,
            int periodicidadMeses) {

        this.nombreComercial = Validaciones.textoObligatorio(
            nombreComercial, "El nombre comercial"
        );

        this.enfermedadQuePreviene = Validaciones.textoObligatorio(
            enfermedadQuePreviene, "La enfermedad que previene"
        );

        if (periodicidadMeses <= 0) {
            throw new DatosInvalidosException(
                "La periodicidad debe ser mayor que cero."
            );
        }

        this.periodicidadMeses = periodicidadMeses;
    }

    public String getNombreComercial() {
        return nombreComercial;
    }

    public String getEnfermedadQuePreviene() {
        return enfermedadQuePreviene;
    }

    public int getPeriodicidadMeses() {
        return periodicidadMeses;
    }
}