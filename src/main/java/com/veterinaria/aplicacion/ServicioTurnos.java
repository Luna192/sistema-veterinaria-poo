package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.DetalleTurno;
import com.veterinaria.modelo.Mascota;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.persistencia.RepositorioClientes;
import com.veterinaria.persistencia.RepositorioTurnos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

public class ServicioTurnos {

    private final EntityManagerFactory fabrica;

    public ServicioTurnos(EntityManagerFactory fabrica) {
        this.fabrica = Objects.requireNonNull(
                fabrica,
                "La fábrica de EntityManager es obligatoria.");
    }

    public Turno registrarTurno(
            Long clienteId,
            String numeroFicha,
            Long veterinarioId,
            List<ServicioSolicitado> servicios,
            LocalDateTime fechaHoraInicio) {

        return ejecutarTransaccion(em -> {
            Mascota mascota = buscarMascota(
                    em, clienteId, numeroFicha);

            Veterinario veterinario = buscarVeterinario(
                    em, veterinarioId);

            List<DetalleTurno> detalles = crearDetalles(
                    em, servicios);

            Turno nuevo = new Turno(
                    mascota,
                    veterinario,
                    detalles,
                    fechaHoraInicio);

            RepositorioTurnos repositorio =
                    new RepositorioTurnos(em);

            RegistroTurnos registro =
                    new RegistroTurnos(repositorio.listar());

            registro.registrar(nuevo);

            return repositorio.guardar(nuevo);
        });
    }

    public List<Turno> listarTurnos() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return new RepositorioTurnos(em).listar();
        }
    }

    public List<Turno> consultarHistorial(
            Long clienteId,
            String numeroFicha) {

        try (EntityManager em = fabrica.createEntityManager()) {
            Mascota mascota = buscarMascota(
                    em, clienteId, numeroFicha);

            RegistroTurnos registro = new RegistroTurnos(
                    new RepositorioTurnos(em).listar());

            return registro.consultarHistorial(mascota);
        }
    }

    public List<Opcion<Turno>> listarOpcionesTurnos() {
        try (EntityManager em = fabrica.createEntityManager()) {
            return new RepositorioTurnos(em).listar().stream()
                    .map(turno -> new Opcion<>(
                            (Long) fabrica.getPersistenceUnitUtil()
                                    .getIdentifier(turno),
                            turno.getFechaHoraInicio() + " - "
                                    + turno.getMascota().getNumeroFicha() + " - "
                                    + turno.getMascota().getNombre(),
                            turno))
                    .toList();
        }
    }

    public Turno consultarTurno(Long turnoId) {
        try (EntityManager em = fabrica.createEntityManager()) {
            return buscarTurno(em, turnoId);
        }
    }

    public Turno confirmarTurno(Long turnoId) {
        return ejecutarCambio(turnoId, Turno::confirmar);
    }

    public Turno cancelarTurno(
            Long turnoId,
            LocalDateTime fechaActual) {

        return ejecutarCambio(
                turnoId,
                turno -> turno.cancelar(fechaActual));
    }

    public Turno marcarAtendido(Long turnoId) {
        return ejecutarCambio(turnoId, Turno::marcarAtendido);
    }

    public Turno registrarResultado(
            Long turnoId,
            int indiceDetalle,
            String diagnostico,
            String tratamiento) {

        return ejecutarCambio(turnoId, turno -> {
            List<DetalleTurno> detalles = turno.getDetalles();

            if (indiceDetalle < 0
                    || indiceDetalle >= detalles.size()) {
                throw new DatosInvalidosException(
                        "El detalle seleccionado no existe en el turno.");
            }

            turno.registrarResultado(
                    detalles.get(indiceDetalle),
                    diagnostico,
                    tratamiento);
        });
    }

    private Turno ejecutarCambio(
            Long turnoId,
            Consumer<Turno> cambio) {

        return ejecutarTransaccion(em -> {
            Turno turno = buscarTurno(em, turnoId);

            cambio.accept(turno);

            return turno;
        });
    }

    private Turno ejecutarTransaccion(
            Function<EntityManager, Turno> operacion) {

        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                Turno turno = operacion.apply(em);

                em.getTransaction().commit();
                return turno;

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private Turno buscarTurno(
            EntityManager em,
            Long turnoId) {

        return new RepositorioTurnos(em).buscarPorId(turnoId)
                .orElseThrow(() -> new DatosInvalidosException(
                        "El turno no existe."));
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

    private Veterinario buscarVeterinario(
            EntityManager em,
            Long veterinarioId) {

        if (veterinarioId == null) {
            return null;
        }

        Veterinario veterinario = em.find(
                Veterinario.class, veterinarioId);

        if (veterinario == null) {
            throw new DatosInvalidosException(
                    "El veterinario no existe.");
        }

        return veterinario;
    }

    private List<DetalleTurno> crearDetalles(
            EntityManager em,
            List<ServicioSolicitado> solicitados) {

        if (solicitados == null || solicitados.isEmpty()) {
            throw new DatosInvalidosException(
                    "El turno debe contener al menos un servicio.");
        }

        List<DetalleTurno> detalles = new ArrayList<>();

        for (ServicioSolicitado solicitado : solicitados) {
            if (solicitado == null
                    || solicitado.servicioId() == null) {
                throw new DatosInvalidosException(
                        "Debe indicar cada servicio solicitado.");
            }

            Servicio servicio = em.find(
                    Servicio.class, solicitado.servicioId());

            if (servicio == null) {
                throw new DatosInvalidosException(
                        "Uno de los servicios solicitados no existe.");
            }

            DetalleTurno detalle;

            if (solicitado.duracionMinutos() == null) {
                detalle = new DetalleTurno(servicio);
            } else {
                detalle = new DetalleTurno(
                        servicio,
                        solicitado.duracionMinutos());
            }

            detalle.registrarObservaciones(
                    solicitado.observaciones());

            detalles.add(detalle);
        }

        return detalles;
    }
}