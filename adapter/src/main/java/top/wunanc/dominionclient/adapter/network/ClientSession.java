package top.wunanc.dominionclient.adapter.network;

/**
 * Per-player handshake and border state. DominionClient is completely optional, so a player is only
 * considered a mod client after a valid HELLO was received.
 */
public final class ClientSession {

    private final String playerName;
    private boolean handshaken;
    private int protocolVersion;
    private String clientVersion = "";
    private long nextBorderId = 1;
    private long currentBorderId = 0L;
    private BorderKey currentBorderKey;
    private long lastMessageAtMillis;

    public ClientSession(String playerName) {
        this.playerName = playerName;
    }

    public String playerName() {
        return playerName;
    }

    public boolean isHandshaken() {
        return handshaken;
    }

    public int protocolVersion() {
        return protocolVersion;
    }

    public String clientVersion() {
        return clientVersion;
    }

    public void markHandshaken(int protocolVersion, String clientVersion) {
        this.handshaken = true;
        this.protocolVersion = protocolVersion;
        this.clientVersion = clientVersion == null ? "" : clientVersion;
    }

    public void reset() {
        handshaken = false;
        protocolVersion = 0;
        clientVersion = "";
        clearBorderState();
    }

    public long allocateBorderId() {
        if (nextBorderId <= 0) {
            nextBorderId = 1;
        }
        return nextBorderId++;
    }

    public long currentBorderId() {
        return currentBorderId;
    }

    public BorderKey currentBorderKey() {
        return currentBorderKey;
    }

    public void rememberBorder(long borderId, BorderKey key) {
        this.currentBorderId = borderId;
        this.currentBorderKey = key;
    }

    public void clearBorderState() {
        this.currentBorderId = 0L;
        this.currentBorderKey = null;
    }

    public long lastMessageAtMillis() {
        return lastMessageAtMillis;
    }

    public void markMessageSent(long nowMillis) {
        this.lastMessageAtMillis = nowMillis;
    }

    /**
     * Everything that makes two SHOW_BORDER payloads visually identical from the client's point of
     * view. Used to avoid sending the same data on every movement event.
     */
    public record BorderKey(
            int dominionId,
            String dimension,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            int colorRgb
    ) {
    }
}
