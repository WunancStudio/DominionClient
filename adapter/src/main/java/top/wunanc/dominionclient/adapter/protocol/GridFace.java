package top.wunanc.dominionclient.adapter.protocol;

/**
 * Boundary face a player crossed. The wire ids are part of the protocol and must match the client's
 * {@code GridFace}.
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
}
