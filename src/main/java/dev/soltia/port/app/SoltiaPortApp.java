package dev.soltia.port.app;

import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.ui.TitleScreenView;
import java.nio.file.Path;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class SoltiaPortApp extends Application {
    @Override
    public void start(Stage stage) {
        Path workingDirectory = Path.of("").toAbsolutePath().normalize();
        LegacyResourceRoot resourceRoot = LegacyResourceRoot.discover(workingDirectory);

        TitleScreenView view = new TitleScreenView(resourceRoot);
        Scene scene = new Scene(view, 540, 720);

        stage.setTitle("Heroes Lore Wind Of Soltia - JavaFX Port");
        stage.setMinWidth(320);
        stage.setMinHeight(480);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
