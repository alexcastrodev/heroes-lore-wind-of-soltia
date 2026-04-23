package dev.soltia.port.resources;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class LegacySpriteSheet {
    private static final byte[] PNG_SIGNATURE = new byte[] {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final byte[] PNG_IEND = new byte[] {
        0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82
    };

    private static final String[] CHUNK_TYPES = {
        "IHDR", "cHRM", "gAMA", "iCCP", "sBIT", "sRGB", "tEXt", "zTXt", "iTXt",
        "pHYs", "sPLT", "tIME", "PLTE", "tRNS", "hIST", "bKGD", "IDAT", "IEND"
    };

    private static final int[] PRE_PALETTE_OPTIONAL_CHUNKS = {1, 2, 3, 4, 5, 9, 10};
    private static final int[] POST_PALETTE_OPTIONAL_CHUNKS = {14, 15};

    private final LegacyResourceRoot root;
    private final String baseName;
    private final byte[] metadata;
    private final boolean mergedPngLayout;
    private final boolean mutablePalette;
    private final int frameCount;
    private final int sourceFileCount;
    private final int[] sourceIds;
    private final int[] frameOffsets;
    private final int[] frameFlags;
    private final int sharedPaletteChunkOffset;
    private final int sharedTransparencyChunkOffset;
    private final Map<Integer, byte[]> sourceCache = new HashMap<>();

    private LegacySpriteSheet(
        LegacyResourceRoot root,
        String baseName,
        byte[] metadata,
        boolean mergedPngLayout,
        boolean mutablePalette,
        int frameCount,
        int sourceFileCount,
        int[] sourceIds,
        int[] frameOffsets,
        int[] frameFlags,
        int sharedPaletteChunkOffset,
        int sharedTransparencyChunkOffset
    ) {
        this.root = root;
        this.baseName = baseName;
        this.metadata = metadata;
        this.mergedPngLayout = mergedPngLayout;
        this.mutablePalette = mutablePalette;
        this.frameCount = frameCount;
        this.sourceFileCount = sourceFileCount;
        this.sourceIds = sourceIds;
        this.frameOffsets = frameOffsets;
        this.frameFlags = frameFlags;
        this.sharedPaletteChunkOffset = sharedPaletteChunkOffset;
        this.sharedTransparencyChunkOffset = sharedTransparencyChunkOffset;
    }

    public static LegacySpriteSheet load(LegacyResourceRoot root, String baseName) throws IOException {
        byte[] metadata = root.readBytes(baseName + ".mph");
        int flagsWord = BinaryCodec.readInt32(metadata, 0);
        boolean mergedPngLayout = ((flagsWord >>> 27) & 1) == 1;
        boolean mutablePalette = ((flagsWord >>> 26) & 1) == 1;
        int frameCount = BinaryCodec.readInt32(metadata, 4);

        int[] sourceIds = new int[frameCount];
        int[] frameOffsets = new int[frameCount];
        int[] frameFlags = new int[frameCount];
        int maxSourceId = -1;
        for (int frameIndex = 0; frameIndex < frameCount; frameIndex++) {
            int entryOffset = 8 + (frameIndex * 8);
            sourceIds[frameIndex] = BinaryCodec.readUInt16(metadata, entryOffset);
            frameOffsets[frameIndex] = BinaryCodec.readInt32(metadata, entryOffset + 2);
            frameFlags[frameIndex] = BinaryCodec.readUInt16(metadata, entryOffset + 6);
            maxSourceId = Math.max(maxSourceId, sourceIds[frameIndex]);
        }

        return new LegacySpriteSheet(
            root,
            baseName,
            metadata,
            mergedPngLayout,
            mutablePalette,
            frameCount,
            maxSourceId + 1,
            sourceIds,
            frameOffsets,
            frameFlags,
            findChunkOffset(metadata, "PLTE", 0, metadata.length),
            findChunkOffset(metadata, "tRNS", 0, metadata.length)
        );
    }

    public String baseName() {
        return baseName;
    }

    public int frameCount() {
        return frameCount;
    }

    public int sourceFileCount() {
        return sourceFileCount;
    }

    public boolean mergedPngLayout() {
        return mergedPngLayout;
    }

    public boolean mutablePalette() {
        return mutablePalette;
    }

    public byte[] metadataBytes() {
        return Arrays.copyOf(metadata, metadata.length);
    }

    public byte[] readFramePng(int frameIndex) throws IOException {
        requireFrameIndex(frameIndex);
        return mergedPngLayout ? assembleMergedFrame(frameIndex) : assembleDirectFrame(frameIndex);
    }

    private byte[] assembleDirectFrame(int frameIndex) throws IOException {
        byte[] source = readSourceData(sourceIds[frameIndex]);
        int start = frameOffsets[frameIndex];
        int length = frameLength(frameIndex);
        ByteArrayOutputStream out = new ByteArrayOutputStream(PNG_SIGNATURE.length + length + PNG_IEND.length);
        out.write(PNG_SIGNATURE);
        out.write(source, start, length);
        out.write(PNG_IEND);
        return out.toByteArray();
    }

    private byte[] assembleMergedFrame(int frameIndex) throws IOException {
        byte[] source = readSourceData(sourceIds[frameIndex]);
        int start = frameOffsets[frameIndex];
        int length = frameLength(frameIndex);
        int endExclusive = start + length;

        ByteArrayOutputStream out = new ByteArrayOutputStream(
            PNG_SIGNATURE.length + (metadata.length - (8 + frameCount * 8)) + length + PNG_IEND.length
        );
        out.write(PNG_SIGNATURE);

        copyRequiredChunk(source, "IHDR", start, endExclusive, out);
        for (int chunkTypeIndex : PRE_PALETTE_OPTIONAL_CHUNKS) {
            if (hasFrameChunk(frameIndex, chunkTypeIndex)) {
                copyOptionalChunk(source, CHUNK_TYPES[chunkTypeIndex], start, endExclusive, out);
            }
        }

        copyChunk(metadata, sharedPaletteChunkOffset, out);
        copyChunk(metadata, sharedTransparencyChunkOffset, out);

        for (int chunkTypeIndex : POST_PALETTE_OPTIONAL_CHUNKS) {
            if (hasFrameChunk(frameIndex, chunkTypeIndex)) {
                copyOptionalChunk(source, CHUNK_TYPES[chunkTypeIndex], start, endExclusive, out);
            }
        }

        copyRequiredChunk(source, "IDAT", start, endExclusive, out);
        out.write(PNG_IEND);
        return out.toByteArray();
    }

    private void copyRequiredChunk(
        byte[] data,
        String chunkType,
        int start,
        int endExclusive,
        ByteArrayOutputStream out
    ) throws IOException {
        int offset = findChunkOffset(data, chunkType, start, endExclusive);
        if (offset < 0) {
            throw new IOException("Missing required PNG chunk " + chunkType + " in " + baseName);
        }
        copyChunk(data, offset, out);
    }

    private static void copyOptionalChunk(
        byte[] data,
        String chunkType,
        int start,
        int endExclusive,
        ByteArrayOutputStream out
    ) {
        int offset = findChunkOffset(data, chunkType, start, endExclusive);
        copyChunk(data, offset, out);
    }

    private static void copyChunk(byte[] data, int offset, ByteArrayOutputStream out) {
        if (offset < 0) {
            return;
        }
        int length = BinaryCodec.readInt32(data, offset) + 12;
        out.write(data, offset, length);
    }

    private int frameLength(int frameIndex) throws IOException {
        int start = frameOffsets[frameIndex];
        if (frameIndex == frameCount - 1 || sourceIds[frameIndex] != sourceIds[frameIndex + 1]) {
            return readSourceData(sourceIds[frameIndex]).length - start;
        }
        return frameOffsets[frameIndex + 1] - start;
    }

    private byte[] readSourceData(int sourceId) throws IOException {
        byte[] cached = sourceCache.get(sourceId);
        if (cached != null) {
            return cached;
        }
        byte[] loaded = root.readBytes(baseName + "_" + sourceId + ".mpd");
        sourceCache.put(sourceId, loaded);
        return loaded;
    }

    private boolean hasFrameChunk(int frameIndex, int chunkTypeIndex) {
        if (chunkTypeIndex < 1 || chunkTypeIndex > 16) {
            return false;
        }
        return ((frameFlags[frameIndex] >>> (chunkTypeIndex - 1)) & 1) == 1;
    }

    private void requireFrameIndex(int frameIndex) {
        if (frameIndex < 0 || frameIndex >= frameCount) {
            throw new IndexOutOfBoundsException("Frame index out of range: " + frameIndex);
        }
    }

    private static int findChunkOffset(byte[] data, String chunkType, int start, int endExclusive) {
        int cursor = Math.max(0, start);
        int limit = Math.min(endExclusive, data.length);
        while (cursor + 8 <= limit) {
            int chunkLength = BinaryCodec.readInt32(data, cursor);
            int next = cursor + 12 + chunkLength;
            if (next > limit || next < cursor) {
                return -1;
            }
            if (matchesChunkType(data, cursor + 4, chunkType)) {
                return cursor;
            }
            cursor = next;
        }
        return -1;
    }

    private static boolean matchesChunkType(byte[] data, int offset, String chunkType) {
        return offset + 4 <= data.length
            && data[offset] == (byte) chunkType.charAt(0)
            && data[offset + 1] == (byte) chunkType.charAt(1)
            && data[offset + 2] == (byte) chunkType.charAt(2)
            && data[offset + 3] == (byte) chunkType.charAt(3);
    }
}
