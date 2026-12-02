package com.veterinaria.modelo;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "veterinarios")
public class Veterinario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String matricula;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellido;

    @ElementCollection
    @CollectionTable(
        name = "veterinario_especialidades",
        joinColumns = @JoinColumn(name = "veterinario_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "especialidad", nullable = false)
    private Set<Especialidad> especialidades = new LinkedHashSet<>();

    protected Veterinario() {
        // Constructor requerido por JPA.
    }

    public Veterinario(String matricula, String nombre, String apellido) {
        this.matricula = Validaciones.textoObligatorio(
            matricula, "La matrícula"
        );
        this.nombre = Validaciones.textoObligatorio(nombre, "El nombre");
        this.apellido = Validaciones.textoObligatorio(apellido, "El apellido");
    }

    public void agregarEspecialidad(Especialidad especialidad) {
        if (especialidad == null) {
            throw new IllegalArgumentException(
                "La especialidad es obligatoria."
            );
        }
        especialidades.add(especialidad);
    }

    public boolean tieneEspecialidad(Especialidad especialidad) {
        return especialidades.contains(especialidad);
    }

    public String getMatricula() {
        return matricula;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public Set<Especialidad> getEspecialidades() {
        return Set.copyOf(especialidades);
    }
}
