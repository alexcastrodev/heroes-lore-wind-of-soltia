package dev.soltia.port.resources;

import java.io.IOException;
import java.util.Arrays;

public final class LegacyBitmapFontData {
    private final String baseName;
    private final int lineHeight;
    private final int baselineHeight;
    private final int spaceWidth;
    private final int tracking;
    private final boolean extendedGlyphBank;
    private final int[] glyphOffsets;

    private LegacyBitmapFontData(
        String baseName,
        int lineHeight,
        int baselineHeight,
        int spaceWidth,
        int tracking,
        boolean extendedGlyphBank,
        int[] glyphOffsets
    ) {
        this.baseName = baseName;
        this.lineHeight = lineHeight;
        this.baselineHeight = baselineHeight;
        this.spaceWidth = spaceWidth;
        this.tracking = tracking;
        this.extendedGlyphBank = extendedGlyphBank;
        this.glyphOffsets = glyphOffsets;
    }

    public static LegacyBitmapFontData load(LegacyResourceRoot root, String baseName) throws IOException {
        byte[] data = root.readBytes(baseName + ".mf");
        if (data.length < 16) {
            throw new IOException("Malformed .mf file for " + baseName);
        }

        int rawHeight = data[4] & 0xFF;
        boolean extendedGlyphBank = rawHeight > 100;
        int lineHeight = extendedGlyphBank ? rawHeight - 100 : rawHeight;
        int baselineHeight = data[5] & 0xFF;
        int spaceWidth = data[6] & 0xFF;
        int tracking = data[7] & 0xFF;

        int glyphCount = 95 + (extendedGlyphBank ? 9 : 0);
        int[] glyphOffsets = new int[glyphCount];
        int cursor = 8;
        for (int index = 0; index < glyphCount; index++) {
            glyphOffsets[index] = BinaryCodec.readUInt16(data, cursor);
            cursor += 2;
        }

        return new LegacyBitmapFontData(
            baseName,
            lineHeight,
            baselineHeight,
            spaceWidth,
            tracking,
            extendedGlyphBank,
            glyphOffsets
        );
    }

    public String baseName() {
        return baseName;
    }

    public String atlasPath() {
        return baseName + ".png";
    }

    public int lineHeight() {
        return lineHeight;
    }

    public int baselineHeight() {
        return baselineHeight;
    }

    public int spaceWidth() {
        return spaceWidth;
    }

    public int tracking() {
        return tracking;
    }

    public boolean extendedGlyphBank() {
        return extendedGlyphBank;
    }

    public int glyphOffset(int index) {
        return glyphOffsets[index];
    }

    public int glyphCount() {
        return glyphOffsets.length;
    }

    public int[] glyphOffsets() {
        return Arrays.copyOf(glyphOffsets, glyphOffsets.length);
    }
}
