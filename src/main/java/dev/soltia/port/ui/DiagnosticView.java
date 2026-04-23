package dev.soltia.port.ui;

import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacySpriteSheet;
import dev.soltia.port.resources.LegacyTextTable;
import java.io.ByteArrayInputStream;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

public final class DiagnosticView extends StackPane {
    public static final double VIRTUAL_WIDTH = 240;
    public static final double VIRTUAL_HEIGHT = 320;

    private final Canvas canvas = new Canvas(VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

    public DiagnosticView(LegacyResourceRoot resourceRoot) {
        Group viewport = new Group(canvas);
        viewport.scaleXProperty().bind(Bindings.min(widthProperty().divide(VIRTUAL_WIDTH), heightProperty().divide(VIRTUAL_HEIGHT)));
        viewport.scaleYProperty().bind(viewport.scaleXProperty());

        setAlignment(Pos.CENTER);
        setStyle("-fx-background-color: linear-gradient(to bottom, #10151f, #06080d);");
        getChildren().add(viewport);

        render(resourceRoot);
    }

    private void render(LegacyResourceRoot resourceRoot) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#0f1420"));
        gc.fillRect(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);

        gc.setFill(Color.web("#20314d"));
        gc.fillRoundRect(8, 8, VIRTUAL_WIDTH - 16, VIRTUAL_HEIGHT - 16, 14, 14);

        gc.setFill(Color.web("#f7f3e8"));
        gc.setFont(Font.font("Menlo", 10));
        gc.fillText("Heroes Lore: JavaFX port bootstrap", 16, 28);

        try {
            LegacySpriteSheet titleSheet = LegacySpriteSheet.load(resourceRoot, "img/title1");
            LegacyTextTable blackMenu = LegacyTextTable.load(resourceRoot, "sgui/blak");

            Image titleImage = new Image(new ByteArrayInputStream(titleSheet.readFramePng(0)));
            gc.drawImage(titleImage, 16, 44);

            gc.setFill(Color.web("#ffd166"));
            gc.fillText("Preview", 16, 148);

            gc.setFill(Color.web("#dce8ff"));
            gc.fillText("resource root: " + resourceRoot.rootPath().getFileName(), 16, 166);
            gc.fillText("title1 frames: " + titleSheet.frameCount(), 16, 182);
            gc.fillText("source packs : " + titleSheet.sourceFileCount(), 16, 198);
            gc.fillText("blak.tdf ids : " + blackMenu.size(), 16, 214);
            gc.fillText("viewport     : 240x320", 16, 230);

            gc.setStroke(Color.web("#6fb1ff"));
            gc.strokeRoundRect(12, 12, VIRTUAL_WIDTH - 24, VIRTUAL_HEIGHT - 24, 12, 12);
        } catch (Exception exception) {
            gc.setFill(Color.web("#ff8a8a"));
            gc.fillText("Failed to load legacy assets", 16, 64);
            gc.fillText(exception.getClass().getSimpleName(), 16, 82);
            gc.fillText(exception.getMessage() == null ? "<no message>" : exception.getMessage(), 16, 100);
        }
    }
}
