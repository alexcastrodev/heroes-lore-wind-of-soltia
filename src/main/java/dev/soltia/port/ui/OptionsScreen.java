package dev.soltia.port.ui;

import dev.soltia.port.resources.LegacyLanguageCatalog;
import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacyTextTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;

public final class OptionsScreen {
    public enum Result {
        NONE,
        CLOSED
    }

    public static final class Settings {
        public boolean audioOn = true;
        public int gameSpeed = 1;
        public boolean textsFast;
        public boolean cameraFollow = true;
    }

    private static final String[] GAME_SPEEDS = {"Dev.", "Normal", "Rap.", "Rapido"};
    private static final String ON = "On";
    private static final String OFF = "Off";
    private static final String NORMAL = "Normal";
    private static final String FAST = "Rapido";

    private final BitmapFontRenderer titleFont;
    private final BitmapFontRenderer bodyFont;
    private final Settings settings;
    private final String[] labels = new String[4];
    private final String headerText;

    private int selectedIndex;
    private Result lastResult = Result.NONE;

    public OptionsScreen(
        LegacyResourceRoot root,
        BitmapFontRenderer titleFont,
        BitmapFontRenderer bodyFont,
        Settings settings
    ) throws Exception {
        this.titleFont = titleFont;
        this.bodyFont = bodyFont;
        this.settings = settings;

        LegacyTextTable commonUi = LegacyTextTable.load(root, "sgui/com");
        LegacyLanguageCatalog lang = LegacyLanguageCatalog.load(root, "lang.en-GB");

        labels[0] = lookup(commonUi, lang, 19, "Audio");
        labels[1] = lookup(commonUi, lang, 20, "Jogo");
        labels[2] = lookup(commonUi, lang, 21, "Textos");
        labels[3] = lookup(commonUi, lang, 22, "Camera");
        headerText = lookup(commonUi, lang, 17, "Opcoes");
    }

    public Settings settings() {
        return settings;
    }

    public Result lastResult() {
        return lastResult;
    }

    public void reset() {
        selectedIndex = 0;
        lastResult = Result.NONE;
    }

    public boolean handleKey(KeyEvent event) {
        KeyCode code = event.getCode();
        if (code == KeyCode.UP || code == KeyCode.W) {
            selectedIndex = Math.floorMod(selectedIndex - 1, labels.length);
            event.consume();
            return true;
        }
        if (code == KeyCode.DOWN || code == KeyCode.S) {
            selectedIndex = Math.floorMod(selectedIndex + 1, labels.length);
            event.consume();
            return true;
        }
        if (code == KeyCode.LEFT || code == KeyCode.A) {
            cycleValue(-1);
            event.consume();
            return true;
        }
        if (code == KeyCode.RIGHT || code == KeyCode.D || code == KeyCode.ENTER || code == KeyCode.SPACE) {
            cycleValue(1);
            event.consume();
            return true;
        }
        if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
            lastResult = Result.CLOSED;
            event.consume();
            return true;
        }
        return false;
    }

    private void cycleValue(int delta) {
        switch (selectedIndex) {
            case 0 -> settings.audioOn = !settings.audioOn;
            case 1 -> settings.gameSpeed = Math.floorMod(settings.gameSpeed + delta, GAME_SPEEDS.length);
            case 2 -> settings.textsFast = !settings.textsFast;
            case 3 -> settings.cameraFollow = !settings.cameraFollow;
            default -> {
            }
        }
    }

    public void render(GraphicsContext gc, double viewportWidth, double viewportHeight, double selectorPulse) {
        gc.setFill(Color.web("#3f1f3f"));
        gc.fillRect(0, 0, viewportWidth, viewportHeight);

        if (titleFont != null) {
            String header = bigLabel(headerText);
            double headerX = Math.round((viewportWidth - titleFont.measureText(header)) / 2.0);
            titleFont.drawText(gc, header, headerX, 22);
        }

        double panelX = 20;
        double panelY = 60;
        double panelWidth = viewportWidth - 40;
        double panelHeight = viewportHeight - 100;

        gc.setFill(Color.color(1.0, 0.94, 0.75, 0.95));
        gc.fillRoundRect(panelX, panelY, panelWidth, panelHeight, 10, 10);
        gc.setStroke(Color.web("#6a4a2a"));
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(panelX + 0.5, panelY + 0.5, panelWidth - 1, panelHeight - 1, 10, 10);

        double rowHeight = 22;
        double baseY = panelY + 18;
        for (int index = 0; index < labels.length; index++) {
            double rowY = baseY + (index * rowHeight);
            boolean selected = index == selectedIndex;
            if (selected) {
                double pulse = 0.5 + (Math.sin(selectorPulse) * 0.5);
                gc.setFill(Color.color(1.0, 0.85, 0.2, 0.3 + (pulse * 0.25)));
                gc.fillRoundRect(panelX + 6, rowY - 4, panelWidth - 12, 20, 6, 6);
            }

            String label = bigLabel(labels[index]);
            String value = valueFor(index);

            if (titleFont != null) {
                titleFont.drawText(gc, label, panelX + 14, rowY);
            }
            if (bodyFont != null) {
                double valueX = panelX + panelWidth - bodyFont.measureText(value) - 18;
                bodyFont.drawText(gc, value, valueX, rowY + 2);
                if (selected) {
                    bodyFont.drawText(gc, "<", panelX + panelWidth - bodyFont.measureText(value) - 30, rowY + 2);
                    bodyFont.drawText(gc, ">", panelX + panelWidth - 10, rowY + 2);
                }
            }
        }

        if (bodyFont != null) {
            List<String> hints = new ArrayList<>();
            hints.add("UP/DOWN muda opcao");
            hints.add("LEFT/RIGHT altera valor");
            hints.add("ESC salva e volta");
            double hintY = viewportHeight - 40;
            for (String hint : hints) {
                double hintX = Math.round((viewportWidth - bodyFont.measureText(hint)) / 2.0);
                bodyFont.drawText(gc, hint, hintX, hintY);
                hintY += bodyFont.lineAdvance();
            }
        }
    }

    private String valueFor(int index) {
        return switch (index) {
            case 0 -> settings.audioOn ? ON : OFF;
            case 1 -> GAME_SPEEDS[settings.gameSpeed];
            case 2 -> settings.textsFast ? FAST : NORMAL;
            case 3 -> settings.cameraFollow ? ON : OFF;
            default -> "";
        };
    }

    private static String lookup(LegacyTextTable table, LegacyLanguageCatalog lang, int index, String fallback) {
        if (index >= table.size()) {
            return fallback;
        }
        String raw = lang.getString(table.stringIdAt(index));
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return raw.replace('\n', ' ').trim();
    }

    private static String bigLabel(String raw) {
        return raw == null ? "" : raw.toUpperCase(Locale.ROOT);
    }
}
