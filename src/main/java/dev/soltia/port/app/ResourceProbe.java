package dev.soltia.port.app;

import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacyBitmapFontData;
import dev.soltia.port.resources.LegacyLanguageCatalog;
import dev.soltia.port.resources.LegacySpriteSheet;
import dev.soltia.port.resources.LegacyTextTable;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ResourceProbe {
    private ResourceProbe() {
    }

    public static void main(String[] args) throws Exception {
        Path workingDirectory = Path.of("").toAbsolutePath().normalize();
        LegacyResourceRoot root = LegacyResourceRoot.discover(workingDirectory);

        LegacySpriteSheet titleSheet = LegacySpriteSheet.load(root, "img/title1");
        byte[] firstFrame = titleSheet.readFramePng(0);

        Path outputDirectory = workingDirectory.resolve("target");
        Files.createDirectories(outputDirectory);
        Path output = outputDirectory.resolve("probe-title1-0.png");
        Files.write(output, firstFrame);

        LegacyTextTable helpMenu = LegacyTextTable.load(root, "sgui/help");
        LegacyLanguageCatalog languageCatalog = LegacyLanguageCatalog.load(root, "lang.en-GB");
        LegacyBitmapFontData bigFont = LegacyBitmapFontData.load(root, "fonts/big");

        System.out.println("Resource root : " + root.rootPath());
        System.out.println("Sprite sheet  : " + titleSheet.baseName());
        System.out.println("Frame count   : " + titleSheet.frameCount());
        System.out.println("Source files  : " + titleSheet.sourceFileCount());
        System.out.println("Merged layout : " + titleSheet.mergedPngLayout());
        System.out.println("Mutable pal.  : " + titleSheet.mutablePalette());
        System.out.println("TDF entries   : " + helpMenu.size());
        System.out.println("Big font h    : " + bigFont.lineHeight());
        System.out.println("Big font gap  : " + bigFont.tracking());
        for (int i = 1; i < Math.min(6, helpMenu.size()); i++) {
            int stringId = helpMenu.stringIdAt(i);
            System.out.println("Menu[" + i + "]      : " + stringId + " -> " + languageCatalog.getString(stringId));
        }
        System.out.println("Probe image   : " + output);
    }
}
