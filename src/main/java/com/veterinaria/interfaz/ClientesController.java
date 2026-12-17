package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.Opcion;
import com.veterinaria.modelo.*;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
import static com.veterinaria.interfaz.Componentes.*;

public final class ClientesController {
    private final PrincipalController principal;

    public ClientesController(PrincipalController principal) {
        this.principal = principal;
    }

    public Node vista() {
        List<Cliente> registrosClientes = principal.datos().clientes();
        List<FichaMascota> registrosMascotas = principal.datos().mascotas();

        TableView<FichaMascota> mascotas = tabla("tabla-mascotas");
        mascotas.getColumns().add(columnaConAncho(
                "Paciente", f -> f.mascota().getNombre(), 130));
        mascotas.getColumns().add(columnaConAncho(
                "Especie", f -> f.mascota().getEspecie().toString(), 100));
        mascotas.getColumns().add(columnaConAncho(
                "Raza", f -> f.mascota().getRaza().orElse("—"), 120));
        mascotas.getColumns().add(columnaConAncho(
                "Edad", f -> edad(f.mascota().getFechaNacimiento()), 100));
        mascotas.getColumns().add(columnaConAncho(
                "N.º ficha", f -> f.mascota().getNumeroFicha(), 110));
        mascotas.getColumns().add(columnaConAncho(
                "Propietario", FichaMascota::propietario, 180));
        TableColumn<FichaMascota, String> estadoMascota =
                columnaConAncho("Estado",
                        f -> f.mascota().estaActiva() ? "Activa" : "Inactiva", 100);
        estadoMascota.setCellFactory(columna -> new TableCell<>() {
            private final Label insignia = new Label();

            {
                insignia.getStyleClass().add("client-status-badge");
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(String valor, boolean vacia) {
                super.updateItem(valor, vacia);
                if (vacia || valor == null) {
                    setGraphic(null);
                    return;
                }
                insignia.setText(valor);
                insignia.getStyleClass().removeAll(
                        "client-status-active", "client-status-inactive");
                insignia.getStyleClass().add(valor.equals("Activa")
                        ? "client-status-active" : "client-status-inactive");
                setGraphic(insignia);
            }
        });
        mascotas.getColumns().add(estadoMascota);
        TableColumn<FichaMascota, FichaMascota> accionesMascota =
                new TableColumn<>("Acciones");
        accionesMascota.setCellValueFactory(c ->
                new SimpleObjectProperty<>(c.getValue()));
        accionesMascota.setMinWidth(132);
        accionesMascota.setPrefWidth(140);
        accionesMascota.setSortable(false);
        accionesMascota.setCellFactory(columna -> new TableCell<>() {
            private final Button ver = botonIcono("ver-detalles-mascota",
                    "Ver detalles", "M2 12C4.2 7.8 7.5 5.5 12 5.5S19.8 7.8 22 12c-2.2 4.2-5.5 6.5-10 6.5S4.2 16.2 2 12Z M12 9A3 3 0 1 0 12 15A3 3 0 1 0 12 9Z",
                    false, () -> ejecutarEnFila(ClientesController.this::mostrarDetalle));
            private final Button editar = botonIcono("editar-mascota",
                    "Editar mascota", "M4 16.5V20h3.5L19.8 7.7l-3.5-3.5L4 16.5Z M14.8 5.7l3.5 3.5",
                    false, () -> ejecutarEnFila(ClientesController.this::formularioMascota));
            private final Button desactivar = botonIcono("desactivar-mascota",
                    "Dar de baja", "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18Z M5.6 5.6l12.8 12.8",
                    true, () -> ejecutarEnFila(ClientesController.this::desactivar));
            private final HBox acciones = new HBox(5, ver, editar, desactivar);

            {
                acciones.setAlignment(Pos.CENTER_LEFT);
            }

            private void ejecutarEnFila(Consumer<FichaMascota> accion) {
                TableRow<FichaMascota> fila = getTableRow();
                if (fila != null && fila.getItem() != null) accion.accept(fila.getItem());
            }

            @Override
            protected void updateItem(FichaMascota ficha, boolean vacia) {
                super.updateItem(ficha, vacia);
                if (vacia || ficha == null) {
                    setGraphic(null);
                    return;
                }
                boolean activa = ficha.mascota().estaActiva();
                editar.setDisable(!activa);
                desactivar.setDisable(!activa);
                ver.setAccessibleText("Ver detalles de " + ficha.mascota().getNombre());
                editar.setAccessibleText("Editar " + ficha.mascota().getNombre());
                desactivar.setAccessibleText("Dar de baja a " + ficha.mascota().getNombre());
                setGraphic(acciones);
            }
        });
        mascotas.getColumns().add(accionesMascota);
        mascotas.setPrefHeight(390);

        TextField buscarMascotas = texto("buscar-mascotas", "");
        buscarMascotas.setPromptText("Buscar por mascota, ficha, raza o propietario…");
        buscarMascotas.setPrefWidth(300);
        buscarMascotas.setMaxWidth(360);
        ComboBox<String> estado = combo(
                "estado-mascotas", List.of("Todas", "Activas", "Inactivas"));
        estado.setValue("Todas");
        estado.setPrefWidth(155);

        FilteredList<FichaMascota> mascotasFiltradas = new FilteredList<>(
                FXCollections.observableArrayList(registrosMascotas));
        mostrarFiltrados(mascotas, mascotasFiltradas);
        VBox vacioMascotas = placeholder(
                "Todavía no hay mascotas registradas.",
                "Registrá un cliente para empezar a crear fichas.");
        mascotas.setPlaceholder(vacioMascotas);

        SimpleObjectProperty<Long> clienteFiltrado = new SimpleObjectProperty<>();
        Label textoFiltroCliente = etiqueta("", "client-filter-label");
        Button limpiarFiltroCliente = boton(
                "Mostrar todas", "limpiar-filtro-propietario", () -> clienteFiltrado.set(null));
        limpiarFiltroCliente.setVisible(false);
        limpiarFiltroCliente.setManaged(false);

        Runnable actualizarVacioMascotas = () -> {
            if (!mascotasFiltradas.isEmpty()) return;
            if (registrosMascotas.isEmpty()) {
                vacioMascotas.getChildren().setAll(
                        etiqueta("Todavía no hay mascotas registradas.", "client-empty-title"),
                        etiqueta("Registrá un cliente para empezar a crear fichas.", "muted"));
            } else if (clienteFiltrado.get() != null) {
                vacioMascotas.getChildren().setAll(
                        etiqueta("Este cliente todavía no tiene mascotas.", "client-empty-title"),
                        etiqueta("Podés agregar una ficha desde la pestaña Clientes.", "muted"));
            } else if (!buscarMascotas.getText().isBlank()
                    || !"Todas".equals(estado.getValue())) {
                vacioMascotas.getChildren().setAll(
                        etiqueta("No hay mascotas que coincidan.", "client-empty-title"),
                        etiqueta("Probá con otro texto o estado.", "muted"));
            }
        };
        Runnable filtrarMascotas = () -> {
            String consulta = normalizar(buscarMascotas.getText());
            String estadoElegido = estado.getValue();
            Long idCliente = clienteFiltrado.get();
            mascotasFiltradas.setPredicate(ficha -> {
                Mascota mascota = ficha.mascota();
                boolean coincideTexto = normalizar(mascota.getNombre() + " "
                        + mascota.getNumeroFicha() + " "
                        + mascota.getEspecie() + " "
                        + mascota.getRaza().orElse("") + " "
                        + ficha.propietario()).contains(consulta);
                boolean coincideCliente = idCliente == null
                        || Objects.equals(idCliente, ficha.clienteId());
                boolean coincideEstado = switch (estadoElegido == null ? "Todas" : estadoElegido) {
                    case "Activas" -> mascota.estaActiva();
                    case "Inactivas" -> !mascota.estaActiva();
                    default -> true;
                };
                return coincideTexto && coincideCliente && coincideEstado;
            });
            actualizarVacioMascotas.run();
        };
        buscarMascotas.textProperty().addListener((o, anterior, nuevo) -> filtrarMascotas.run());
        estado.valueProperty().addListener((o, anterior, nuevo) -> filtrarMascotas.run());
        clienteFiltrado.addListener((o, anterior, nuevo) -> {
            boolean activo = nuevo != null;
            limpiarFiltroCliente.setVisible(activo);
            limpiarFiltroCliente.setManaged(activo);
            if (!activo) textoFiltroCliente.setText("");
            filtrarMascotas.run();
        });

        TableView<Cliente> clientes = tabla("tabla-clientes");
        clientes.getColumns().add(columnaConAncho(
                "Cliente", c -> c.getApellido() + ", " + c.getNombre(), 170));
        clientes.getColumns().add(columnaConAncho("DNI", Cliente::getDni, 100));
        clientes.getColumns().add(columnaConAncho(
                "Teléfono", c -> c.getTelefono().orElse("—"), 140));
        clientes.getColumns().add(columnaConAncho(
                "Correo electrónico", c -> c.getEmail().orElse("—"), 190));
        clientes.getColumns().add(columnaConAncho("Mascotas asociadas", c ->
                c.getMascotas().isEmpty() ? "Sin mascotas"
                        : c.getMascotas().stream()
                                .map(m -> m.getNombre() + " (" + m.getNumeroFicha() + ")")
                                .collect(java.util.stream.Collectors.joining(" · ")), 250));
        clientes.setPrefHeight(390);

        TextField buscarCliente = texto("buscar-clientes", "");
        buscarCliente.setPromptText("Buscar por nombre, DNI, teléfono, correo o mascota…");
        HBox.setHgrow(buscarCliente, Priority.ALWAYS);
        FilteredList<Cliente> clientesFiltrados = new FilteredList<>(
                FXCollections.observableArrayList(registrosClientes));
        mostrarFiltrados(clientes, clientesFiltrados);
        VBox vacioClientes = placeholder(
                "Todavía no hay clientes registrados.",
                "Usá «Registrar cliente» para agregar el primer propietario.");
        clientes.setPlaceholder(vacioClientes);
        Runnable actualizarVacioClientes = () -> {
            if (!clientesFiltrados.isEmpty()) return;
            if (registrosClientes.isEmpty()) {
                vacioClientes.getChildren().setAll(
                        etiqueta("Todavía no hay clientes registrados.", "client-empty-title"),
                        etiqueta("Usá «Registrar cliente» para agregar el primer propietario.", "muted"));
            } else {
                vacioClientes.getChildren().setAll(
                        etiqueta("No hay clientes que coincidan.", "client-empty-title"),
                        etiqueta("Probá con otro nombre, documento o dato de contacto.", "muted"));
            }
        };
        Runnable filtrarClientes = () -> {
            String consulta = normalizar(buscarCliente.getText());
            clientesFiltrados.setPredicate(cliente -> {
                String mascotasCliente = cliente.getMascotas().stream()
                        .map(m -> m.getNombre() + " " + m.getNumeroFicha())
                        .collect(java.util.stream.Collectors.joining(" "));
                String texto = cliente.getNombre() + " " + cliente.getApellido() + " "
                        + cliente.getDni() + " " + cliente.getTelefono().orElse("") + " "
                        + cliente.getEmail().orElse("") + " " + mascotasCliente;
                return normalizar(texto).contains(consulta);
            });
            actualizarVacioClientes.run();
        };
        buscarCliente.textProperty().addListener((o, anterior, nuevo) -> filtrarClientes.run());

        Tab pestanaMascotas = new Tab("Mascotas", tarjeta(
                filaFlexible(buscarMascotas, estado),
                filaFlexible(textoFiltroCliente, limpiarFiltroCliente),
                mascotas));
        pestanaMascotas.setId("tab-mascotas");
        Tab pestanaClientes = new Tab("Clientes");
        pestanaClientes.setId("tab-clientes");
        TabPane pestanas = new TabPane(pestanaMascotas, pestanaClientes);
        pestanas.setId("clientes-pestanas");
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        TableColumn<Cliente, Cliente> accionesCliente = new TableColumn<>("Acciones");
        accionesCliente.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        accionesCliente.setMinWidth(132);
        accionesCliente.setPrefWidth(140);
        accionesCliente.setSortable(false);
        accionesCliente.setCellFactory(columna -> new TableCell<>() {
            private final Button editar = botonIcono("editar-cliente",
                    "Editar contacto", "M4 16.5V20h3.5L19.8 7.7l-3.5-3.5L4 16.5Z M14.8 5.7l3.5 3.5",
                    false, () -> ejecutarEnFila(ClientesController.this::formularioCliente));
            private final Button verMascotas = botonIcono("ver-mascotas-cliente",
                    "Ver mascotas", "M4 5h16v14H4z M8 9h8 M8 12h8 M8 15h5",
                    false, () -> ejecutarEnFila(cliente -> {
                        clienteFiltrado.set(cliente.getId());
                        textoFiltroCliente.setText("Mostrando mascotas de "
                                + cliente.getApellido() + ", " + cliente.getNombre());
                        buscarMascotas.clear();
                        pestanas.getSelectionModel().select(pestanaMascotas);
                        mascotas.getSelectionModel().clearSelection();
                        mascotas.getSelectionModel().selectFirst();
                    }));
            private final Button agregarMascota = botonIcono("nueva-mascota-cliente",
                    "Agregar mascota", "M4 5h14v14H4z M8 9h6 M8 13h5 M18 14v7 M14.5 17.5h7",
                    false, () -> ejecutarEnFila(cliente -> formularioMascota(null, cliente)));
            private final HBox acciones = new HBox(5, editar, verMascotas, agregarMascota);

            {
                acciones.setAlignment(Pos.CENTER_LEFT);
            }

            private void ejecutarEnFila(Consumer<Cliente> accion) {
                TableRow<Cliente> fila = getTableRow();
                if (fila != null && fila.getItem() != null) accion.accept(fila.getItem());
            }

            @Override
            protected void updateItem(Cliente cliente, boolean vacia) {
                super.updateItem(cliente, vacia);
                if (vacia || cliente == null) {
                    setGraphic(null);
                    return;
                }
                editar.setAccessibleText("Editar contacto de "
                        + cliente.getNombre() + " " + cliente.getApellido());
                verMascotas.setAccessibleText("Ver mascotas de "
                        + cliente.getNombre() + " " + cliente.getApellido());
                agregarMascota.setAccessibleText("Agregar mascota a "
                        + cliente.getNombre() + " " + cliente.getApellido());
                setGraphic(acciones);
            }
        });
        clientes.getColumns().add(accionesCliente);

        pestanaClientes.setContent(tarjeta(
                filaFlexible(buscarCliente),
                clientes));
        buscarCliente.setPrefWidth(340);
        buscarCliente.setMaxWidth(420);

        long mascotasActivas = registrosMascotas.stream()
                .filter(f -> f.mascota().estaActiva()).count();
        long mascotasInactivas = registrosMascotas.size() - mascotasActivas;
        TilePane resumen = new TilePane();
        resumen.setId("clientes-resumen");
        resumen.setHgap(12);
        resumen.setVgap(12);
        resumen.setPrefColumns(3);
        resumen.setTileAlignment(Pos.CENTER_LEFT);
        resumen.getStyleClass().add("clients-metrics");
        resumen.getChildren().setAll(
                indicador("Mascotas activas", mascotasActivas,
                        "Fichas disponibles para atención"),
                indicador("Clientes registrados", registrosClientes.size(),
                        "Propietarios en el sistema"),
                indicador("Mascotas inactivas", mascotasInactivas,
                        "Fichas conservadas en el historial"));

        return pagina("Clientes y mascotas",
                "Consultá fichas clínicas, propietarios asociados y estado de cada paciente.",
                filaFlexible(primario("Registrar cliente", "nuevo-cliente", this::nuevoCliente),
                        boton("Agregar mascota", "nueva-mascota", this::nuevaMascota)),
                resumen,
                pestanas);
    }

    public void nuevoCliente() {
        formularioCliente(null);
    }

    private void formularioCliente(Cliente cliente) {
        boolean edicion = cliente != null;
        Formulario formulario = new Formulario(principal,
                edicion ? "Editar contacto" : "Registrar cliente",
                edicion
                        ? "Actualizá el teléfono o el correo electrónico del cliente."
                        : "Nombre, apellido y DNI son obligatorios. Indicá al menos un teléfono o correo electrónico válido.");
        TextField nombre = texto("cliente-nombre", edicion ? cliente.getNombre() : "");
        TextField apellido = texto("cliente-apellido", edicion ? cliente.getApellido() : "");
        TextField dni = texto("cliente-dni", edicion ? cliente.getDni() : "");
        nombre.setPromptText("Nombre");
        apellido.setPromptText("Apellido");
        dni.setPromptText("Ej.: 30123456");
        nombre.setDisable(edicion);
        apellido.setDisable(edicion);
        dni.setDisable(edicion);
        TextField telefono = texto("cliente-telefono", edicion ? cliente.getTelefono().orElse("") : "");
        telefono.setPromptText("Ej.: 376 412-3456");
        TextField email = texto("cliente-email", edicion ? cliente.getEmail().orElse("") : "");
        email.setPromptText("nombre@ejemplo.com");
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
        nuevaMascota(null);
    }

    private void nuevaMascota(Cliente propietario) {
        if (principal.datos().clientes().isEmpty()) {
            principal.irClientes();
            principal.avisar("Registrá un cliente antes de agregar una mascota.");
            return;
        }
        formularioMascota(null, propietario);
    }

    private void formularioMascota(FichaMascota ficha) {
        formularioMascota(ficha, null);
    }

    private void formularioMascota(FichaMascota ficha, Cliente propietarioInicial) {
        boolean edicion = ficha != null;
        Mascota mascota = edicion ? ficha.mascota() : null;
        Formulario formulario = new Formulario(principal, edicion ? "Editar mascota" : "Registrar mascota",
                "La ficha es única. La raza es opcional y la fecha de nacimiento no puede ser futura.");
        List<Opcion<Cliente>> opciones = principal.datos().clientes().stream()
                .map(c -> new Opcion<>(c.getId(), c.getApellido() + ", " + c.getNombre()
                        + " · DNI " + c.getDni(), c)).toList();
        ComboBox<Opcion<Cliente>> propietario = combo("mascota-propietario", opciones);
        Long idPropietario = edicion ? ficha.clienteId()
                : propietarioInicial == null ? null : propietarioInicial.getId();
        if (idPropietario != null) {
            opciones.stream().filter(o -> o.id().equals(idPropietario)).findFirst()
                    .ifPresent(propietario.getSelectionModel()::select);
        }
        propietario.setDisable(edicion);
        TextField numeroFicha = texto("mascota-ficha", edicion ? mascota.getNumeroFicha() : "");
        numeroFicha.setPromptText("Ej.: HC-001");
        numeroFicha.setDisable(edicion);
        TextField nombre = texto("mascota-nombre", edicion ? mascota.getNombre() : "");
        nombre.setPromptText("Nombre de la mascota");
        ComboBox<Especie> especie = combo("mascota-especie", List.of(Especie.values()));
        especie.setValue(edicion ? mascota.getEspecie() : Especie.PERRO);
        TextField raza = texto("mascota-raza", edicion ? mascota.getRaza().orElse("") : "");
        raza.setPromptText("Ej.: Mestizo");
        DatePicker nacimiento = new DatePicker(edicion ? mascota.getFechaNacimiento() : null);
        nacimiento.setId("mascota-nacimiento");
        nacimiento.setPromptText("dd/mm/aaaa");
        nacimiento.setDayCellFactory(control -> new DateCell() {
            @Override
            public void updateItem(LocalDate fecha, boolean vacia) {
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
                principal.contexto().clientes().darDeBajaMascota(
                        ficha.clienteId(), ficha.mascota().getNumeroFicha());
                return null;
            }, "Mascota desactivada. Su historial sigue disponible.");
        }
    }

    private void mostrarDetalle(FichaMascota ficha) {
        Mascota mascota = ficha.mascota();
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(principal.ventana());
        dialogo.setTitle("Detalle de mascota");
        dialogo.setResizable(false);
        dialogo.getDialogPane().getStylesheets().add(
                ClientesController.class.getResource("veterinaria.css").toExternalForm());
        dialogo.getDialogPane().setId("detalle-mascota-dialog");

        Label nombre = etiqueta(mascota.getNombre(), "pet-detail-title");
        nombre.setId("detalle-mascota-nombre");
        Label subtitulo = etiqueta(mascota.getEspecie() + " · "
                + mascota.getRaza().orElse("Sin raza especificada"), "muted");
        VBox encabezado = new VBox(4, nombre, subtitulo);

        GridPane datos = new GridPane();
        datos.setHgap(20);
        datos.setVgap(16);
        datos.getStyleClass().add("pet-detail-data");
        agregarDato(datos, "N.º de ficha", mascota.getNumeroFicha(), 0, 0);
        agregarDato(datos, "Estado", mascota.estaActiva() ? "Activa" : "Inactiva", 1, 0);
        agregarDato(datos, "Especie", mascota.getEspecie().toString(), 0, 1);
        agregarDato(datos, "Raza", mascota.getRaza().orElse("—"), 1, 1);
        agregarDato(datos, "Fecha de nacimiento",
                mascota.getFechaNacimiento().format(FECHA), 0, 2);
        agregarDato(datos, "Edad", edad(mascota.getFechaNacimiento()), 1, 2);
        agregarDato(datos, "Propietario responsable", ficha.propietario(), 0, 3);
        GridPane.setColumnSpan(datos.getChildren().get(datos.getChildren().size() - 1), 2);

        VBox contenido = new VBox(18, encabezado, datos);
        contenido.setPrefWidth(470);
        contenido.setPadding(new javafx.geometry.Insets(8, 8, 4, 8));
        dialogo.getDialogPane().setContent(contenido);

        ButtonType cerrar = new ButtonType("Cerrar", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType historial = new ButtonType(
                "Ver historial médico", ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(cerrar, historial);
        Button botonCerrar = (Button) dialogo.getDialogPane().lookupButton(cerrar);
        botonCerrar.setId("cerrar-detalle-mascota");
        Button botonHistorial = (Button) dialogo.getDialogPane().lookupButton(historial);
        botonHistorial.setId("historial-mascota-detalle");
        botonHistorial.getStyleClass().add("primary");
        botonHistorial.addEventFilter(javafx.event.ActionEvent.ACTION, evento -> {
            evento.consume();
            dialogo.close();
            principal.abrirHistorial(ficha, false);
        });
        dialogo.show();
    }

    private static void agregarDato(
            GridPane grilla, String titulo, String valor, int columna, int fila) {
        Label etiquetaDato = etiqueta(titulo, "pet-detail-label");
        Label valorDato = etiqueta(valor, "pet-detail-value");
        VBox bloque = new VBox(4, etiquetaDato, valorDato);
        grilla.add(bloque, columna, fila);
        GridPane.setHgrow(bloque, Priority.ALWAYS);
    }

    private static Button botonIcono(
            String id, String tooltip, String forma, boolean destructivo, Runnable accion) {
        Button boton = boton("", id, accion);
        boton.setAccessibleText(tooltip);
        boton.setTooltip(new Tooltip(tooltip));
        boton.setFocusTraversable(true);
        boton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        boton.getStyleClass().add("table-action-button");
        if (destructivo) boton.getStyleClass().add("table-action-danger");
        SVGPath icono = new SVGPath();
        icono.setContent(forma);
        icono.setScaleX(0.72);
        icono.setScaleY(0.72);
        icono.getStyleClass().add("table-action-icon");
        boton.setGraphic(icono);
        return boton;
    }

    private static VBox placeholder(String titulo, String detalle) {
        VBox vacio = new VBox(4, etiqueta(titulo, "client-empty-title"),
                etiqueta(detalle, "muted"));
        vacio.setAlignment(Pos.CENTER);
        vacio.getStyleClass().add("client-empty-state");
        return vacio;
    }

    private static Node indicador(String titulo, long valor, String detalle) {
        VBox contenido = new VBox(5,
                etiqueta(titulo, "client-metric-label"),
                etiqueta(Long.toString(valor), "client-metric-value"),
                etiqueta(detalle, "client-metric-detail"));
        contenido.getStyleClass().add("client-metric");
        return contenido;
    }

    private static <T> TableColumn<T, String> columnaConAncho(
            String titulo, java.util.function.Function<T, String> valor, double ancho) {
        TableColumn<T, String> columna = columna(titulo, valor);
        columna.setPrefWidth(ancho);
        return columna;
    }

    private static String edad(LocalDate nacimiento) {
        Period edad = Period.between(nacimiento, LocalDate.now());
        return edad.getYears() > 0 ? edad.getYears() + " años"
                : edad.getMonths() > 0 ? edad.getMonths() + " meses" : "Recién nacida";
    }
}
