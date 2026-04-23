package dev.soltia.port.resources;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LegacyTextTable {
    private final String baseName;
    private final List<Integer> stringIds;

    private LegacyTextTable(String baseName, List<Integer> stringIds) {
        this.baseName = baseName;
        this.stringIds = List.copyOf(stringIds);
    }

    public static LegacyTextTable load(LegacyResourceRoot root, String baseName) throws IOException {
        byte[] data = root.readBytes(baseName + ".tdf");
        if (data.length == 0) {
            throw new IOException("Empty .tdf file for " + baseName);
        }

        int count = data[0] & 0xFF;
        int cursor = 1;
        List<Integer> ids = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int length = BinaryCodec.readUInt16(data, cursor);
            cursor += 2;
            if (cursor + length > data.length) {
                throw new IOException("Malformed .tdf entry " + index + " in " + baseName);
            }
            String raw = new String(data, cursor, length, StandardCharsets.ISO_8859_1).trim();
            ids.add(Integer.parseInt(raw));
            cursor += length;
        }
        return new LegacyTextTable(baseName, ids);
    }

    public String baseName() {
        return baseName;
    }

    public int size() {
        return stringIds.size();
    }

    public int stringIdAt(int index) {
        return stringIds.get(index);
    }

    public List<Integer> stringIds() {
        return Collections.unmodifiableList(stringIds);
    }
}
