package Cravenet;

import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

public class CravenetMain extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            AppConfig.get();
        } catch (AppConfig.ConfigException e) {
            System.err.println(e.getMessage());
            Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            alert.setHeaderText("Setup needed");
            alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE); // show the whole message
            alert.showAndWait();
            return;
        }

        // Launch the Login page
        Login login = new Login();
        login.start(primaryStage); // Start the login window
    }

    public static void main(String[] args) {
        launch(args); // Launch the JavaFX application
    }
}
