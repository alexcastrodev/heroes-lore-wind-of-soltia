package dev.soltia.port.resources;

final class BinaryCodec {
    private BinaryCodec() {
    }

    static int readInt32(byte[] data, int offset) {
        if (offset < 0 || offset + 4 > data.length) {
            throw new ArrayIndexOutOfBoundsException(offset);
        }
        return ((data[offset] & 0xFF) << 24)
            | ((data[offset + 1] & 0xFF) << 16)
            | ((data[offset + 2] & 0xFF) << 8)
            | (data[offset + 3] & 0xFF);
    }

    static int readUInt16(byte[] data, int offset) {
        if (offset < 0 || offset + 2 > data.length) {
            throw new ArrayIndexOutOfBoundsException(offset);
        }
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }
}
