package top.wunanc.dominionclient.client.network;

import net.minecraft.resources.Identifier;
import top.wunanc.dominionclient.client.border.BorderData;
import top.wunanc.dominionclient.client.border.BorderStyle;
import top.wunanc.dominionclient.client.border.CrossingGridData;
import top.wunanc.dominionclient.client.border.GridFace;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Wire format of the {@code dominionclient:main} channel, client side.
 *
 * <p>This mirrors the adapter's {@code Protocol} class. The version, header, message types and
 * validation limits must stay identical; bump the version on any incompatible change.</p>
 */
public final class Protocol {

    public static final int VERSION = 2;
    public static final int MAX_MESSAGE_BYTES = 4096;

    public static final byte TYPE_HELLO = 1;
    public static final byte TYPE_WELCOME = 2;
    public static final byte TYPE_SHOW_BORDER = 3;
    public static final byte TYPE_HIDE_BORDER = 4;
    public static final byte TYPE_SYNC_BORDER = 5;
    public static final byte TYPE_CROSSING_GRID = 6;

    public static final int CAPABILITY_WIREFRAME_3D = 1;
    public static final int CAPABILITY_FADE = 1 << 1;
    public static final int CLIENT_CAPABILITIES = CAPABILITY_WIREFRAME_3D | CAPABILITY_FADE;

    public static final byte STATUS_OK = 0;
    public static final byte STATUS_VERSION_MISMATCH = 1;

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

    public static byte[] encodeHello(String clientVersion, int capabilities) {
        ByteBuffer buffer = newBuffer(TYPE_HELLO);
        writeString(buffer, clientVersion, MAX_STRING_BYTES);
        buffer.putInt(capabilities);
        return finish(buffer);
    }

    public static ServerMessage decodeServer(byte[] data) throws ProtocolException {
        try {
            ByteBuffer buffer = readHeader(data);
            int version = buffer.getShort() & 0xFFFF;
            if (version != VERSION) {
                throw new ProtocolException("Unsupported server protocol version " + version);
            }
            byte type = buffer.get();
            ServerMessage message = switch (type) {
                case TYPE_WELCOME -> new ServerMessage.Welcome(
                        buffer.get(),
                        readString(buffer, MAX_STRING_BYTES),
                        buffer.getInt()
                );
                case TYPE_SHOW_BORDER -> new ServerMessage.Show(readBorder(buffer));
                case TYPE_HIDE_BORDER -> new ServerMessage.Hide(readBorderId(buffer));
                case TYPE_SYNC_BORDER -> readSync(buffer);
                case TYPE_CROSSING_GRID -> new ServerMessage.CrossingGrid(readGrid(buffer));
                default -> throw new ProtocolException("Unknown message type " + type);
            };
            requireFullyConsumed(buffer);
            return message;
        } catch (BufferUnderflowException exception) {
            throw new ProtocolException("Truncated message", exception);
        }
    }

    private static ServerMessage.Sync readSync(ByteBuffer buffer) throws ProtocolException {
        int count = buffer.getShort() & 0xFFFF;
        if (count > MAX_SYNC_BORDERS) {
            throw new ProtocolException("Too many borders in SYNC_BORDER: " + count);
        }
        List<BorderData> borders = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            borders.add(readBorder(buffer));
        }
        return new ServerMessage.Sync(borders);
    }

    private static BorderData readBorder(ByteBuffer buffer) throws ProtocolException {
        long id = readBorderId(buffer);

        String dimensionString = readString(buffer, MAX_DIMENSION_BYTES);
        Identifier dimension = Identifier.tryParse(dimensionString);
        if (dimension == null) {
            throw new ProtocolException("Invalid dimension '" + dimensionString + "'");
        }

        int minX = readSafeXZ(buffer);
        int minY = readSafeY(buffer);
        int minZ = readSafeXZ(buffer);
        int maxX = readSafeXZ(buffer);
        int maxY = readSafeY(buffer);
        int maxZ = readSafeXZ(buffer);
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new ProtocolException("Border bounds are not normalized");
        }

        int color = buffer.getInt() & 0xFFFFFF;
        int duration = readBoundedInt(buffer, 0, MAX_DURATION_MILLIS, "duration");
        int fadeIn = readBoundedInt(buffer, 0, MAX_FADE_MILLIS, "fade-in");
        int fadeOut = readBoundedInt(buffer, 0, MAX_FADE_MILLIS, "fade-out");
        int styleId = buffer.get() & 0xFF;
        int flags = buffer.get() & 0xFF;
        if (flags != 0) {
            throw new ProtocolException("Unsupported border flags " + flags);
        }

        BorderStyle style;
        try {
            style = BorderStyle.fromWireId(styleId);
        } catch (IllegalArgumentException exception) {
            throw new ProtocolException(exception.getMessage());
        }

        try {
            return new BorderData(id, dimension, minX, minY, minZ, maxX, maxY, maxZ,
                    color, duration, fadeIn, fadeOut, style);
        } catch (IllegalArgumentException exception) {
            throw new ProtocolException(exception.getMessage());
        }
    }

    private static CrossingGridData readGrid(ByteBuffer buffer) throws ProtocolException {
        String dimensionString = readString(buffer, MAX_DIMENSION_BYTES);
        Identifier dimension = Identifier.tryParse(dimensionString);
        if (dimension == null) {
            throw new ProtocolException("Invalid grid dimension '" + dimensionString + "'");
        }

        int faceId = buffer.get() & 0xFF;
        GridFace face;
        try {
            face = GridFace.fromWireId(faceId);
        } catch (IllegalArgumentException exception) {
            throw new ProtocolException(exception.getMessage());
        }

        int plane = readBoundedInt(buffer, -MAX_COORDINATE, MAX_COORDINATE, "grid plane");
        int centerX = readSafeXZ(buffer);
        int centerY = readSafeY(buffer);
        int centerZ = readSafeXZ(buffer);
        int cells = buffer.get() & 0xFF;
        if (cells < 1 || cells > MAX_GRID_CELLS) {
            throw new ProtocolException("Invalid grid cell count " + cells);
        }

        int color = buffer.getInt() & 0xFFFFFF;
        int duration = readBoundedInt(buffer, 1, MAX_DURATION_MILLIS, "grid duration");
        int fadeOut = readBoundedInt(buffer, 0, MAX_FADE_MILLIS, "grid fade-out");
        int flags = buffer.get() & 0xFF;
        if (flags != 0) {
            throw new ProtocolException("Unsupported grid flags " + flags);
        }

        try {
            return new CrossingGridData(dimension, face, plane, centerX, centerY, centerZ,
                    cells, color, duration, fadeOut);
        } catch (IllegalArgumentException exception) {
            throw new ProtocolException(exception.getMessage());
        }
    }

    private static long readBorderId(ByteBuffer buffer) throws ProtocolException {
        long id = buffer.getLong();
        if (id < 0) {
            throw new ProtocolException("Negative border id " + id);
        }
        return id;
    }

    private static int readSafeXZ(ByteBuffer buffer) throws ProtocolException {
        return readBoundedInt(buffer, -MAX_COORDINATE, MAX_COORDINATE, "coordinate");
    }

    private static int readSafeY(ByteBuffer buffer) throws ProtocolException {
        return readBoundedInt(buffer, -MAX_Y, MAX_Y, "y coordinate");
    }

    private static int readBoundedInt(ByteBuffer buffer, int min, int max, String what) throws ProtocolException {
        int value = buffer.getInt();
        if (value < min || value > max) {
            throw new ProtocolException("Invalid " + what + ": " + value);
        }
        return value;
    }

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
