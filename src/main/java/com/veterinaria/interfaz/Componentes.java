package com.veterinaria.interfaz;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public final class Componentes {
    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm");
    private Componentes() { }

    public static Label etiqueta(String texto, String estilo) {
        Label label = new Label(texto);
        label.getStyleClass().add(estilo);
        label.setWrapText(true);
        return label;
    }

    public static VBox pagina(String titulo, String descripcion, Node... nodos) {
        VBox caja = new VBox(18, etiqueta(titulo, "page-title"), etiqueta(descripcion, "muted"));
        caja.getChildren().addAll(nodos);
        caja.getStyleClass().add("page");
        return caja;
    }

    public static VBox tarjeta(Node... nodos) {
        VBox caja = new VBox(14, nodos);
        caja.getStyleClass().add("card");
        return caja;
    }

    public static HBox fila(Node... nodos) {
        HBox fila = new HBox(12, nodos);
        fila.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return fila;
    }

    public static Button boton(String texto, String id, Runnable accion) {
        Button boton = new Button(texto);
        boton.setId(id);
        boton.setOnAction(e -> accion.run());
        return boton;
    }

    public static Button primario(String texto, String id, Runnable accion) {
        Button boton = boton(texto, id, accion);
        boton.getStyleClass().add("primary");
        return boton;
    }

    public static <T> TableView<T> tabla(String id) {
        TableView<T> tabla = new TableView<>();
        tabla.setId(id);
        tabla.setPlaceholder(etiqueta("No hay registros para mostrar.", "muted"));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setPrefHeight(350);
        tabla.setMinHeight(180);
        return tabla;
    }

    public static <T> TableColumn<T, String> columna(String nombre, Function<T, String> valor) {
        TableColumn<T, String> columna = new TableColumn<>(nombre);
        columna.setCellValueFactory(c -> new ReadOnlyStringWrapper(valor.apply(c.getValue())));
        columna.setMinWidth(85);
        columna.setPrefWidth(150);
        return columna;
    }

    public static <T> void mostrarFiltrados(TableView<T> tabla,
            javafx.collections.transformation.FilteredList<T> filtrados) {
        javafx.collections.transformation.SortedList<T> ordenados =
                new javafx.collections.transformation.SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
    }

    public static <T> ComboBox<T> combo(String id, java.util.Collection<T> opciones) {
        ComboBox<T> combo = new ComboBox<>(FXCollections.observableArrayList(opciones));
        combo.setId(id);
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setPromptText("Seleccionar…");
        return combo;
    }

    public static <T> T requerido(ComboBox<T> combo, String nombre) {
        if (combo.getValue() == null) throw new DatosInvalidosException("Seleccioná " + nombre + ".");
        return combo.getValue();
    }

    public static TextField texto(String id, String valor) {
        TextField campo = new TextField(valor == null ? "" : valor);
        campo.setId(id);
        return campo;
    }

    public static LocalDate leerFecha(DatePicker campo) {
        try {
            LocalDate fecha = campo.getConverter().fromString(campo.getEditor().getText());
            if (fecha == null) throw new DatosInvalidosException("Indicá una fecha válida.");
            return fecha;
        } catch (DateTimeParseException e) {
            throw new DatosInvalidosException("La fecha no es válida. Usá día/mes/año.");
        }
    }

    public static String dinero(java.math.BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR")).format(valor);
    }

    public static String normalizar(String texto) {
        return java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    public static String mensajeError(Throwable error) {
        if (error instanceof PersistenceException) {
            return "No se pudo guardar o consultar la información. Revisá los datos "
                    + "y comprobá que otra instancia no esté usando la base de datos.";
        }
        String mensaje = error.getMessage();
        return mensaje == null || mensaje.isBlank()
                ? "No se pudo completar la operación. Intentá nuevamente." : mensaje;
    }

    public static ScrollPane desplazable(Node contenido) {
        ScrollPane scroll = new ScrollPane(contenido);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return scroll;
    }

    public static class Formulario {
        private final Dialog<Void> dialogo = new Dialog<>();
        private final GridPane campos = new GridPane();
        private final Label error = etiqueta("", "error-message");
        private int fila;
        private final Button guardar;

        public Formulario(PrincipalController principal, String titulo, String descripcion) {
            dialogo.initOwner(principal.ventana());
            dialogo.setTitle(titulo);
            dialogo.setResizable(true);
            dialogo.getDialogPane().getStylesheets().add(
                    Componentes.class.getResource("veterinaria.css").toExternalForm());
            ButtonType aceptar = new ButtonType("Guardar", ButtonBar.ButtonData.OK_DONE);
            dialogo.getDialogPane().getButtonTypes().addAll(aceptar, ButtonType.CANCEL);
            guardar = (Button) dialogo.getDialogPane().lookupButton(aceptar);
            guardar.setId("guardar-formulario");
            guardar.getStyleClass().add("primary");
            Button cancelar = (Button) dialogo.getDialogPane().lookupButton(ButtonType.CANCEL);
            cancelar.setText("Cancelar");
            campos.setHgap(18);
            campos.setVgap(14);
            ColumnConstraints etiqueta = new ColumnConstraints(150);
            ColumnConstraints control = new ColumnConstraints();
            control.setHgrow(Priority.ALWAYS);
            campos.getColumnConstraints().addAll(etiqueta, control);
            VBox contenido = new VBox(18, etiqueta(descripcion, "muted"), campos, error);
            contenido.setPadding(new Insets(22));
            ScrollPane scroll = desplazable(contenido);
            scroll.setPrefViewportWidth(660);
            scroll.setPrefViewportHeight(480);
            dialogo.getDialogPane().setContent(scroll);
            dialogo.setOnCloseRequest(evento -> {
                if (principal.estaOcupado()) evento.consume();
            });
        }

        public void campo(String nombre, Node control) {
            campos.add(etiqueta(nombre, "field-label"), 0, fila);
            campos.add(control, 1, fila++);
            GridPane.setHgrow(control, Priority.ALWAYS);
            if (control instanceof Region region) region.setMaxWidth(Double.MAX_VALUE);
        }

        public void bloque(Node control) {
            campos.add(control, 0, fila++, 2, 1);
            GridPane.setHgrow(control, Priority.ALWAYS);
        }

        public void alGuardar(Runnable accion) {
            guardar.addEventFilter(javafx.event.ActionEvent.ACTION, evento -> {
                evento.consume();
                error.setText("");
                try { accion.run(); }
                catch (RuntimeException e) { error.setText(mensajeError(e)); }
            });
        }

        public <T> void ejecutar(PrincipalController principal, java.util.concurrent.Callable<T> operacion,
                                String mensaje) {
            dialogo.getDialogPane().setDisable(true);
            principal.ejecutar(operacion, resultado -> {
                dialogo.getDialogPane().setDisable(false);
                dialogo.close();
                principal.recargar(mensaje);
            }, fallo -> {
                dialogo.getDialogPane().setDisable(false);
                error.setText(mensajeError(fallo));
            });
        }

        public void mostrar() { dialogo.show(); }
    }
}
