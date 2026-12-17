package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "aplicaciones_vacunas")
public class AplicacionVacuna {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // Identificador único de la aplicación de vacuna
    private Long id;

    @Column(name = "fecha_aplicacion", nullable = false) // Fecha en la que se aplicó la vacuna
    private LocalDate fechaAplicacion;

    @Column(name = "fecha_proxima_dosis", nullable = false) // Fecha en la que debe aplicarse la próxima dosis
    private LocalDate fechaProximaDosis;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mascota_id", nullable = false)
    private Mascota mascota;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vacuna_id", nullable = false)
    private Vacuna vacuna;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "veterinario_id", nullable = false)
    private Veterinario veterinario;

    protected AplicacionVacuna() {
        // Constructor requerido por JPA.
    }

    public AplicacionVacuna(
            Mascota mascota,
            Vacuna vacuna,
            Veterinario veterinario,
            LocalDate fechaAplicacion) {

        if (mascota == null) {
            throw new DatosInvalidosException(
                "La aplicacion debe tener una mascota."
            );
        }

        if (!mascota.estaActiva()) {
            throw new EntidadInactivaException(
                "La mascota debe estar activa para recibir una aplicación."
            );
        }

        if (vacuna == null) {
            throw new DatosInvalidosException(
                "La aplicacion debe indicar qué vacuna se aplicó."
            );
        }

        if (veterinario == null) {
            throw new DatosInvalidosException(
                "La aplicacion debe indicar qué veterinario aplicó la vacuna."
            );
        }

        if (fechaAplicacion == null
                || fechaAplicacion.isAfter(LocalDate.now())) {
            throw new DatosInvalidosException(
                "La fecha de aplicación debe existir y no ser futura."
            );
        }

        if (fechaAplicacion.isBefore(mascota.getFechaNacimiento())) {
            throw new DatosInvalidosException(
                "La fecha de aplicación no puede ser anterior a la fecha de nacimiento de la mascota."
            );
        }

        this.mascota = mascota;
        this.vacuna = vacuna;
        this.veterinario = veterinario;
        this.fechaAplicacion = fechaAplicacion;
        this.fechaProximaDosis = calcularFechaProximaDosis();
    }

    private LocalDate calcularFechaProximaDosis() {
        return fechaAplicacion.plusMonths(vacuna.getPeriodicidadMeses());
    }

    public LocalDate getFechaProximaDosis() {
        return fechaProximaDosis;
    }

    public LocalDate getFechaAplicacion() {
        return fechaAplicacion;
    }

    public Mascota getMascota() {
        return mascota;
    }

    public Vacuna getVacuna() {
        return vacuna;
    }

    public Veterinario getVeterinario() {
        return veterinario;
    }

    public boolean estaVigente(LocalDate fechaActual) {  // Verifica si la vacuna está vigente en la fecha actual
        if (fechaActual == null) {
            throw new DatosInvalidosException(
                "La fecha de consulta es obligatoria."
            );
        }

        return !fechaActual.isBefore(fechaAplicacion)
            && fechaActual.isBefore(fechaProximaDosis);
    }

    public boolean estaProximaAVencer(LocalDate fechaActual) {
        return estaProximaAVencer(fechaActual, 30);
    }

    public boolean estaProximaAVencer(
            LocalDate fechaActual, int diasAlerta) {

        if (diasAlerta <= 0) {
            throw new DatosInvalidosException(
                "Los días de alerta deben ser mayores que cero."
            );
        }

        return estaVigente(fechaActual)
            && !fechaProximaDosis.isAfter(fechaActual.plusDays(diasAlerta));
    }

    public void validarNuevaAplicacion(LocalDate fechaNuevaAplicacion) {
        if (fechaNuevaAplicacion == null
                || fechaNuevaAplicacion.isBefore(fechaAplicacion)) {
            throw new DatosInvalidosException(
                "La nueva aplicación no puede ser anterior a la última registrada."
            );
        }

        if (estaVigente(fechaNuevaAplicacion)) {
            throw new DatosInvalidosException(
                "La mascota todavía tiene la vacuna vigente."
            );
        }
    }
}