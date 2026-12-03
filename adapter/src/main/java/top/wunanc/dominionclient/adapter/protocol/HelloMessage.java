package top.wunanc.dominionclient.adapter.protocol;

/**
 * Body of a HELLO message sent by the client mod.
 *
 * @param clientVersion  human readable mod version, never used for logic
 * @param capabilities   bit set of {@code Protocol.CAPABILITY_*}
 */
public record HelloMessage(String clientVersion, int capabilities) {
}
