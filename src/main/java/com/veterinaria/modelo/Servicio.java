package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "servicios")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tipo_servicio")
public abstract class Servicio implements Facturable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(name = "precio_base", nullable = false, columnDefinition = "DECFLOAT")
    private BigDecimal precioBase;

    @Column(name = "duracion_minutos", nullable = false)
    private int duracionMinutos;

    protected Servicio() {
        // Constructor requerido por JPA.
    }

    protected Servicio(String nombre, BigDecimal precioBase, int duracionMinutos) {
        this.nombre = Validaciones.textoObligatorio(nombre, "El nombre del servicio");
        this.precioBase = validarPrecio(precioBase);

        if (duracionMinutos <= 0) {
            throw new DatosInvalidosException("La duración debe ser mayor que cero.");
        }

        this.duracionMinutos = duracionMinutos;
    }

    public void actualizarPrecio(BigDecimal nuevoPrecio) {
        precioBase = validarPrecio(nuevoPrecio);
    }

    @Override
    public BigDecimal calcularImporte() {
        return precioBase;
    }

    public int getDuracionMinutos() {
        return duracionMinutos;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean requiereRegistroMedico() {
        return false;
    }

    public boolean requiereVeterinario() {
        return false;
    }

    public boolean admiteEspecie(Especie especie) {
        return especie != null;
    }

    private BigDecimal validarPrecio(BigDecimal precio) {
        if (precio == null || precio.signum() < 0) {
            throw new DatosInvalidosException("El precio base no puede ser negativo.");
        }

        return precio;
    }
}