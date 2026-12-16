package com.veterinaria.aplicacion;

import com.veterinaria.modelo.ConsultaMedica;
import com.veterinaria.modelo.EstadoTurno;
import com.veterinaria.modelo.Guarderia;
import com.veterinaria.modelo.Peluqueria;
import com.veterinaria.modelo.Servicio;
import com.veterinaria.modelo.Turno;
import com.veterinaria.modelo.Vacunacion;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class InicializadorDatosDemostracionTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void creaDatosDemostrativosYRecreaLaBaseTrasConservarlosAlCerrar() {
        Map<String, Object> url = Map.of(
                "jakarta.persistence.jdbc.url",
                "jdbc:h2:file:" + carpetaTemporal.resolve("veterinaria").toAbsolutePath());

        try (ContextoAplicacion contexto =
                ContextoAplicacion.abrirEntornoDesarrollo(url)) {
            assertDatosDemostracion(contexto, 4);
            contexto.getServicioClientes().registrarCliente(
                    "Registro", "Temporal", "999001", "3764000000", "");
            assertEquals(5, contexto.getServicioClientes().listarClientes().size());
        }

        Map<String, Object> validar = Map.of(
                "jakarta.persistence.jdbc.url", url.get("jakarta.persistence.jdbc.url"),
                "hibernate.hbm2ddl.auto", "validate",
                "hibernate.show_sql", "false");
        try (ContextoAplicacion contexto = ContextoAplicacion.abrir(validar)) {
            assertDatosDemostracion(contexto, 5);
            assertTrue(contexto.getServicioClientes().listarClientes().stream()
                    .anyMatch(cliente -> cliente.getDni().equals("999001")),
                    "Los registros deben seguir disponibles después de cerrar la aplicación.");
        }

        try (ContextoAplicacion contexto =
                ContextoAplicacion.abrirEntornoDesarrollo(url)) {
            assertDatosDemostracion(contexto, 4);
            assertFalse(contexto.getServicioClientes().listarClientes().stream()
                    .anyMatch(cliente -> cliente.getDni().equals("999001")),
                    "El siguiente inicio de desarrollo debe recrear el esquema.");
        }
    }

    private void assertDatosDemostracion(
            ContextoAplicacion contexto,
            int cantidadClientes) {
        var catalogos = contexto.getServicioCatalogos();
        var clientes = contexto.getServicioClientes().listarClientes();
        var veterinarios = catalogos.listarVeterinarios();
        var servicios = catalogos.listarServicios();
        var aplicaciones = contexto.getServicioVacunaciones().listarAplicaciones();
        var alertas = contexto.getServicioVacunaciones()
                .consultarAlertas(LocalDate.now(), 30);
        var opcionesTurnos = contexto.getServicioTurnos().listarOpcionesTurnos();

        assertEquals(cantidadClientes, clientes.size());
        assertEquals(6, clientes.stream().mapToInt(cliente -> cliente.getMascotas().size()).sum());
        assertEquals(1, clientes.stream().flatMap(cliente -> cliente.getMascotas().stream())
                .filter(mascota -> !mascota.estaActiva()).count());
        assertEquals(3, veterinarios.size());
        assertEquals(4, servicios.size());
        assertEquals(Set.of(ConsultaMedica.class, Vacunacion.class,
                        Guarderia.class, Peluqueria.class),
                servicios.stream().map(opcion -> opcion.valor().getClass()).collect(Collectors.toSet()));
        assertEquals(4, aplicaciones.size());
        assertEquals(2, alertas.size());
        assertEquals(6, opcionesTurnos.size());

        Map<EstadoTurno, Long> estados = opcionesTurnos.stream()
                .map(Opcion::valor)
                .collect(Collectors.groupingBy(Turno::getEstado,
                        () -> new EnumMap<>(EstadoTurno.class), Collectors.counting()));
        assertEquals(2L, estados.get(EstadoTurno.PENDIENTE));
        assertEquals(3L, estados.get(EstadoTurno.CONFIRMADO));
        assertEquals(0L, estados.getOrDefault(EstadoTurno.ATENDIDO, 0L));
        assertEquals(1L, estados.get(EstadoTurno.CANCELADO));

        Map<String, String> propietariosPorFicha = clientes.stream()
                .flatMap(cliente -> cliente.getMascotas().stream()
                        .map(mascota -> Map.entry(
                                mascota.getNumeroFicha(), cliente.getDni())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        Set<String> matriculasVeterinarias = veterinarios.stream()
                .map(opcion -> opcion.valor().getMatricula())
                .collect(Collectors.toSet());
        assertTrue(opcionesTurnos.stream().map(Opcion::valor).allMatch(turno -> {
            String ficha = turno.getMascota().getNumeroFicha();
            boolean requiereVeterinario = turno.getDetalles().stream()
                    .anyMatch(detalle -> detalle.getServicio().requiereVeterinario());
            return propietariosPorFicha.containsKey(ficha)
                    && propietariosPorFicha.get(ficha)
                            .equals(turno.getMascota().getCliente().getDni())
                    && turno.getVeterinario().isPresent() == requiereVeterinario;
        }));
        assertTrue(aplicaciones.stream().allMatch(aplicacion ->
                propietariosPorFicha.containsKey(
                        aplicacion.getMascota().getNumeroFicha())
                        && propietariosPorFicha.get(
                                aplicacion.getMascota().getNumeroFicha())
                                .equals(aplicacion.getMascota().getCliente().getDni())
                        && matriculasVeterinarias.contains(
                                aplicacion.getVeterinario().getMatricula())));
        assertTrue(opcionesTurnos.stream().map(Opcion::valor)
                .flatMap(turno -> turno.getDetalles().stream())
                .map(detalle -> detalle.getServicio().getClass())
                .collect(Collectors.toSet()).containsAll(Set.of(
                        ConsultaMedica.class, Vacunacion.class,
                        Guarderia.class, Peluqueria.class)));
        assertTrue(opcionesTurnos.stream().map(Opcion::valor)
                .anyMatch(turno -> turno.getDetalles().size() > 1));
    }
}
