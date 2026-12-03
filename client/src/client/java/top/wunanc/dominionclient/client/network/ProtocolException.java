package top.wunanc.dominionclient.client.network;

/**
 * Thrown when an incoming packet does not match the DominionClient protocol.
 */
public class ProtocolException extends Exception {
    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
