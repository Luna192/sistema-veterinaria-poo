package com.veterinaria.modelo;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Entity
@Table(name = "detalles_turno")
public class DetalleTurno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "servicio_id", nullable = false)
    private Servicio servicio;

    @Column(
            name = "precio_congelado",
            nullable = false,
            columnDefinition = "DECFLOAT")
    private BigDecimal precioCongelado;

    @Column(name = "duracion_minutos", nullable = false)
    private int duracionMinutos;

    @Lob
    @Column(nullable = false)
    private String observaciones = "";

    @Lob
    @Column(nullable = false)
    private String diagnostico = "";

    @Lob
    @Column(nullable = false)
    private String tratamiento = "";

    @OneToOne(
            fetch = FetchType.LAZY,
            cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinColumn(name = "aplicacion_vacuna_id", unique = true)
    private AplicacionVacuna aplicacionVacuna;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "turno_id", nullable = false)
    private Turno turno;

    protected DetalleTurno() {
        // Constructor requerido por JPA.
    }

    public DetalleTurno(Servicio servicio) {
        if (servicio == null) {
            throw new DatosInvalidosException(
                    "El servicio es obligatorio.");
        }

        this.servicio = servicio;
        this.precioCongelado = servicio.calcularImporte();
        this.duracionMinutos = servicio.getDuracionMinutos();
    }

    public DetalleTurno(Servicio servicio, int duracionMinutos) {
        if (servicio == null) {
            throw new DatosInvalidosException(
                    "El servicio es obligatorio.");
        }

        if (duracionMinutos <= 0) {
            throw new DatosInvalidosException(
                    "La duración debe ser mayor que cero.");
        }

        if (!(servicio instanceof Guarderia)) {
            throw new DatosInvalidosException(
                    "La duración personalizada solo está permitida para servicios de guardería.");
        }

        this.servicio = servicio;
        this.precioCongelado = servicio.calcularImporte();
        this.duracionMinutos = duracionMinutos;
    }

    public void registrarObservaciones(String observaciones) {
        this.observaciones = Validaciones.textoOpcional(observaciones);
    }

    public Servicio getServicio() {
        return servicio;
    }

    public BigDecimal getPrecioCongelado() {
        return precioCongelado;
    }

    public int getDuracionMinutos() {
        return duracionMinutos;
    }

    public Optional<String> getObservaciones() {
        return observaciones.isEmpty()
                ? Optional.empty()
                : Optional.of(observaciones);
    }

    public Optional<String> getDiagnostico() {
        return diagnostico.isEmpty()
                ? Optional.empty()
                : Optional.of(diagnostico);
    }

    public Optional<String> getTratamiento() {
        return tratamiento.isEmpty()
                ? Optional.empty()
                : Optional.of(tratamiento);
    }

    void registrarResultado(
            String diagnostico,
            String tratamiento) {

        this.diagnostico = Validaciones.textoObligatorio(
                diagnostico, "El diagnóstico");

        this.tratamiento = Validaciones.textoOpcional(tratamiento);
    }

    public Optional<AplicacionVacuna> getAplicacionVacuna() {
        return Optional.ofNullable(aplicacionVacuna);
    }

    void vincularAplicacionVacuna(AplicacionVacuna aplicacionVacuna) {
        if (aplicacionVacuna == null) {
            throw new DatosInvalidosException(
                    "La aplicación de vacuna es obligatoria.");
        }

        if (this.aplicacionVacuna != null) {
            throw new DatosInvalidosException(
                    "Ya existe una aplicación de vacuna vinculada a este detalle de turno.");
        }

        this.aplicacionVacuna = aplicacionVacuna;
    }

    void validarDisponibleParaAsignacion() {
        if (turno != null) {
            throw new DatosInvalidosException(
                    "El detalle ya pertenece a un turno.");
        }
    }

    void asignarTurno(Turno turno) {
        if (turno == null) {
            throw new DatosInvalidosException(
                    "El turno es obligatorio.");
        }

        validarDisponibleParaAsignacion();

        this.turno = turno;
    }

    public static DetalleTurno crearParaGuarderia(
            Guarderia guarderia,
            LocalDateTime ingreso,
            LocalDateTime salida) {

        if (ingreso == null || salida == null) {
            throw new DatosInvalidosException(
                    "El ingreso y la salida son obligatorios.");
        }

        if (!salida.isAfter(ingreso)) {
            throw new DatosInvalidosException(
                    "La salida debe ser posterior al ingreso.");
        }

        if (ingreso.getSecond() != 0
                || ingreso.getNano() != 0
                || salida.getSecond() != 0
                || salida.getNano() != 0) {
            throw new DatosInvalidosException(
                    "Los horarios deben indicarse con precisión de minutos.");
        }

        long minutos = Duration.between(ingreso, salida).toMinutes();

        if (minutos > Integer.MAX_VALUE) {
            throw new DatosInvalidosException(
                    "La duración de la estadía es demasiado grande.");
        }

        return new DetalleTurno(guarderia, (int) minutos);
    }
}