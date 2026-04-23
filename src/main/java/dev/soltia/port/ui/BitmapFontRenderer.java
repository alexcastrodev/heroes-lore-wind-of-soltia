package dev.soltia.port.ui;

import dev.soltia.port.resources.LegacyBitmapFontData;
import dev.soltia.port.resources.LegacyResourceRoot;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

public final class BitmapFontRenderer {
    private final LegacyBitmapFontData data;
    private final Image atlas;
    private final int lineAdvance;

    public BitmapFontRenderer(LegacyResourceRoot root, String baseName) throws IOException {
        this.data = LegacyBitmapFontData.load(root, baseName);
        this.atlas = new Image(new ByteArrayInputStream(root.readBytes(data.atlasPath())));
        this.lineAdvance = data.lineHeight() + 2;
    }

    public LegacyBitmapFontData data() {
        return data;
    }

    public double measureText(String text) {
        double maxWidth = 0;
        double currentLineWidth = 0;
        for (int index = 0; index < text.length(); index++) {
            char rawChar = text.charAt(index);
            if (rawChar == '\n') {
                maxWidth = Math.max(maxWidth, currentLineWidth);
                currentLineWidth = 0;
                continue;
            }
            currentLineWidth += advanceWidth(rawChar);
        }
        return Math.max(maxWidth, currentLineWidth);
    }

    public double lineAdvance() {
        return lineAdvance;
    }

    public double lineHeight() {
        return data.lineHeight();
    }

    public void drawText(GraphicsContext gc, String text, double x, double y) {
        double cursorX = x;
        double cursorY = y;
        for (int index = 0; index < text.length(); index++) {
            char rawChar = text.charAt(index);
            if (rawChar == '\n') {
                cursorX = x;
                cursorY += lineAdvance;
                continue;
            }
            if (rawChar == ' ') {
                cursorX += data.spaceWidth();
                continue;
            }

            char renderable = normalizeGlyph(rawChar);
            if (renderable < 33 || renderable > 127) {
                renderable = '?';
            }

            int glyphIndex = renderable - 33;
            if (glyphIndex < 0 || glyphIndex + 1 >= data.glyphCount()) {
                cursorX += data.spaceWidth();
                continue;
            }

            int sourceX = data.glyphOffset(glyphIndex);
            int glyphWidth = data.glyphOffset(glyphIndex + 1) - sourceX;
            if (glyphWidth > 0) {
                gc.drawImage(
                    atlas,
                    sourceX, 0, glyphWidth, data.lineHeight(),
                    cursorX, cursorY, glyphWidth, data.lineHeight()
                );
            }
            cursorX += Math.max(0, glyphWidth - data.tracking());
        }
    }

    public List<String> wrapText(String text, double maxWidth) {
        String normalized = normalizeText(text);
        List<String> lines = new ArrayList<>();
        for (String paragraph : normalized.split("\n", -1)) {
            if (paragraph.isBlank()) {
                lines.add("");
                continue;
            }

            StringBuilder currentLine = new StringBuilder();
            for (String word : paragraph.split(" +")) {
                if (currentLine.isEmpty()) {
                    appendWordOrSplit(lines, currentLine, word, maxWidth);
                    continue;
                }

                String candidate = currentLine + " " + word;
                if (measureText(candidate) <= maxWidth) {
                    currentLine.append(' ').append(word);
                } else {
                    lines.add(currentLine.toString());
                    currentLine.setLength(0);
                    appendWordOrSplit(lines, currentLine, word, maxWidth);
                }
            }

            lines.add(currentLine.toString());
        }
        return lines;
    }

    private int advanceWidth(char rawChar) {
        if (rawChar == ' ') {
            return data.spaceWidth();
        }

        char renderable = normalizeGlyph(rawChar);
        if (renderable < 33 || renderable > 127) {
            renderable = '?';
        }
        int glyphIndex = renderable - 33;
        if (glyphIndex < 0 || glyphIndex + 1 >= data.glyphCount()) {
            return data.spaceWidth();
        }
        int glyphWidth = data.glyphOffset(glyphIndex + 1) - data.glyphOffset(glyphIndex);
        return Math.max(0, glyphWidth - data.tracking());
    }

    private static char normalizeGlyph(char value) {
        return switch (value) {
            case 'Æ', 'æ' -> 'A';
            case 'Œ', 'œ' -> 'O';
            case 'ß' -> 'B';
            case '¡' -> '!';
            case '¿' -> '?';
            case '“', '”', '„', '«', '»' -> '"';
            case '’', '‘', '´', '`' -> '\'';
            case '–', '—', '−' -> '-';
            case '…' -> '.';
            default -> {
                String normalized = Normalizer.normalize(String.valueOf(value), Normalizer.Form.NFD)
                    .replaceAll("\\p{M}+", "");
                yield normalized.isEmpty() ? value : normalized.charAt(0);
            }
        };
    }

    private void appendWordOrSplit(List<String> lines, StringBuilder currentLine, String word, double maxWidth) {
        if (measureText(word) <= maxWidth) {
            currentLine.append(word);
            return;
        }

        StringBuilder fragment = new StringBuilder();
        for (int index = 0; index < word.length(); index++) {
            char ch = word.charAt(index);
            String candidate = fragment.toString() + ch;
            if (!fragment.isEmpty() && measureText(candidate) > maxWidth) {
                lines.add(fragment.toString());
                fragment.setLength(0);
            }
            fragment.append(ch);
        }
        currentLine.append(fragment);
    }

    private static String normalizeText(String text) {
        return text
            .replace('\r', '\n')
            .replace(';', '\n')
            .replace('\t', ' ');
    }
}
