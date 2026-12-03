package top.wunanc.dominionclient.client.border;

/**
 * Visual style of a border. The protocol currently defines only a three-dimensional wireframe, but
 * keeping the style explicit makes it possible to add e.g. a translucent face style later without
 * changing the wire format.
 */
public enum BorderStyle {

    WIREFRAME_3D(0);

    private final int wireId;

    BorderStyle(int wireId) {
        this.wireId = wireId;
    }

    public int wireId() {
        return wireId;
    }

    public static BorderStyle fromWireId(int wireId) {
        for (BorderStyle style : values()) {
            if (style.wireId == wireId) {
                return style;
            }
        }
        throw new IllegalArgumentException("Unknown border style " + wireId);
    }
}
