package com.veterinaria.interfaz;

import com.veterinaria.aplicacion.ContextoAplicacion;
import java.util.Locale;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

public class VeterinariaApp extends Application {
    private ContextoInterfaz contexto;
    private PrincipalController controlador;
    private Exception errorInicio;

    @Override
    public void init() {
        Locale.setDefault(Locale.forLanguageTag("es-AR"));
        try {
            contexto = new ContextoInterfaz(
                    abrirContexto(System.getProperty("modo", "normal")));
        } catch (Exception e) {
            errorInicio = e;
        }
    }

    private static ContextoAplicacion abrirContexto(String modo) {
        return switch (modo) {
            case "normal" -> ContextoAplicacion.abrir();
            case "demo" -> ContextoAplicacion.abrirEntornoDesarrollo();
            default -> throw new IllegalArgumentException(
                    "Modo de ejecución desconocido: " + modo
                            + ". Usá «normal» o «demo».");
        };
    }

    @Override
    public void start(Stage ventana) throws Exception {
        if (errorInicio != null) {
            Alert alerta = new Alert(Alert.AlertType.ERROR);
            alerta.setTitle("No se pudo iniciar la veterinaria");
            alerta.setHeaderText("No se pudo abrir la base de datos");
            alerta.setContentText("Cerrá otras instancias de la aplicación y comprobá "
                    + "que la carpeta datos permita guardar archivos.\n\n"
                    + Componentes.mensajeError(errorInicio));
            alerta.showAndWait();
            if (contexto != null) contexto.close();
            javafx.application.Platform.exit();
            return;
        }
        FXMLLoader cargador = new FXMLLoader(getClass().getResource("principal.fxml"));
        Scene escena = new Scene(cargador.load(), 1280, 820);
        escena.getStylesheets().add(getClass().getResource("veterinaria.css").toExternalForm());
        controlador = cargador.getController();
        controlador.configurar(contexto);
        ventana.setTitle("VetManager · Gestión veterinaria");
        ventana.setMinWidth(1000);
        ventana.setMinHeight(680);
        ventana.setScene(escena);
        ventana.setOnCloseRequest(evento -> {
            if (controlador.estaOcupado()) {
                evento.consume();
                controlador.avisar("Esperá a que termine la operación antes de cerrar.");
            }
        });
        ventana.show();
    }

    @Override
    public void stop() {
        if (controlador != null) controlador.cerrar();
        else if (contexto != null) contexto.close();
    }
}
