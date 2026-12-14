package com.veterinaria.aplicacion;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.Especialidad;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Vacunacion;
import com.veterinaria.modelo.Veterinario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

final class InicializadorDatosDemostracion {

    private final EntityManagerFactory fabrica;
    private final ContextoAplicacion contexto;

    InicializadorDatosDemostracion(
            EntityManagerFactory fabrica,
            ContextoAplicacion contexto) {
        this.fabrica = fabrica;
        this.contexto = contexto;
    }

    void cargar() {
        List<Opcion<Veterinario>> veterinarios =
                contexto.getServicioCatalogos().listarVeterinarios();
        persistirVeterinario("MAT-456", "Diego", "Fernández",
                Especialidad.CIRUGIA, veterinarios);
        persistirVeterinario("MAT-789", "Carla", "Gómez",
                Especialidad.DERMATOLOGIA, veterinarios);

        veterinarios = contexto.getServicioCatalogos().listarVeterinarios();
        List<Opcion<Servicio>> servicios =
                contexto.getServicioCatalogos().listarServicios();
        List<Opcion<Vacuna>> vacunas =
                contexto.getServicioCatalogos().listarVacunas();

        Cliente ana = crearCliente("Ana", "Pérez", "30123456",
                "376 412-3456", "ana.perez@example.com");
        agregarMascota(ana, "HC-1001", "Toby", Especie.PERRO,
                "Labrador", LocalDate.now().minusYears(5));
        agregarMascota(ana, "HC-1002", "Mora", Especie.GATO,
                "Europeo", LocalDate.now().minusYears(3));
        contexto.getServicioClientes().darDeBajaMascota(ana.getId(), "HC-1002");

        Cliente bruno = crearCliente("Bruno", "López", "28456789",
                "376 455-1290", "bruno.lopez@example.com");
        agregarMascota(bruno, "HC-2001", "Rocco", Especie.PERRO,
                "Mestizo", LocalDate.now().minusYears(4));

        Cliente lucia = crearCliente("Lucía", "Ramírez", "32987654",
                "376 498-7621", "lucia.ramirez@example.com");
        agregarMascota(lucia, "HC-3001", "Nube", Especie.CONEJO,
                "Enano", LocalDate.now().minusYears(2));
        agregarMascota(lucia, "HC-3002", "Coco", Especie.GATO,
                "Siamés", LocalDate.now().minusYears(1));

        Cliente sofia = crearCliente("Sofía", "Benítez", "35432109",
                "376 433-9087", "sofia.benitez@example.com");
        agregarMascota(sofia, "HC-4001", "Kiwi", Especie.AVE,
                "Periquito", LocalDate.now().minusYears(2));

        Opcion<Servicio> consulta = servicio(servicios, com.veterinaria.modelo.ConsultaMedica.class);
        Opcion<Servicio> vacunacion = servicio(servicios, Vacunacion.class);
        Opcion<Servicio> guarderia = servicio(servicios, Guarderia.class);
        Opcion<Servicio> peluqueria = servicio(servicios, Peluqueria.class);
        Opcion<Vacuna> antirrabica = vacunas.stream()
                .filter(opcion -> opcion.valor().getNombreComercial().equals("Antirrábica"))
                .findFirst().orElseThrow();

        ServicioTurnos turnos = contexto.getServicioTurnos();
        LocalDate hoy = LocalDate.now();
        LocalDateTime turnoDeHoy = LocalDateTime.now().plusMinutes(30)
                .withSecond(0).withNano(0);
        Turno aplicacionHoy = turnos.registrarTurno(
                lucia.getId(), "HC-3002", veterinarios.get(1).id(),
                List.of(new ServicioSolicitado(vacunacion.id(), null)),
                turnoDeHoy);
        Long aplicacionHoyId = contexto.obtenerIdentificador(aplicacionHoy);
        turnos.confirmarTurno(aplicacionHoyId);
        contexto.getServicioVacunaciones().registrarConTurno(
                aplicacionHoyId, 0, antirrabica.id(), hoy);

        Turno consultaVacunacion = turnos.registrarTurno(
                bruno.getId(), "HC-2001", veterinarios.get(2).id(),
                List.of(new ServicioSolicitado(consulta.id(), null),
                        new ServicioSolicitado(vacunacion.id(), null)),
                hoy.plusDays(1).atTime(9, 0));
        turnos.confirmarTurno(contexto.obtenerIdentificador(consultaVacunacion));

        turnos.registrarTurno(
                ana.getId(), "HC-1001", veterinarios.get(0).id(),
                List.of(new ServicioSolicitado(consulta.id(), null)),
                hoy.plusDays(2).atTime(10, 0));

        turnos.registrarTurno(
                lucia.getId(), "HC-3001", null,
                List.of(new ServicioSolicitado(guarderia.id(), 180)),
                hoy.plusDays(3).atTime(9, 0));

        Turno peluqueriaAtendida = turnos.registrarTurno(
                ana.getId(), "HC-1001", null,
                List.of(new ServicioSolicitado(peluqueria.id(), null)),
                hoy.plusDays(4).atTime(11, 0));
        Long peluqueriaAtendidaId = contexto.obtenerIdentificador(peluqueriaAtendida);
        turnos.confirmarTurno(peluqueriaAtendidaId);
        turnos.marcarAtendido(peluqueriaAtendidaId);

        Turno peluqueriaCancelada = turnos.registrarTurno(
                lucia.getId(), "HC-3002", null,
                List.of(new ServicioSolicitado(peluqueria.id(), null)),
                hoy.plusDays(5).atTime(14, 0));
        turnos.cancelarTurno(
                contexto.obtenerIdentificador(peluqueriaCancelada),
                LocalDateTime.now());

        contexto.getServicioVacunaciones().registrarSinTurno(
                ana.getId(), "HC-1001", antirrabica.id(),
                veterinarios.get(0).id(),
                hoy.plusDays(20).minusMonths(antirrabica.valor().getPeriodicidadMeses()));
        contexto.getServicioVacunaciones().registrarSinTurno(
                bruno.getId(), "HC-2001", antirrabica.id(),
                veterinarios.get(1).id(),
                hoy.minusDays(10).minusMonths(antirrabica.valor().getPeriodicidadMeses()));
        contexto.getServicioVacunaciones().registrarSinTurno(
                lucia.getId(), "HC-3001", antirrabica.id(),
                veterinarios.get(2).id(),
                hoy.plusMonths(6).minusMonths(antirrabica.valor().getPeriodicidadMeses()));
    }

    private void persistirVeterinario(
            String matricula,
            String nombre,
            String apellido,
            Especialidad especialidad,
            List<Opcion<Veterinario>> existentes) {
        if (existentes.stream().anyMatch(
                opcion -> opcion.valor().getMatricula().equals(matricula))) {
            return;
        }

        Veterinario veterinario = new Veterinario(matricula, nombre, apellido);
        veterinario.agregarEspecialidad(especialidad);
        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();
            try {
                em.persist(veterinario);
                em.getTransaction().commit();
            } catch (RuntimeException error) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw error;
            }
        }
    }

    private Cliente crearCliente(
            String nombre, String apellido, String dni,
            String telefono, String email) {
        return contexto.getServicioClientes().registrarCliente(
                nombre, apellido, dni, telefono, email);
    }

    private void agregarMascota(
            Cliente cliente, String ficha, String nombre,
            Especie especie, String raza, LocalDate nacimiento) {
        contexto.getServicioClientes().registrarMascota(
                cliente.getId(), ficha, nombre, especie, raza, nacimiento);
    }

    private Opcion<Servicio> servicio(
            List<Opcion<Servicio>> opciones,
            Class<? extends Servicio> tipo) {
        return opciones.stream()
                .filter(opcion -> tipo.isInstance(opcion.valor()))
                .findFirst().orElseThrow();
    }
}
