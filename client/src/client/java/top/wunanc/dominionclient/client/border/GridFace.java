package top.wunanc.dominionclient.client.border;

/**
 * Face of the territory cuboid that the player crossed. Wire ids match the adapter's {@code GridFace}.
 */
public enum GridFace {

    WEST(0),
    EAST(1),
    NORTH(2),
    SOUTH(3),
    DOWN(4),
    UP(5);

    private final int wireId;

    GridFace(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public static GridFace fromWireId(int wireId) {
        for (GridFace face : values()) {
            if (face.wireId == wireId) {
                return face;
            }
        }
        throw new IllegalArgumentException("Unknown grid face " + wireId);
    }
}
