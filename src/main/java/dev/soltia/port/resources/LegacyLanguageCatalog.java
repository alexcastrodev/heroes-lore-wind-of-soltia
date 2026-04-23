package dev.soltia.port.resources;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class LegacyLanguageCatalog {
    private final String resourceName;
    private final byte[] data;
    private final Map<Integer, String> cache = new HashMap<>();

    private LegacyLanguageCatalog(String resourceName, byte[] data) {
        this.resourceName = resourceName;
        this.data = data;
    }

    public static LegacyLanguageCatalog load(LegacyResourceRoot root, String resourceName) throws IOException {
        return new LegacyLanguageCatalog(resourceName, root.readBytes(resourceName));
    }

    public String resourceName() {
        return resourceName;
    }

    public String getString(int id) {
        return cache.computeIfAbsent(id, this::readStringUnchecked);
    }

    public boolean canResolve(int id) {
        return id >= 0 && (id * 4L) + 4 <= data.length;
    }

    private String readStringUnchecked(int id) {
        try {
            if (!canResolve(id)) {
                return "#" + id;
            }

            int tableOffset = id * 4;
            int entryOffset = BinaryCodec.readInt32(data, tableOffset);
            int recordOffset = tableOffset + 4 + entryOffset;
            if (recordOffset < 0 || recordOffset + 4 > data.length) {
                return "#" + id;
            }

            try (DataInputStream input = new DataInputStream(
                new ByteArrayInputStream(data, recordOffset, data.length - recordOffset)
            )) {
                input.skipBytes(2);
                return input.readUTF();
            }
        } catch (Exception exception) {
            return "#" + id;
        }
    }
}
