package de.sbarth.gordion;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class PolygonApplication extends Application {
    @Override
    public void start(final Stage primaryStage) throws Exception {
        final var fxmlLoader = new FXMLLoader(PolygonApplication.class.getResource("polygon-view.fxml"));
        final var scene = new Scene(fxmlLoader.load(), 2100, 1300);
        primaryStage.setTitle("Polygon Wallpaper Maker");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}
