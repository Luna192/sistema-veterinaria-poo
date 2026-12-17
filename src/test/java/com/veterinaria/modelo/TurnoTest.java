package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.veterinaria.modelo.excepciones.EntidadInactivaException;
import static com.veterinaria.soporte.TurnosDePrueba.transcurrirReserva;

class TurnoTest {

        @Test
        void rechazaDetalleCompartidoSinOcuparLosDetallesLibres() {
                Cliente ana = new Cliente(
                                "Ana", "Pérez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Vacunacion primerServicio = new Vacunacion(
                                "Vacunación", new BigDecimal("15000"), 15);

                Vacunacion segundoServicio = new Vacunacion(
                                "Otra vacunación", new BigDecimal("18000"), 20);

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                DetalleTurno ocupado = new DetalleTurno(primerServicio);
                DetalleTurno libre = new DetalleTurno(segundoServicio);

                LocalDateTime inicio = LocalDate.now().plusDays(1).atTime(10, 0);

                Turno primero = new Turno(
                                toby, veterinario, List.of(ocupado), inicio);

                assertThrows(DatosInvalidosException.class,
                                () -> new Turno(
                                                toby, veterinario,
                                                List.of(libre, ocupado),
                                                inicio.plusHours(1)));

                Turno segundo = assertDoesNotThrow(
                                () -> new Turno(
                                                toby, veterinario, List.of(libre),
                                                inicio.plusHours(2)));

                assertEquals(1, primero.getDetalles().size());
                assertSame(ocupado, primero.getDetalles().get(0));
                assertSame(libre, segundo.getDetalles().get(0));
        }

        @Test
        void calculaHorariosConsecutivosDeLosServicios() {
                Cliente ana = new Cliente(
                                "Ana", "Pérez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                DetalleTurno consulta = new DetalleTurno(
                                new ConsultaMedica(
                                                "Consulta", new BigDecimal("20000"), 30));

                DetalleTurno vacunacion = new DetalleTurno(
                                new Vacunacion(
                                                "Vacunación", new BigDecimal("15000"), 15));

                DetalleTurno peluqueria = new DetalleTurno(
                                new Peluqueria(
                                                "Peluquería", new BigDecimal("10000"), 45));

                LocalDateTime inicio = LocalDate.now().plusDays(1).atTime(10, 0);

                Turno turno = new Turno(
                                toby, veterinario,
                                List.of(consulta, vacunacion, peluqueria),
                                inicio);

                assertEquals(inicio, turno.calcularInicioDetalle(consulta));
                assertEquals(
                                inicio.plusMinutes(30),
                                turno.calcularFinDetalle(consulta));

                assertEquals(
                                inicio.plusMinutes(30),
                                turno.calcularInicioDetalle(vacunacion));
                assertEquals(
                                inicio.plusMinutes(45),
                                turno.calcularFinDetalle(vacunacion));

                assertEquals(
                                inicio.plusMinutes(45),
                                turno.calcularInicioDetalle(peluqueria));
                assertEquals(
                                inicio.plusMinutes(90),
                                turno.calcularFinDetalle(peluqueria));

                assertEquals(90, turno.calcularDuracionTotal());
                assertEquals(
                                turno.calcularFinDetalle(peluqueria),
                                turno.calcularFechaHoraFin());
        }

        @Test
        void comparaSoloLosIntervalosQueRequierenVeterinario() {
                Cliente ana = new Cliente(
                                "Ana", "Pérez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Mascota luna = ana.registrarMascota(
                                "F-2", "Luna", Especie.GATO, "",
                                LocalDate.now().minusYears(2));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                ConsultaMedica consulta = new ConsultaMedica(
                                "Consulta", new BigDecimal("20000"), 30);

                Peluqueria peluqueria = new Peluqueria(
                                "Peluquería", new BigDecimal("10000"), 60);

                LocalDateTime inicio = LocalDate.now().plusDays(2).atTime(10, 0);

                Turno primero = new Turno(
                                toby, veterinario,
                                List.of(
                                                new DetalleTurno(consulta),
                                                new DetalleTurno(peluqueria)),
                                inicio);

                Turno superpuesto = new Turno(
                                luna, veterinario,
                                List.of(new DetalleTurno(consulta)),
                                inicio.plusMinutes(15));

                Turno contiguo = new Turno(
                                luna, veterinario,
                                List.of(new DetalleTurno(consulta)),
                                inicio.plusMinutes(30));

                assertTrue(primero.seSolapaVeterinarioCon(superpuesto));
                assertTrue(superpuesto.seSolapaVeterinarioCon(primero));

                assertFalse(primero.seSolapaVeterinarioCon(contiguo));
                assertFalse(contiguo.seSolapaVeterinarioCon(primero));

                assertTrue(primero.seSolapaCon(contiguo));

                superpuesto.cancelar(inicio.minusDays(2));

                assertFalse(primero.seSolapaVeterinarioCon(superpuesto));
        }

        @Test
        void rechazaDetalleNuloAlRegistrarResultado() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                DetalleTurno detalle = new DetalleTurno(
                                new ConsultaMedica(
                                                "Consulta", new BigDecimal("20000"), 30));

                Turno turno = new Turno(
                                toby, veterinario, List.of(detalle),
                                LocalDateTime.now().plusDays(3));

                turno.confirmar();

                assertThrows(DatosInvalidosException.class,
                                () -> turno.registrarResultado(
                                                null, "Sin alteraciones", ""));

                assertTrue(detalle.getDiagnostico().isEmpty());
                assertTrue(detalle.getTratamiento().isEmpty());
                assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());
        }

        @Test
        void cancelacionExigeMasDeVeinticuatroHoras() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                DetalleTurno detalle = new DetalleTurno(
                                new Peluqueria(
                                                "Peluqueria", new BigDecimal("15000"), 30));

                LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(10, 0);

                Turno turno = new Turno(
                                toby, null, List.of(detalle), inicio);

                turno.confirmar();

                assertThrows(DatosInvalidosException.class,
                                () -> turno.cancelar(inicio.minusHours(24)));
                assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());

                assertThrows(DatosInvalidosException.class,
                                () -> turno.cancelar(inicio.minusHours(23)));
                assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());

                assertDoesNotThrow(
                                () -> turno.cancelar(
                                                inicio.minusHours(24).minusMinutes(1)));

                assertEquals(EstadoTurno.CANCELADO, turno.getEstado());
                assertFalse(turno.ocupaHorario());

                assertThrows(DatosInvalidosException.class, turno::confirmar);
                assertEquals(EstadoTurno.CANCELADO, turno.getEstado());
        }

        @Test
        void consultaExigeConfirmacionYDiagnosticoAntesDeAtender() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                DetalleTurno consulta = new DetalleTurno(
                                new ConsultaMedica(
                                                "Consulta", new BigDecimal("20000"), 30));

                LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(10, 0);

                Turno turno = new Turno(
                                toby, veterinario, List.of(consulta), inicio);

                assertThrows(DatosInvalidosException.class, turno::marcarAtendido);
                assertEquals(EstadoTurno.PENDIENTE, turno.getEstado());

                turno.confirmar();
                transcurrirReserva(turno);

                assertThrows(DatosInvalidosException.class, turno::marcarAtendido);
                assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());

                turno.registrarResultado(consulta, "Sin alteraciones", "");
                turno.marcarAtendido();

                assertEquals(EstadoTurno.ATENDIDO, turno.getEstado());
                assertEquals(
                                "Sin alteraciones",
                                consulta.getDiagnostico().orElseThrow());
                assertTrue(consulta.getTratamiento().isEmpty());

                assertThrows(DatosInvalidosException.class,
                                () -> turno.cancelar(inicio.minusDays(2)));
                assertEquals(EstadoTurno.ATENDIDO, turno.getEstado());
        }

        @Test
        void peluqueriaRechazaResultadosClinicosYPermiteAtencion() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                DetalleTurno detalle = new DetalleTurno(
                                new Peluqueria(
                                                "Peluqueria", new BigDecimal("15000"), 30));

                Turno turno = new Turno(
                                toby, null, List.of(detalle),
                                LocalDateTime.now().plusDays(3));

                turno.confirmar();

                assertThrows(DatosInvalidosException.class,
                                () -> turno.registrarResultado(
                                                detalle, "No corresponde", "No corresponde"));

                assertTrue(detalle.getDiagnostico().isEmpty());
                assertTrue(detalle.getTratamiento().isEmpty());
                assertEquals(EstadoTurno.CONFIRMADO, turno.getEstado());

                transcurrirReserva(turno);
                assertDoesNotThrow(turno::marcarAtendido);
                assertEquals(EstadoTurno.ATENDIDO, turno.getEstado());
        }

        @Test
        void bajaDeMascotaBloqueaAtencionesYPermiteCancelar() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                ConsultaMedica servicio = new ConsultaMedica(
                                "Consulta", new BigDecimal("20000"), 30);

                DetalleTurno detallePendiente = new DetalleTurno(servicio);
                DetalleTurno detalleConfirmado = new DetalleTurno(servicio);

                LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(10, 0);

                Turno pendiente = new Turno(
                                toby, veterinario, List.of(detallePendiente), inicio);

                Turno confirmado = new Turno(
                                toby, veterinario, List.of(detalleConfirmado),
                                inicio.plusHours(1));

                confirmado.confirmar();
                transcurrirReserva(confirmado);
                confirmado.registrarResultado(
                                detalleConfirmado, "Sin alteraciones", "");

                toby.darDeBaja();

                assertThrows(EntidadInactivaException.class, pendiente::confirmar);
                assertEquals(EstadoTurno.PENDIENTE, pendiente.getEstado());

                assertThrows(
                                EntidadInactivaException.class,
                                confirmado::marcarAtendido);

                assertThrows(EntidadInactivaException.class,
                                () -> confirmado.registrarResultado(
                                                detalleConfirmado, "Otro diagnostico", "Otro tratamiento"));

                assertEquals(EstadoTurno.CONFIRMADO, confirmado.getEstado());
                assertEquals(
                                "Sin alteraciones",
                                detalleConfirmado.getDiagnostico().orElseThrow());
                assertTrue(detalleConfirmado.getTratamiento().isEmpty());

                assertDoesNotThrow(
                                () -> pendiente.cancelar(inicio.minusDays(2)));
                assertEquals(EstadoTurno.CANCELADO, pendiente.getEstado());
        }

        @Test
        void conservaPreciosHistoricosAlActualizarServicios() {
                Cliente ana = new Cliente(
                                "Ana", "Perez", "123", "123456", "");

                Mascota toby = ana.registrarMascota(
                                "F-1", "Toby", Especie.PERRO, "",
                                LocalDate.now().minusYears(3));

                Veterinario veterinario = new Veterinario(
                                "MAT-123", "Laura", "Sosa");

                ConsultaMedica consulta = new ConsultaMedica(
                                "Consulta", new BigDecimal("20000"), 30);

                Peluqueria peluqueria = new Peluqueria(
                                "Peluqueria", new BigDecimal("10000"), 45);

                DetalleTurno detalleConsulta = new DetalleTurno(consulta);
                DetalleTurno detallePeluqueria = new DetalleTurno(peluqueria);

                LocalDateTime inicio = LocalDate.now().plusDays(3).atTime(10, 0);

                Turno original = new Turno(
                                toby, veterinario,
                                List.of(detalleConsulta, detallePeluqueria),
                                inicio);

                consulta.actualizarPrecio(new BigDecimal("30000"));
                peluqueria.actualizarPrecio(new BigDecimal("15000"));

                assertEquals(
                                new BigDecimal("20000"),
                                detalleConsulta.getPrecioCongelado());
                assertEquals(
                                new BigDecimal("10000"),
                                detallePeluqueria.getPrecioCongelado());
                assertEquals(
                                new BigDecimal("30000"),
                                original.calcularImporte());

                Turno posterior = new Turno(
                                toby, veterinario,
                                List.of(
                                                new DetalleTurno(consulta),
                                                new DetalleTurno(peluqueria)),
                                inicio.plusHours(2));

                assertEquals(
                                new BigDecimal("45000"),
                                posterior.calcularImporte());
        }
}
