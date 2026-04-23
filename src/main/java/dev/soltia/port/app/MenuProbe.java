package dev.soltia.port.app;

import dev.soltia.port.resources.LegacyLanguageCatalog;
import dev.soltia.port.resources.LegacyResourceRoot;
import dev.soltia.port.resources.LegacySpriteSheet;
import dev.soltia.port.resources.LegacyTextTable;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MenuProbe {
    private MenuProbe() {
    }

    public static void main(String[] args) throws Exception {
        LegacyResourceRoot root = LegacyResourceRoot.discover(Path.of("").toAbsolutePath());
        LegacyLanguageCatalog lang = LegacyLanguageCatalog.load(root, "lang.en-GB");

        String mode = args.length > 0 ? args[0] : "ids";

        switch (mode) {
            case "com" -> dumpTable(root, lang, "sgui/com");
            case "table" -> dumpTable(root, lang, args[1]);
            case "sprites" -> dumpSprites(root);
            case "dump" -> dumpFrames(root, args.length > 1 ? args[1] : "sgui/mm/face");
            default -> {
                int[] ids = args.length > 0 ? parseIds(args) : new int[]{3918, 3919, 3920, 3921, 3922, 3923, 3924, 3925, 3926, 3929, 3941};
                for (int id : ids) {
                    System.out.println(id + " -> " + lang.getString(id));
                }
            }
        }
    }

    private static void dumpTable(LegacyResourceRoot root, LegacyLanguageCatalog lang, String name) throws Exception {
        LegacyTextTable table = LegacyTextTable.load(root, name);
        for (int i = 0; i < table.size(); i++) {
            System.out.println(name + "[" + i + "] id=" + table.stringIdAt(i) + " -> " + lang.getString(table.stringIdAt(i)));
        }
    }

    private static void dumpSprites(LegacyResourceRoot root) throws Exception {
        for (String base : new String[]{"sgui/mm/face", "sgui/mm/etc", "grd/0", "grd/1", "grd/2"}) {
            LegacySpriteSheet sheet = LegacySpriteSheet.load(root, base);
            System.out.println(base + " frames=" + sheet.frameCount() + " sources=" + sheet.sourceFileCount());
        }
    }

    private static void dumpFrames(LegacyResourceRoot root, String base) throws Exception {
        LegacySpriteSheet sheet = LegacySpriteSheet.load(root, base);
        Path out = Path.of("target/probe-" + base.replace('/', '_'));
        Files.createDirectories(out);
        for (int i = 0; i < sheet.frameCount(); i++) {
            Files.write(out.resolve(i + ".png"), sheet.readFramePng(i));
        }
        System.out.println("Wrote " + sheet.frameCount() + " frames to " + out);
    }

    private static int[] parseIds(String[] args) {
        int[] out = new int[args.length];
        for (int i = 0; i < args.length; i++) {
            out[i] = Integer.parseInt(args[i]);
        }
        return out;
    }
}
