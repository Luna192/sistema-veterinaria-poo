package com.veterinaria.aplicacion;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class RegistroVacunaciones {

    private final List<AplicacionVacuna> aplicaciones = new ArrayList<>();

    public RegistroVacunaciones() {
    }

    public RegistroVacunaciones(List<AplicacionVacuna> existentes) {
        if (existentes == null) {
            throw new DatosInvalidosException(
                    "Las aplicaciones existentes son obligatorias.");
        }

        for (AplicacionVacuna existente : existentes) {
            if (existente == null || aplicaciones.contains(existente)) {
                throw new DatosInvalidosException(
                        "Las aplicaciones existentes no pueden ser nulas ni estar repetidas.");
            }

            aplicaciones.add(existente);
        }
    }

    public Optional<AplicacionVacuna> buscarUltimaAplicacion(
            Mascota mascota, Vacuna vacuna) {

        if (mascota == null || vacuna == null) {
            throw new DatosInvalidosException(
                    "Debe indicar la mascota y la vacuna.");
        }

        AplicacionVacuna ultima = null;

        for (AplicacionVacuna aplicacion : aplicaciones) {
            if (aplicacion.getMascota() == mascota
                    && aplicacion.getVacuna() == vacuna
                    && (ultima == null || aplicacion.getFechaAplicacion()
                            .isAfter(ultima.getFechaAplicacion()))) {
                ultima = aplicacion;
            }
        }

        return Optional.ofNullable(ultima);
    }

    public AplicacionVacuna registrarSinTurno(
            Mascota mascota, Vacuna vacuna,
            Veterinario veterinario, LocalDate fecha) {

        Optional<AplicacionVacuna> ultima =
                buscarUltimaAplicacion(mascota, vacuna);

        if (ultima.isPresent()) {
            ultima.get().validarNuevaAplicacion(fecha);
        }

        AplicacionVacuna nueva = new AplicacionVacuna(
                mascota, vacuna, veterinario, fecha);

        aplicaciones.add(nueva);
        return nueva;
    }

    public AplicacionVacuna registrarConTurno(
            Turno turno, DetalleTurno detalle,
            Vacuna vacuna, LocalDate fecha) {

        if (turno == null) {
            throw new DatosInvalidosException(
                    "Debe indicar el turno.");
        }

        Optional<AplicacionVacuna> ultima =
                buscarUltimaAplicacion(turno.getMascota(), vacuna);

        if (ultima.isPresent()) {
            ultima.get().validarNuevaAplicacion(fecha);
        }

        AplicacionVacuna nueva = turno.registrarVacunacion(
                detalle, vacuna, fecha, ultima);

        aplicaciones.add(nueva);
        return nueva;
    }

    public List<AplicacionVacuna> consultarAplicaciones(Mascota mascota) {
        if (mascota == null) {
            throw new DatosInvalidosException(
                    "La mascota es obligatoria.");
        }

        return aplicaciones.stream()
                .filter(aplicacion -> aplicacion.getMascota() == mascota)
                .sorted(Comparator.comparing(
                        AplicacionVacuna::getFechaAplicacion))
                .toList();
    }

    public List<AplicacionVacuna> consultarAlertas(LocalDate fechaActual) {
        return consultarAlertas(fechaActual, 30);
    }

    public List<AplicacionVacuna> consultarAlertas(
            LocalDate fechaActual, int diasAlerta) {

        if (fechaActual == null) {
            throw new DatosInvalidosException(
                    "La fecha de consulta es obligatoria.");
        }

        if (diasAlerta <= 0) {
            throw new DatosInvalidosException(
                    "Los días de alerta deben ser mayores que cero.");
        }

        List<AplicacionVacuna> alertas = new ArrayList<>();

        for (AplicacionVacuna aplicacion : aplicaciones) {
            Optional<AplicacionVacuna> ultima = buscarUltimaAplicacion(
                    aplicacion.getMascota(),
                    aplicacion.getVacuna());

            if (ultima.orElseThrow() != aplicacion) {
                continue;
            }

            boolean vencida =
                    !fechaActual.isBefore(aplicacion.getFechaProximaDosis());

            boolean proximaAVencer =
                    aplicacion.estaProximaAVencer(fechaActual, diasAlerta);

            if (vencida || proximaAVencer) {
                alertas.add(aplicacion);
            }
        }

        alertas.sort(Comparator.comparing(
                AplicacionVacuna::getFechaProximaDosis));

        return List.copyOf(alertas);
    }
}