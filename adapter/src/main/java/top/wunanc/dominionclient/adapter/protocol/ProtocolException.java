package top.wunanc.dominionclient.adapter.protocol;

/**
 * Thrown when an incoming plugin message is not a valid protocol message.
 */
public class ProtocolException extends Exception {
    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}
