package dev.soltia.port.ui;

import dev.soltia.port.resources.LegacyLanguageCatalog;
import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacySpriteSheet;
import dev.soltia.port.resources.LegacyTextTable;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.Glow;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;

public final class GuardianSelectScreen {
    public enum Result {
        NONE,
        CONFIRMED,
        CANCELLED
    }

    private static final int GUARDIAN_COUNT = 3;

    private final List<Image> portraits = new ArrayList<>();
    private final String[] guardianNames = new String[GUARDIAN_COUNT];
    private final String[] guardianDescriptions = new String[GUARDIAN_COUNT];
    private final BitmapFontRenderer titleFont;
    private final BitmapFontRenderer bodyFont;
    private final String titleHeader;
    private final String subtitleHint;

    private int selectedIndex = 1;
    private Result lastResult = Result.NONE;

    public GuardianSelectScreen(
        LegacyResourceRoot root,
        BitmapFontRenderer titleFont,
        BitmapFontRenderer bodyFont
    ) throws Exception {
        this.titleFont = titleFont;
        this.bodyFont = bodyFont;

        LegacySpriteSheet faceSheet = LegacySpriteSheet.load(root, "sgui/mm/face");
        for (int i = 0; i < Math.min(GUARDIAN_COUNT, faceSheet.frameCount()); i++) {
            portraits.add(new Image(new ByteArrayInputStream(faceSheet.readFramePng(i))));
        }

        LegacyLanguageCatalog lang = LegacyLanguageCatalog.load(root, "lang.en-GB");
        LegacyTextTable grdTable = LegacyTextTable.load(root, "grd/grd");

        guardianNames[0] = resolve(lang, grdTable, 1, "Hestia");
        guardianNames[1] = resolve(lang, grdTable, 2, "Ran");
        guardianNames[2] = resolve(lang, grdTable, 3, "Rocky");

        guardianDescriptions[0] = resolve(lang, grdTable, 13, "Elemento: Fogo / Atacante");
        guardianDescriptions[1] = resolve(lang, grdTable, 14, "Elemento: Agua / Curador");
        guardianDescriptions[2] = lang.getString(724);
        if (guardianDescriptions[2] == null || guardianDescriptions[2].isBlank()) {
            guardianDescriptions[2] = "Elemento: Terra / Combo";
        }

        LegacyTextTable commonUi = LegacyTextTable.load(root, "sgui/com");
        titleHeader = commonUi.size() > 13 ? safeTrim(lang.getString(commonUi.stringIdAt(13))) : "Herois..";
        subtitleHint = commonUi.size() > 14 ? safeTrim(lang.getString(commonUi.stringIdAt(14))) : "Escolha...";
    }

    public Result lastResult() {
        return lastResult;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public void reset() {
        selectedIndex = 1;
        lastResult = Result.NONE;
    }

    public boolean handleKey(KeyEvent event) {
        KeyCode code = event.getCode();
        if (code == KeyCode.LEFT || code == KeyCode.A) {
            selectedIndex = Math.floorMod(selectedIndex - 1, GUARDIAN_COUNT);
            event.consume();
            return true;
        }
        if (code == KeyCode.RIGHT || code == KeyCode.D) {
            selectedIndex = Math.floorMod(selectedIndex + 1, GUARDIAN_COUNT);
            event.consume();
            return true;
        }
        if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            lastResult = Result.CONFIRMED;
            event.consume();
            return true;
        }
        if (code == KeyCode.ESCAPE || code == KeyCode.BACK_SPACE) {
            lastResult = Result.CANCELLED;
            event.consume();
            return true;
        }
        return false;
    }

    public void render(GraphicsContext gc, double viewportWidth, double viewportHeight, double selectorPulse) {
        gc.setFill(Color.web("#3f1f3f"));
        gc.fillRect(0, 0, viewportWidth, viewportHeight);

        if (titleFont != null) {
            String header = bigLabel(titleHeader);
            double titleX = Math.round((viewportWidth - titleFont.measureText(header)) / 2.0);
            titleFont.drawText(gc, header, titleX, 18);
        }
        if (bodyFont != null) {
            double subtitleX = Math.round((viewportWidth - bodyFont.measureText(subtitleHint)) / 2.0);
            bodyFont.drawText(gc, subtitleHint, subtitleX, 40);
        }

        double portraitSpacing = 66;
        double centerX = viewportWidth / 2.0;
        double portraitY = 92;

        for (int index = 0; index < GUARDIAN_COUNT; index++) {
            Image portrait = portraits.size() > index ? portraits.get(index) : null;
            if (portrait == null) {
                continue;
            }
            boolean selected = index == selectedIndex;
            double offsetFromCenter = (index - 1) * portraitSpacing;
            double x = Math.round(centerX + offsetFromCenter - (portrait.getWidth() / 2.0));
            double y = portraitY + (selected ? -4 : 0);

            if (selected) {
                double pulse = 0.5 + (Math.sin(selectorPulse) * 0.5);
                gc.setFill(Color.color(1.0, 0.95, 0.35, 0.25 + (pulse * 0.25)));
                gc.fillRoundRect(x - 6, y - 6, portrait.getWidth() + 12, portrait.getHeight() + 12, 10, 10);
                gc.setEffect(new Glow(0.35 + (pulse * 0.25)));
                gc.drawImage(portrait, x, y);
                gc.setEffect(null);
            } else {
                gc.setGlobalAlpha(0.6);
                gc.drawImage(portrait, x, y);
                gc.setGlobalAlpha(1.0);
            }
        }

        String selectedName = guardianNames[selectedIndex];
        String selectedDesc = guardianDescriptions[selectedIndex];
        if (titleFont != null && selectedName != null) {
            String name = bigLabel(selectedName);
            double nameX = Math.round((viewportWidth - titleFont.measureText(name)) / 2.0);
            titleFont.drawText(gc, name, nameX, portraitY + 78);
        }
        if (bodyFont != null && selectedDesc != null) {
            List<String> wrapped = bodyFont.wrapText(selectedDesc, (int) (viewportWidth - 40));
            double lineY = portraitY + 100;
            for (String line : wrapped) {
                double lineX = Math.round((viewportWidth - bodyFont.measureText(line)) / 2.0);
                bodyFont.drawText(gc, line, lineX, lineY);
                lineY += bodyFont.lineAdvance();
            }
        }

        if (bodyFont != null) {
            String hint = "LEFT/RIGHT escolhe  ENTER confirma  ESC volta";
            bodyFont.drawText(gc, hint, Math.round((viewportWidth - bodyFont.measureText(hint)) / 2.0), viewportHeight - 14);
        }
    }

    private static String resolve(LegacyLanguageCatalog lang, LegacyTextTable table, int entryIndex, String fallback) {
        if (entryIndex >= table.size()) {
            return fallback;
        }
        String raw = lang.getString(table.stringIdAt(entryIndex));
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return safeTrim(raw);
    }

    private static String safeTrim(String raw) {
        return raw == null ? "" : raw.replace('\n', ' ').trim();
    }

    private static String bigLabel(String raw) {
        return raw == null ? "" : raw.toUpperCase(Locale.ROOT);
    }
}
