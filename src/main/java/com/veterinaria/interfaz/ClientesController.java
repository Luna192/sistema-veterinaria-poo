package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import static com.veterinaria.interfaz.Componentes.*;

public final class ClientesController {
    private final PrincipalController principal;
    public ClientesController(PrincipalController principal) { this.principal = principal; }

    public Node vista() {
        TableView<FichaMascota> mascotas = tabla("tabla-mascotas");
        mascotas.getColumns().add(columna("N.º ficha", f -> f.mascota().getNumeroFicha()));
        mascotas.getColumns().add(columna("Mascota", f -> f.mascota().getNombre()));
        mascotas.getColumns().add(columna("Especie", f -> f.mascota().getEspecie().toString()));
        mascotas.getColumns().add(columna("Raza", f -> f.mascota().getRaza().orElse("—")));
        mascotas.getColumns().add(columna("Edad", f -> edad(f.mascota().getFechaNacimiento())));
        mascotas.getColumns().add(columna("Propietario", FichaMascota::propietario));
        mascotas.getColumns().add(columna("Estado", f -> f.mascota().estaActiva() ? "Activa" : "Inactiva"));
        FilteredList<FichaMascota> filtradas = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().mascotas()));
        mostrarFiltrados(mascotas, filtradas);
        TextField buscar = texto("buscar-mascotas", "");
        buscar.setPromptText("Buscar por nombre, ficha, raza o propietario…");
        HBox.setHgrow(buscar, Priority.ALWAYS);
        ComboBox<String> estado = combo("estado-mascotas", List.of("Todas", "Activas", "Inactivas"));
        estado.setValue("Todas");
        Runnable filtrar = () -> filtradas.setPredicate(f -> {
            String consulta = normalizar(buscar.getText());
            boolean coincide = normalizar(f.toString() + " " + f.mascota().getRaza().orElse(""))
                    .contains(consulta);
            return coincide && (estado.getValue().equals("Todas")
                    || f.mascota().estaActiva() == estado.getValue().equals("Activas"));
        });
        buscar.textProperty().addListener((o, a, b) -> filtrar.run());
        estado.valueProperty().addListener((o, a, b) -> filtrar.run());
        Button editar = boton("Editar mascota", "editar-mascota", () -> formularioMascota(mascotas.getSelectionModel().getSelectedItem()));
        Button baja = boton("Desactivar", "desactivar-mascota", () -> desactivar(mascotas.getSelectionModel().getSelectedItem()));
        baja.getStyleClass().add("danger");
        Button historial = boton("Ver historial", "historial-mascota", () ->
                principal.abrirHistorial(mascotas.getSelectionModel().getSelectedItem(), false));
        editar.setDisable(true);
        baja.setDisable(true);
        historial.setDisable(true);
        mascotas.getSelectionModel().selectedItemProperty().addListener((o, a, f) -> {
            editar.setDisable(f == null || !f.mascota().estaActiva());
            baja.setDisable(f == null || !f.mascota().estaActiva());
            historial.setDisable(f == null);
        });

        TableView<Cliente> clientes = tabla("tabla-clientes");
        clientes.getColumns().add(columna("Nombre y apellido", c -> c.getNombre() + " " + c.getApellido()));
        clientes.getColumns().add(columna("DNI", Cliente::getDni));
        clientes.getColumns().add(columna("Teléfono", c -> c.getTelefono().orElse("—")));
        clientes.getColumns().add(columna("Correo electrónico", c -> c.getEmail().orElse("—")));
        clientes.getColumns().add(columna("Mascotas", c -> c.getMascotas().stream()
                .map(m -> m.getNombre() + " (" + m.getNumeroFicha() + ")")
                .collect(java.util.stream.Collectors.joining(", "))));
        TextField buscarCliente = texto("buscar-clientes", "");
        buscarCliente.setPromptText("Buscar por nombre, apellido o DNI…");
        FilteredList<Cliente> clientesFiltrados = new FilteredList<>(
                FXCollections.observableArrayList(principal.datos().clientes()));
        mostrarFiltrados(clientes, clientesFiltrados);
        buscarCliente.textProperty().addListener((o, a, b) -> clientesFiltrados.setPredicate(c ->
                normalizar(c.getNombre() + " " + c.getApellido() + " " + c.getDni()).contains(normalizar(b))));
        Button contacto = boton("Editar contacto", "editar-cliente", () -> formularioCliente(clientes.getSelectionModel().getSelectedItem()));
        contacto.disableProperty().bind(clientes.getSelectionModel().selectedItemProperty().isNull());
        TabPane pestanas = new TabPane(
                new Tab("Mascotas", tarjeta(fila(buscar, estado), mascotas, fila(editar, baja, historial))),
                new Tab("Clientes", tarjeta(buscarCliente, clientes, contacto)));
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return pagina("Clientes y mascotas", "Administrá propietarios y fichas. Las bajas conservan todos los antecedentes.",
                fila(primario("Registrar cliente", "nuevo-cliente", this::nuevoCliente),
                        boton("Agregar mascota", "nueva-mascota", this::nuevaMascota)), pestanas);
    }

    public void nuevoCliente() { formularioCliente(null); }

    private void formularioCliente(Cliente cliente) {
        boolean edicion = cliente != null;
        Formulario formulario = new Formulario(principal,
                edicion ? "Editar contacto" : "Registrar cliente",
                "Nombre, apellido y DNI son obligatorios. Indicá al menos un teléfono o correo electrónico válido.");
        TextField nombre = texto("cliente-nombre", edicion ? cliente.getNombre() : "");
        TextField apellido = texto("cliente-apellido", edicion ? cliente.getApellido() : "");
        TextField dni = texto("cliente-dni", edicion ? cliente.getDni() : "");
        nombre.setDisable(edicion);
        apellido.setDisable(edicion);
        dni.setDisable(edicion);
        TextField telefono = texto("cliente-telefono", edicion ? cliente.getTelefono().orElse("") : "");
        TextField email = texto("cliente-email", edicion ? cliente.getEmail().orElse("") : "");
        formulario.campo("Nombre *", nombre);
        formulario.campo("Apellido *", apellido);
        formulario.campo("DNI *", dni);
        formulario.campo("Teléfono", telefono);
        formulario.campo("Correo electrónico", email);
        formulario.alGuardar(() -> {
            String n = nombre.getText(), a = apellido.getText(), d = dni.getText();
            String t = telefono.getText(), e = email.getText();
            formulario.ejecutar(principal, () -> edicion
                    ? principal.contexto().clientes().actualizarContacto(cliente.getId(), t, e)
                    : principal.contexto().clientes().registrarCliente(n, a, d, t, e),
                    edicion ? "Contacto actualizado." : "Cliente registrado.");
        });
        formulario.mostrar();
    }

    public void nuevaMascota() {
        if (principal.datos().clientes().isEmpty()) {
            principal.irClientes();
            principal.avisar("Registrá un cliente antes de agregar una mascota.");
            return;
        }
        formularioMascota(null);
    }

    private void formularioMascota(FichaMascota ficha) {
        boolean edicion = ficha != null;
        Mascota mascota = edicion ? ficha.mascota() : null;
        Formulario formulario = new Formulario(principal, edicion ? "Editar mascota" : "Registrar mascota",
                "La ficha es única. La raza es opcional y la fecha de nacimiento no puede ser futura.");
        List<Opcion<Cliente>> opciones = principal.datos().clientes().stream()
                .map(c -> new Opcion<>(c.getId(), c.getApellido() + ", " + c.getNombre() + " · DNI " + c.getDni(), c)).toList();
        ComboBox<Opcion<Cliente>> propietario = combo("mascota-propietario", opciones);
        if (edicion) propietario.getSelectionModel().select(opciones.stream()
                .filter(o -> o.id().equals(ficha.clienteId())).findFirst().orElseThrow());
        propietario.setDisable(edicion);
        TextField numeroFicha = texto("mascota-ficha", edicion ? mascota.getNumeroFicha() : "");
        numeroFicha.setDisable(edicion);
        TextField nombre = texto("mascota-nombre", edicion ? mascota.getNombre() : "");
        ComboBox<Especie> especie = combo("mascota-especie", List.of(Especie.values()));
        especie.setValue(edicion ? mascota.getEspecie() : Especie.PERRO);
        TextField raza = texto("mascota-raza", edicion ? mascota.getRaza().orElse("") : "");
        DatePicker nacimiento = new DatePicker(edicion ? mascota.getFechaNacimiento() : null);
        nacimiento.setId("mascota-nacimiento");
        nacimiento.setDayCellFactory(control -> new DateCell() {
            @Override public void updateItem(LocalDate fecha, boolean vacia) {
                super.updateItem(fecha, vacia);
                setDisable(vacia || fecha.isAfter(LocalDate.now()));
            }
        });
        formulario.campo("Propietario *", propietario);
        formulario.campo("Número de ficha *", numeroFicha);
        formulario.campo("Nombre *", nombre);
        formulario.campo("Especie *", especie);
        formulario.campo("Raza", raza);
        formulario.campo("Nacimiento *", nacimiento);
        formulario.alGuardar(() -> {
            Opcion<Cliente> dueno = requerido(propietario, "el propietario");
            String f = numeroFicha.getText(), n = nombre.getText(), r = raza.getText();
            Especie e = requerido(especie, "la especie");
            LocalDate fecha = leerFecha(nacimiento);
            formulario.ejecutar(principal, () -> edicion
                    ? principal.contexto().clientes().editarMascota(dueno.id(), f, n, e, r, fecha)
                    : principal.contexto().clientes().registrarMascota(dueno.id(), f, n, e, r, fecha),
                    edicion ? "Mascota actualizada." : "Mascota registrada.");
        });
        formulario.mostrar();
    }

    private void desactivar(FichaMascota ficha) {
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION);
        confirmar.initOwner(principal.ventana());
        confirmar.setTitle("Desactivar mascota");
        confirmar.setHeaderText("¿Desactivar a " + ficha.mascota().getNombre() + "?");
        confirmar.setContentText("La ficha y los antecedentes se conservarán. La mascota dejará de estar disponible para nuevas atenciones y modificaciones.");
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            principal.modificar(() -> {
                principal.contexto().clientes().darDeBajaMascota(ficha.clienteId(), ficha.mascota().getNumeroFicha());
                return null;
            }, "Mascota desactivada. Su historial sigue disponible.");
        }
    }

    private static String edad(LocalDate nacimiento) {
        Period edad = Period.between(nacimiento, LocalDate.now());
        return edad.getYears() > 0 ? edad.getYears() + " años"
                : edad.getMonths() > 0 ? edad.getMonths() + " meses" : "Recién nacida";
    }
}
