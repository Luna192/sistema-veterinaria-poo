package com.veterinaria.interfaz;

import com.veterinaria.modelo.excepciones.DatosInvalidosException;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.control.SpinnerValueFactory.IntegerSpinnerValueFactory;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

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
        VBox caja = new VBox(16, etiqueta(titulo, "page-title"), etiqueta(descripcion, "muted"));
        caja.getChildren().addAll(nodos);
        caja.getStyleClass().add("page");
        return caja;
    }

    public static VBox tarjeta(Node... nodos) {
        VBox caja = new VBox(16, nodos);
        caja.getStyleClass().add("card");
        return caja;
    }

    public static HBox fila(Node... nodos) {
        HBox fila = new HBox(12, nodos);
        fila.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return fila;
    }

    public static FlowPane filaFlexible(Node... nodos) {
        FlowPane fila = new FlowPane(12, 12, nodos);
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.setMaxWidth(Double.MAX_VALUE);
        fila.getStyleClass().add("flexible-row");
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

    public static void permitirEdicionEntera(Spinner<Integer> spinner) {
        Objects.requireNonNull(spinner, "El selector numérico es obligatorio.");
        if (!(spinner.getValueFactory() instanceof IntegerSpinnerValueFactory rango)) {
            throw new IllegalArgumentException(
                    "El selector debe utilizar un rango entero.");
        }

        SpinnerValueFactory<Integer> fabrica = spinner.getValueFactory();
        StringConverter<Integer> conversorOriginal = fabrica.getConverter();
        fabrica.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer valor) {
                return conversorOriginal == null
                        ? String.valueOf(valor) : conversorOriginal.toString(valor);
            }

            @Override
            public Integer fromString(String texto) {
                if (texto == null || texto.isBlank()) return valorActual(rango);
                try {
                    int valor = Integer.parseInt(texto.strip());
                    return Math.max(rango.getMin(), Math.min(rango.getMax(), valor));
                } catch (NumberFormatException e) {
                    return valorActual(rango);
                }
            }
        });

        spinner.setEditable(true);
        int maximoDigitos = Long.toString(Math.max(
                Math.abs((long) rango.getMin()),
                Math.abs((long) rango.getMax()))).length();
        TextField editor = spinner.getEditor();
        editor.setTextFormatter(new TextFormatter<String>(cambio -> {
            String texto = cambio.getControlNewText();
            return texto.length() <= maximoDigitos && texto.matches("\\d*")
                    ? cambio : null;
        }));
        editor.addEventHandler(ActionEvent.ACTION, evento -> spinner.commitValue());
        editor.focusedProperty().addListener((observable, anterior, enfocado) -> {
            if (!enfocado) spinner.commitValue();
        });
    }

    private static int valorActual(IntegerSpinnerValueFactory rango) {
        Integer actual = rango.getValue();
        return actual == null ? rango.getMin() : actual;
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
        private final VBox contenido;
        private final ScrollPane desplazamiento;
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
            campos.setHgap(16);
            campos.setVgap(12);
            ColumnConstraints etiqueta = new ColumnConstraints();
            etiqueta.setMinWidth(108);
            etiqueta.setPercentWidth(30);
            ColumnConstraints control = new ColumnConstraints();
            control.setPercentWidth(70);
            control.setHgrow(Priority.ALWAYS);
            campos.getColumnConstraints().addAll(etiqueta, control);
            contenido = new VBox(16, etiqueta(descripcion, "muted"), campos, error);
            contenido.setPadding(new Insets(24));
            desplazamiento = desplazable(contenido);
            desplazamiento.addEventFilter(ScrollEvent.SCROLL, evento -> {
                if (evento.getDeltaY() == 0 || desplazamientoInterno(evento.getTarget())) return;
                double recorrido = contenido.getBoundsInLocal().getHeight()
                        - desplazamiento.getViewportBounds().getHeight();
                if (recorrido <= 0) return;
                double siguiente = desplazamiento.getVvalue() - evento.getDeltaY() / recorrido;
                desplazamiento.setVvalue(Math.max(desplazamiento.getVmin(),
                        Math.min(desplazamiento.getVmax(), siguiente)));
                evento.consume();
            });
            dialogo.getDialogPane().setContent(desplazamiento);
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
                desplazamiento.setVvalue(0);
                try { accion.run(); }
                catch (RuntimeException e) { mostrarError(e); }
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
                mostrarError(fallo);
            });
        }

        private void mostrarError(Throwable fallo) {
            error.setText(mensajeError(fallo));
            Platform.runLater(() -> desplazamiento.setVvalue(1));
        }

        private boolean desplazamientoInterno(Object objetivo) {
            if (!(objetivo instanceof Node nodo)) return false;
            for (Node actual = nodo; actual != null && actual != desplazamiento;
                    actual = actual.getParent()) {
                if (actual instanceof ScrollPane || actual instanceof ListView<?>
                        || actual instanceof TextArea) return true;
            }
            return false;
        }

        public void mostrar() {
            Window propietario = dialogo.getOwner();
            Rectangle2D pantalla = propietario == null
                    ? Screen.getPrimary().getVisualBounds()
                    : Screen.getScreensForRectangle(propietario.getX(), propietario.getY(),
                            propietario.getWidth(), propietario.getHeight()).stream()
                            .findFirst().orElse(Screen.getPrimary()).getVisualBounds();
            double anchoDialogo = Math.min(760, pantalla.getWidth() - 48);
            double altoDialogo = Math.min(820, pantalla.getHeight() - 48);
            double anchoContenido = anchoDialogo - 64;
            double altoMaximoContenido = Math.max(160, altoDialogo - 112);
            desplazamiento.setPrefViewportWidth(anchoContenido);
            desplazamiento.setPrefViewportHeight(Math.min(480, altoMaximoContenido));
            DialogPane panel = dialogo.getDialogPane();
            panel.setMaxSize(anchoDialogo, altoDialogo);
            dialogo.setOnShown(evento -> Platform.runLater(() -> {
                if (!dialogo.isShowing()) return;
                panel.applyCss();
                panel.layout();
                contenido.applyCss();
                contenido.layout();
                double altoContenido = Math.max(120, contenido.prefHeight(anchoContenido));
                desplazamiento.setPrefViewportHeight(
                        Math.min(altoContenido, altoMaximoContenido));
                panel.applyCss();
                panel.layout();
                if (panel.getScene() != null
                        && panel.getScene().getWindow() instanceof Stage ventana) {
                    ventana.sizeToScene();
                }
            }));
            dialogo.show();
        }
    }
}
