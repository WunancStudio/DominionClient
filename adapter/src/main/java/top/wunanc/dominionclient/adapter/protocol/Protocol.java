package top.wunanc.dominionclient.adapter.protocol;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Wire format of the {@code dominionclient:main} plugin-message channel.
 *
 * <p><strong>Protocol version 2.</strong> Every message starts with the same header:</p>
 * <pre>
 *   byte   'D'
 *   byte   'C'
 *   short  protocol version (big endian)
 *   byte   message type
 *   ...    type specific body
 * </pre>
 *
 * <p>The same format is implemented independently by the client mod
 * ({@code top.wunanc.dominionclient.client.network.Protocol}). Both copies must be kept in sync;
 * bump {@link #VERSION} for any incompatible change.</p>
 *
 * <p>All integral values are big endian. Strings are an unsigned short byte length followed by
 * UTF-8 bytes. The decoder rejects oversized messages before allocating anything and rejects
 * trailing bytes, so a malformed or newer packet can never be interpreted as a valid border.</p>
 */
public final class Protocol {

    /** Current protocol version. */
    public static final int VERSION = 2;

    /** Hard upper bound for any message on this channel (a border is ~70 bytes). */
    public static final int MAX_MESSAGE_BYTES = 4096;

    public static final byte TYPE_HELLO = 1;
    public static final byte TYPE_WELCOME = 2;
    public static final byte TYPE_SHOW_BORDER = 3;
    public static final byte TYPE_HIDE_BORDER = 4;
    public static final byte TYPE_SYNC_BORDER = 5;
    public static final byte TYPE_CROSSING_GRID = 6;

    /** Client/server understands three-dimensional wireframe borders. */
    public static final int CAPABILITY_WIREFRAME_3D = 1;
    /** Client/server supports fade in/out animation. */
    public static final int CAPABILITY_FADE = 1 << 1;

    public static final byte STATUS_OK = 0;
    public static final byte STATUS_VERSION_MISMATCH = 1;

    /** Border id 0 is reserved for "all borders" in HIDE_BORDER. */
    public static final long ALL_BORDERS = 0L;

    public static final int MAX_STRING_BYTES = 128;
    public static final int MAX_DIMENSION_BYTES = 128;
    public static final int MAX_COORDINATE = 30_000_000;
    public static final int MAX_Y = 4096;
    public static final int MAX_DURATION_MILLIS = 600_000;
    public static final int MAX_FADE_MILLIS = 10_000;
    public static final int MAX_SYNC_BORDERS = 8;
    public static final int MAX_GRID_CELLS = 9;

    private static final byte MAGIC_0 = 'D';
    private static final byte MAGIC_1 = 'C';

    private Protocol() {
    }

    // ------------------------------------------------------------------
    // Encoding (server -> client)
    // ------------------------------------------------------------------

    public static byte[] encodeWelcome(byte status, String serverVersion, int capabilities) {
        ByteBuffer buffer = newBuffer(TYPE_WELCOME);
        buffer.put(status);
        writeString(buffer, serverVersion, MAX_STRING_BYTES);
        buffer.putInt(capabilities);
        return finish(buffer);
    }

    public static byte[] encodeShowBorder(BorderMessage border) {
        ByteBuffer buffer = newBuffer(TYPE_SHOW_BORDER);
        writeBorder(buffer, border);
        return finish(buffer);
    }

    public static byte[] encodeHideBorder(long borderId) {
        ByteBuffer buffer = newBuffer(TYPE_HIDE_BORDER);
        buffer.putLong(borderId);
        return finish(buffer);
    }

    public static byte[] encodeCrossingGrid(CrossingGridMessage grid) {
        ByteBuffer buffer = newBuffer(TYPE_CROSSING_GRID);
        writeString(buffer, grid.dimension(), MAX_DIMENSION_BYTES);
        buffer.put((byte) grid.face());
        buffer.putInt(grid.plane());
        buffer.putInt(grid.centerX());
        buffer.putInt(grid.centerY());
        buffer.putInt(grid.centerZ());
        buffer.put((byte) grid.cells());
        buffer.putInt(grid.colorRgb() & 0xFFFFFF);
        buffer.putInt(grid.durationMillis());
        buffer.putInt(grid.fadeOutMillis());
        buffer.put((byte) 0); // reserved flags
        return finish(buffer);
    }

    public static byte[] encodeSyncBorder(List<BorderMessage> borders) {
        if (borders.size() > MAX_SYNC_BORDERS) {
            throw new IllegalArgumentException("Too many borders in SYNC_BORDER: " + borders.size());
        }
        ByteBuffer buffer = newBuffer(TYPE_SYNC_BORDER);
        buffer.putShort((short) borders.size());
        for (BorderMessage border : borders) {
            writeBorder(buffer, border);
        }
        return finish(buffer);
    }

    private static void writeBorder(ByteBuffer buffer, BorderMessage border) {
        buffer.putLong(border.id());
        writeString(buffer, border.dimension(), MAX_DIMENSION_BYTES);
        buffer.putInt(border.minX());
        buffer.putInt(border.minY());
        buffer.putInt(border.minZ());
        buffer.putInt(border.maxX());
        buffer.putInt(border.maxY());
        buffer.putInt(border.maxZ());
        buffer.putInt(border.colorRgb() & 0xFFFFFF);
        buffer.putInt(border.durationMillis());
        buffer.putInt(border.fadeInMillis());
        buffer.putInt(border.fadeOutMillis());
        buffer.put((byte) border.styleId());
        buffer.put((byte) 0); // reserved for future flags
    }

    // ------------------------------------------------------------------
    // Decoding (client -> server)
    // ------------------------------------------------------------------

    /**
     * Reads only the version from an incoming message. This is used so that a version mismatch can
     * be answered with a WELCOME even when the rest of the HELLO body is unknown.
     */
    public static int readVersion(byte[] data) throws ProtocolException {
        ByteBuffer buffer = readHeader(data);
        return buffer.getShort(2) & 0xFFFF;
    }

    public static HelloMessage decodeHello(byte[] data) throws ProtocolException {
        try {
            ByteBuffer buffer = readHeader(data);
            int version = buffer.getShort() & 0xFFFF;
            if (version != VERSION) {
                throw new ProtocolException("Unsupported protocol version " + version);
            }
            byte type = buffer.get();
            if (type != TYPE_HELLO) {
                throw new ProtocolException("Expected HELLO, got type " + type);
            }
            String clientVersion = readString(buffer, MAX_STRING_BYTES);
            int capabilities = buffer.getInt();
            requireFullyConsumed(buffer);
            return new HelloMessage(clientVersion, capabilities);
        } catch (BufferUnderflowException exception) {
            throw new ProtocolException("Truncated message", exception);
        }
    }

    /**
     * Validates the fixed header and returns a buffer positioned at the protocol version.
     * The returned buffer keeps the header bytes so that callers can read the version field.
     */
    private static ByteBuffer readHeader(byte[] data) throws ProtocolException {
        if (data == null) {
            throw new ProtocolException("Message is null");
        }
        if (data.length < 5 || data.length > MAX_MESSAGE_BYTES) {
            throw new ProtocolException("Invalid message length " + data.length);
        }
        ByteBuffer buffer = ByteBuffer.wrap(data);
        if (buffer.get(0) != MAGIC_0 || buffer.get(1) != MAGIC_1) {
            throw new ProtocolException("Bad magic");
        }
        buffer.position(2);
        return buffer;
    }

    private static String readString(ByteBuffer buffer, int maxBytes) throws ProtocolException {
        if (buffer.remaining() < 2) {
            throw new ProtocolException("Truncated string length");
        }
        int length = buffer.getShort() & 0xFFFF;
        if (length > maxBytes) {
            throw new ProtocolException("String too long: " + length);
        }
        if (buffer.remaining() < length) {
            throw new ProtocolException("Truncated string");
        }
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void requireFullyConsumed(ByteBuffer buffer) throws ProtocolException {
        if (buffer.hasRemaining()) {
            throw new ProtocolException("Trailing bytes: " + buffer.remaining());
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static ByteBuffer newBuffer(byte type) {
        ByteBuffer buffer = ByteBuffer.allocate(MAX_MESSAGE_BYTES);
        buffer.put(MAGIC_0);
        buffer.put(MAGIC_1);
        buffer.putShort((short) VERSION);
        buffer.put(type);
        return buffer;
    }

    private static void writeString(ByteBuffer buffer, String value, int maxBytes) {
        if (value == null) {
            throw new IllegalArgumentException("String must not be null");
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("String too long: " + bytes.length);
        }
        buffer.putShort((short) bytes.length);
        buffer.put(bytes);
    }

    private static byte[] finish(ByteBuffer buffer) {
        byte[] out = new byte[buffer.position()];
        buffer.flip();
        buffer.get(out);
        return out;
    }
}
