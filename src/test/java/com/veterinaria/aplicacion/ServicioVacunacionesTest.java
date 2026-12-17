package com.veterinaria.aplicacion;

import com.veterinaria.modelo.AplicacionVacuna;
import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacuna;
import com.veterinaria.modelo.Vacunacion;
import com.veterinaria.modelo.Veterinario;
import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

class ServicioVacunacionesTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void rechazaVacunacionAnticipadaSinPersistirYPermiteRegistrarSinTurno() {
        Datos datos;
        Long turnoId;
        LocalDate hoy = LocalDate.now();
        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            turnoId = crearTurno(fabrica, datos, true);
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);
            DatosInvalidosException error = assertThrows(DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(turnoId, 1, datos.vacunaA(), hoy));
            assertTrue(error.getMessage().contains("fecha y hora de inicio"));
            assertTrue(servicio.listarAplicaciones().isEmpty());
        }
        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);
            assertTrue(servicio.consultarAplicaciones(datos.clienteId(), "F-1").isEmpty());
            Turno turno = new ServicioTurnos(fabrica).consultarTurno(turnoId);
            assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
            assertTrue(turno.getDetalles().get(1).getAplicacionVacuna().isEmpty());
            AplicacionVacuna directa = servicio.registrarSinTurno(datos.clienteId(), "F-1",
                    datos.vacunaA(), datos.veterinarioId(), hoy);
            assertEquals(hoy, directa.getFechaAplicacion());
            assertEquals(1, servicio.consultarAplicaciones(datos.clienteId(), "F-1").size());
            assertTrue(new ServicioTurnos(fabrica).consultarTurno(turnoId)
                    .getDetalles().get(1).getAplicacionVacuna().isEmpty());
        }
        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            assertEquals(1, new ServicioVacunaciones(fabrica).listarAplicaciones().size());
        }
    }

    @Test
    void registraSinTurnoYConsultaSoloLasAplicacionesDeLaMascota() {
        LocalDate fecha = LocalDate.now().minusMonths(2);
        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), fecha);

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-2", datos.vacunaA(),
                    datos.veterinarioId(), fecha);
        }

        List<AplicacionVacuna> aplicaciones;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            aplicaciones = new ServicioVacunaciones(fabrica)
                    .consultarAplicaciones(datos.clienteId(), " F-1 ");
        }

        assertEquals(1, aplicaciones.size());

        AplicacionVacuna aplicacion = aplicaciones.get(0);

        assertEquals("F-1", aplicacion.getMascota().getNumeroFicha());
        assertEquals("Ana", aplicacion.getMascota().getCliente().getNombre());
        assertEquals("Vacuna A", aplicacion.getVacuna().getNombreComercial());
        assertEquals("MAT-123", aplicacion.getVeterinario().getMatricula());
        assertEquals(fecha, aplicacion.getFechaAplicacion());
        assertEquals(fecha.plusMonths(12), aplicacion.getFechaProximaDosis());
    }

    @Test
    void registraConTurnoYConservaUnaUnicaAplicacionVinculada() {
        LocalDate hoy = LocalDate.now();
        Datos datos;
        Long turnoId;
        Long aplicacionId;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            turnoId = crearTurno(fabrica, datos, false);

            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, 1, datos.vacunaA(), hoy));

            new ServicioTurnos(fabrica).confirmarTurno(turnoId);
            transcurrirReserva(fabrica, turnoId);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, -1, datos.vacunaA(), hoy));

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, 0, datos.vacunaA(), hoy));

            AplicacionVacuna nueva = servicio.registrarConTurno(
                    turnoId, 1, datos.vacunaA(), hoy);

            aplicacionId = identificador(fabrica, nueva);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, 1, datos.vacunaB(), hoy));
        }

        Turno recuperado;
        List<AplicacionVacuna> aplicaciones;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            recuperado = new ServicioTurnos(fabrica).consultarTurno(turnoId);

            aplicaciones = new ServicioVacunaciones(fabrica)
                    .consultarAplicaciones(datos.clienteId(), "F-1");

            assertEquals(1, aplicaciones.size());

            assertEquals(
                    aplicacionId,
                    identificador(
                            fabrica,
                            recuperado.getDetalles().get(1)
                                    .getAplicacionVacuna().orElseThrow()));

            assertEquals(
                    aplicacionId,
                    identificador(fabrica, aplicaciones.get(0)));
        }

        assertTrue(
                recuperado.getDetalles().get(0)
                        .getAplicacionVacuna().isEmpty());

        assertEquals(
                "MAT-123",
                aplicaciones.get(0).getVeterinario().getMatricula());

        assertEquals(hoy, aplicaciones.get(0).getFechaAplicacion());

        assertEquals(
                0,
                new BigDecimal("25000.50")
                        .compareTo(recuperado.calcularImporte()));
    }

    @Test
    void aplicacionDirectaVigenteImpideRepetirlaConTurno() {
        LocalDate hoy = LocalDate.now();
        Datos datos;
        Long turnoId;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            turnoId = crearTurno(fabrica, datos, true);

            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), hoy);
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, 1, datos.vacunaA(), hoy));

            assertEquals(
                    1,
                    servicio.consultarAplicaciones(
                            datos.clienteId(), "F-1").size());

            assertTrue(
                    new ServicioTurnos(fabrica).consultarTurno(turnoId)
                            .getDetalles().get(1)
                            .getAplicacionVacuna().isEmpty());
        }
    }

    @Test
    void aplicacionConTurnoVigenteImpideRepetirlaSinTurno() {
        LocalDate hoy = LocalDate.now();
        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);

            Long turnoId = crearTurno(fabrica, datos, true);

            transcurrirReserva(fabrica, turnoId);
            new ServicioVacunaciones(fabrica).registrarConTurno(
                    turnoId, 1, datos.vacunaA(), hoy);
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.registrarSinTurno(
                            datos.clienteId(), "F-1", datos.vacunaA(),
                            datos.veterinarioId(), hoy));

            assertEquals(
                    1,
                    servicio.consultarAplicaciones(
                            datos.clienteId(), "F-1").size());
        }
    }

    @Test
    void permiteNuevaDosisCuandoLaAnteriorEstaVencida() {
        LocalDate hoy = LocalDate.now();
        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);

            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), hoy.minusYears(2));
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            Long turnoId = crearTurno(fabrica, datos, true);

            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            transcurrirReserva(fabrica, turnoId);
            servicio.registrarConTurno(
                    turnoId, 1, datos.vacunaA(), hoy);

            List<AplicacionVacuna> historial =
                    servicio.consultarAplicaciones(
                            datos.clienteId(), "F-1");

            assertEquals(2, historial.size());

            assertEquals(
                    hoy.minusYears(2),
                    historial.get(0).getFechaAplicacion());

            assertEquals(
                    hoy,
                    historial.get(1).getFechaAplicacion());

            assertTrue(servicio.consultarAlertas(hoy).isEmpty());
        }
    }

    @Test
    void consultaAlertasDeUltimasDosisConPlazoPredeterminadoYConfigurable() {
        LocalDate referencia = LocalDate.now().withDayOfMonth(1);

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            Datos datos = prepararDatos(fabrica);

            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), referencia.minusYears(2));

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), referencia.minusMonths(2));

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaB(),
                    datos.veterinarioId(),
                    referencia.minusYears(1).minusDays(1));

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaC(),
                    datos.veterinarioId(),
                    referencia.plusDays(20).minusMonths(12));

            servicio.registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaD(),
                    datos.veterinarioId(),
                    referencia.plusDays(45).minusMonths(12));
        }

        List<AplicacionVacuna> alertas30;
        List<AplicacionVacuna> alertas60;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            alertas30 = servicio.consultarAlertas(referencia);
            alertas60 = servicio.consultarAlertas(referencia, 60);

            assertThrows(
                    DatosInvalidosException.class,
                    () -> servicio.consultarAlertas(referencia, 0));
        }

        assertEquals(
                List.of("Vacuna B", "Vacuna C"),
                alertas30.stream()
                        .map(aplicacion ->
                                aplicacion.getVacuna().getNombreComercial())
                        .toList());

        assertEquals(
                List.of("Vacuna B", "Vacuna C", "Vacuna D"),
                alertas60.stream()
                        .map(aplicacion ->
                                aplicacion.getVacuna().getNombreComercial())
                        .toList());
    }

    @Test
    void conservaHistorialDeMascotaInactivaYRechazaNuevasAplicaciones() {
        LocalDate hoy = LocalDate.now();
        Datos datos;
        Long turnoId;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);
            turnoId = crearTurno(fabrica, datos, true);

            new ServicioVacunaciones(fabrica).registrarSinTurno(
                    datos.clienteId(), "F-1", datos.vacunaA(),
                    datos.veterinarioId(), hoy);

            new ServicioClientes(fabrica).darDeBajaMascota(
                    datos.clienteId(), "F-1");
        }

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioVacunaciones servicio = new ServicioVacunaciones(fabrica);

            assertThrows(
                    EntidadInactivaException.class,
                    () -> servicio.registrarSinTurno(
                            datos.clienteId(), "F-1", datos.vacunaB(),
                            datos.veterinarioId(), hoy));

            assertThrows(
                    EntidadInactivaException.class,
                    () -> servicio.registrarConTurno(
                            turnoId, 1, datos.vacunaB(), hoy));

            List<AplicacionVacuna> historial =
                    servicio.consultarAplicaciones(
                            datos.clienteId(), "F-1");

            assertEquals(1, historial.size());
            assertFalse(historial.get(0).getMascota().estaActiva());

            assertTrue(
                    new ServicioTurnos(fabrica).consultarTurno(turnoId)
                            .getDetalles().get(1)
                            .getAplicacionVacuna().isEmpty());
        }
    }

    private Long crearTurno(
            EntityManagerFactory fabrica,
            Datos datos,
            boolean confirmar) {

        ServicioTurnos servicio = new ServicioTurnos(fabrica);

        Turno turno = servicio.registrarTurno(
                datos.clienteId(),
                "F-1",
                datos.veterinarioId(),
                List.of(
                        new ServicioSolicitado(datos.peluqueriaId(), null),
                        new ServicioSolicitado(datos.vacunacionId(), null)),
                LocalDate.now().plusDays(3).atTime(9, 0));

        Long id = identificador(fabrica, turno);

        if (confirmar) {
            servicio.confirmarTurno(id);
        }

        return id;
    }

    private Datos prepararDatos(EntityManagerFactory fabrica) {
        try (EntityManager em = fabrica.createEntityManager()) {
            em.getTransaction().begin();

            try {
                Cliente cliente = new Cliente(
                        "Ana", "Perez", "123", "123456", "");

                cliente.registrarMascota(
                        "F-1", "Toby", Especie.PERRO, "",
                        LocalDate.now().minusYears(3));

                cliente.registrarMascota(
                        "F-2", "Toby", Especie.PERRO, "",
                        LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                        "MAT-123", "Laura", "Sosa");

                Vacunacion vacunacion = new Vacunacion(
                        "Vacunación", new BigDecimal("15000.50"), 15);

                Peluqueria peluqueria = new Peluqueria(
                        "Baño", new BigDecimal("10000"), 30);

                Vacuna a = new Vacuna("Vacuna A", "Enfermedad A", 12);
                Vacuna b = new Vacuna("Vacuna B", "Enfermedad B", 12);
                Vacuna c = new Vacuna("Vacuna C", "Enfermedad C", 12);
                Vacuna d = new Vacuna("Vacuna D", "Enfermedad D", 12);

                em.persist(cliente);
                em.persist(veterinario);
                em.persist(vacunacion);
                em.persist(peluqueria);
                em.persist(a);
                em.persist(b);
                em.persist(c);
                em.persist(d);

                em.getTransaction().commit();

                return new Datos(
                        cliente.getId(),
                        identificador(fabrica, veterinario),
                        identificador(fabrica, vacunacion),
                        identificador(fabrica, peluqueria),
                        identificador(fabrica, a),
                        identificador(fabrica, b),
                        identificador(fabrica, c),
                        identificador(fabrica, d));

            } catch (RuntimeException e) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }

                throw e;
            }
        }
    }

    private Long identificador(
            EntityManagerFactory fabrica,
            Object entidad) {

        return (Long) fabrica.getPersistenceUnitUtil()
                .getIdentifier(entidad);
    }

    private EntityManagerFactory crearFabrica(String accionEsquema) {
        String url = "jdbc:h2:file:"
                + carpetaTemporal.resolve("servicio-vacunaciones")
                        .toAbsolutePath()
                        .toString()
                        .replace('\\', '/');

        return Persistence.createEntityManagerFactory(
                "veterinariaPU",
                Map.of(
                        "jakarta.persistence.jdbc.url", url,
                        "hibernate.hbm2ddl.auto", accionEsquema,
                        "hibernate.show_sql", "false"));
    }

    private record Datos(
            Long clienteId,
            Long veterinarioId,
            Long vacunacionId,
            Long peluqueriaId,
            Long vacunaA,
            Long vacunaB,
            Long vacunaC,
            Long vacunaD) {
    }
}
