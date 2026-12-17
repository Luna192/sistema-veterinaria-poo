package com.veterinaria.aplicacion;

import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

import com.veterinaria.modelo.Cliente;
import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.Especie;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Veterinario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HistorialAtencionesTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void consultaSoloAtendidosDeLaMascotaEnOrdenCronologico() {
        LocalDateTime inicio = LocalDate.now()
                .plusDays(3)
                .atTime(8, 0);

        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            Turno tardio = servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(
                            datos.consultaId(), null)),
                    inicio.plusHours(3));

            atender(fabrica, servicio, tardio, "Control tardío");

            servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(
                            datos.consultaId(), null)),
                    inicio.plusHours(1));

            Turno confirmado = servicio.registrarTurno(
                    datos.clienteId(), "F-1", null,
                    List.of(new ServicioSolicitado(
                            datos.peluqueriaId(), null)),
                    inicio.plusHours(2));

            servicio.confirmarTurno(
                    identificador(fabrica, confirmado));

            Turno cancelado = servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(
                            datos.consultaId(), null)),
                    inicio.plusHours(4));

            servicio.cancelarTurno(
                    identificador(fabrica, cancelado),
                    cancelado.getFechaHoraInicio().minusHours(48));

            Turno temprano = servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(
                            datos.consultaId(), null)),
                    inicio);

            atender(fabrica, servicio, temprano, "Control temprano");

            Turno otraMascota = servicio.registrarTurno(
                    datos.clienteId(), "F-2", null,
                    List.of(new ServicioSolicitado(
                            datos.peluqueriaId(), null)),
                    inicio.plusHours(1));

            Long otroId = identificador(fabrica, otraMascota);

            servicio.confirmarTurno(otroId);
            transcurrirReserva(fabrica, otroId);
            servicio.marcarAtendido(otroId);
        }

        List<Turno> historial;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            historial = servicio.consultarHistorial(
                    datos.clienteId(), " F-1 ");

            assertEquals(6, servicio.listarTurnos().size());
        }

        assertEquals(2, historial.size());

        assertEquals(
                List.of(inicio.minusDays(30), inicio.plusHours(3).minusDays(30)),
                historial.stream()
                        .map(Turno::getFechaHoraInicio)
                        .toList());

        assertTrue(
                historial.stream().allMatch(
                        turno -> turno.getEstado() == EstadoTurno.ATENDIDO));

        assertTrue(
                historial.stream().allMatch(
                        turno -> turno.getMascota()
                                .getNumeroFicha().equals("F-1")));

        assertEquals(
                "Control temprano",
                historial.get(0).getDetalles().get(0)
                        .getDiagnostico().orElseThrow());

        assertEquals(
                "Control tardío",
                historial.get(1).getDetalles().get(0)
                        .getDiagnostico().orElseThrow());

        assertEquals(
                "Ana",
                historial.get(0).getMascota()
                        .getCliente().getNombre());

        assertThrows(
                UnsupportedOperationException.class,
                historial::clear);
    }

    @Test
    void permiteConsultarAtencionesAnterioresDeMascotaDadaDeBaja() {
        Datos datos;

        try (EntityManagerFactory fabrica = crearFabrica("create")) {
            datos = prepararDatos(fabrica);

            ServicioTurnos servicio = new ServicioTurnos(fabrica);

            Turno turno = servicio.registrarTurno(
                    datos.clienteId(), "F-1", datos.veterinarioId(),
                    List.of(new ServicioSolicitado(
                            datos.consultaId(), null)),
                    LocalDate.now().plusDays(3).atTime(9, 0));

            atender(fabrica, servicio, turno, "Sin alteraciones");

            new ServicioClientes(fabrica).darDeBajaMascota(
                    datos.clienteId(), "F-1");
        }

        List<Turno> historial;

        try (EntityManagerFactory fabrica = crearFabrica("validate")) {
            historial = new ServicioTurnos(fabrica)
                    .consultarHistorial(datos.clienteId(), "F-1");
        }

        assertEquals(1, historial.size());

        assertEquals(
                EstadoTurno.ATENDIDO,
                historial.get(0).getEstado());

        assertFalse(
                historial.get(0).getMascota().estaActiva());

        assertEquals(
                "Sin alteraciones",
                historial.get(0).getDetalles().get(0)
                        .getDiagnostico().orElseThrow());
    }

    private void atender(
            EntityManagerFactory fabrica,
            ServicioTurnos servicio,
            Turno turno,
            String diagnostico) {

        Long id = identificador(fabrica, turno);

        servicio.confirmarTurno(id);
        transcurrirReserva(fabrica, id);
        servicio.registrarResultado(id, 0, diagnostico, "");
        servicio.marcarAtendido(id);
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

                ConsultaMedica consulta = new ConsultaMedica(
                        "Consulta", new BigDecimal("20000.125"), 30);

                Peluqueria peluqueria = new Peluqueria(
                        "Baño", new BigDecimal("10000"), 30);

                em.persist(cliente);
                em.persist(veterinario);
                em.persist(consulta);
                em.persist(peluqueria);

                em.getTransaction().commit();

                return new Datos(
                        cliente.getId(),
                        identificador(fabrica, veterinario),
                        identificador(fabrica, consulta),
                        identificador(fabrica, peluqueria));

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
                + carpetaTemporal.resolve("historial-atenciones")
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
            Long consultaId,
            Long peluqueriaId) {
    }
}
