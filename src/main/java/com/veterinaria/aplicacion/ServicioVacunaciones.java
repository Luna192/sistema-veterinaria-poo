package com.veterinaria.aplicacion;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.persistencia.RepositorioAplicacionesVacuna;
import com.veterinaria.persistencia.RepositorioClientes;
import com.veterinaria.persistencia.RepositorioTurnos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public class ServicioVacunaciones {

    private final EntityManagerFactory fabrica;

    public ServicioVacunaciones(EntityManagerFactory fabrica) {
        this.fabrica = Objects.requireNonNull(
                fabrica,
                "La fábrica de EntityManager es obligatoria.");
    }

    public AplicacionVacuna registrarSinTurno(
            Long clienteId,
            String numeroFicha,
            Long vacunaId,
            Long veterinarioId,
            LocalDate fecha) {

        return ejecutarTransaccion(em -> {
            Mascota mascota = buscarMascota(
                    em, clienteId, numeroFicha);

            Vacuna vacuna = buscarVacuna(em, vacunaId);

            Veterinario veterinario = buscarVeterinario(
                    em, veterinarioId);

            AplicacionVacuna nueva = crearRegistro(em).registrarSinTurno(
                    mascota, vacuna, veterinario, fecha);

            return new RepositorioAplicacionesVacuna(em).guardar(nueva);
        });
    }

    public AplicacionVacuna registrarConTurno(
            Long turnoId,
            int indiceDetalle,
            Long vacunaId,
            LocalDate fecha) {

        return ejecutarTransaccion(em -> {
            Turno turno = new RepositorioTurnos(em)
                    .buscarPorId(turnoId)
                    .orElseThrow(() -> new DatosInvalidosException(
                            "El turno no existe."));

            List<DetalleTurno> detalles = turno.getDetalles();

            if (indiceDetalle < 0 || indiceDetalle >= detalles.size()) {
                throw new DatosInvalidosException(
                        "El detalle seleccionado no existe en el turno.");
            }

            Vacuna vacuna = buscarVacuna(em, vacunaId);

            AplicacionVacuna nueva = crearRegistro(em).registrarConTurno(
                    turno,
                    detalles.get(indiceDetalle),
                    vacuna,
                    fecha);

            return new RepositorioAplicacionesVacuna(em).guardar(nueva);
        });
    }

    public List<AplicacionVacuna> consultarAplicaciones(
            Long clienteId,
            String numeroFicha) {

        try (EntityManager em = fabrica.createEntityManager()) {
            Mascota mascota = buscarMascota(
                    em, clienteId, numeroFicha);

            return crearRegistro(em).consultarAplicaciones(mascota);
        }
    }

    public List<AplicacionVacuna> listarAplicaciones() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return new RepositorioAplicacionesVacuna(em).listar();
        }
    }

    public List<AplicacionVacuna> consultarAlertas(LocalDate fechaActual) {
        return consultarAlertas(fechaActual, 30);
    }

    public List<AplicacionVacuna> consultarAlertas(
            LocalDate fechaActual,
            int diasAlerta) {

        try (EntityManager em = fabrica.createEntityManager()) {
            return crearRegistro(em).consultarAlertas(
                    fechaActual, diasAlerta);
        }
    }

    private RegistroVacunaciones crearRegistro(EntityManager em) {
        return new RegistroVacunaciones(
                new RepositorioAplicacionesVacuna(em).listar());
    }

    private AplicacionVacuna ejecutarTransaccion(
            Function<EntityManager, AplicacionVacuna> operacion) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                AplicacionVacuna aplicacion = operacion.apply(em);

                em.getTransaction().commit();
                return aplicacion;

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private Mascota buscarMascota(
            EntityManager em,
            Long clienteId,
            String numeroFicha) {

        if (numeroFicha == null || numeroFicha.isBlank()) {
            throw new DatosInvalidosException(
                    "El número de ficha es obligatorio.");
        }

        Cliente cliente = new RepositorioClientes(em)
                .buscarPorId(clienteId)
                .orElseThrow(() -> new DatosInvalidosException(
                        "El cliente no existe."));

        String ficha = numeroFicha.strip();

        return cliente.getMascotas().stream()
                .filter(mascota ->
                        mascota.getNumeroFicha().equals(ficha))
                .findFirst()
                .orElseThrow(() -> new DatosInvalidosException(
                        "No existe una mascota con esa ficha para el cliente."));
    }

    private Vacuna buscarVacuna(EntityManager em, Long vacunaId) {
        if (vacunaId == null) {
            throw new DatosInvalidosException(
                    "La vacuna es obligatoria.");
        }

        Vacuna vacuna = em.find(Vacuna.class, vacunaId);

        if (vacuna == null) {
            throw new DatosInvalidosException(
                    "La vacuna no existe.");
        }

        return vacuna;
    }

    private Veterinario buscarVeterinario(
            EntityManager em,
            Long veterinarioId) {

        if (veterinarioId == null) {
            throw new DatosInvalidosException(
                    "El veterinario es obligatorio.");
        }

        Veterinario veterinario = em.find(
                Veterinario.class, veterinarioId);

        if (veterinario == null) {
            throw new DatosInvalidosException(
                    "El veterinario no existe.");
        }

        return veterinario;
    }
}
