package top.wunanc.dominionclient.client.network;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import top.wunanc.dominionclient.DominionClient;

/**
 * A single custom payload type carrying the raw DominionClient protocol envelope.
 *
 * <p>Using one payload type keeps registration simple and lets the protocol layer own version
 * checking. The body is capped at 4096 bytes; real border messages are under 100 bytes.</p>
 */
public final class RawPayload implements CustomPacketPayload {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(DominionClient.MOD_ID, "main");
    public static final CustomPacketPayload.Type<RawPayload> TYPE = new CustomPacketPayload.Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, RawPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data),
            buffer -> {
                int readable = buffer.readableBytes();
                if (readable < 0 || readable > 4096) {
                    throw new DecoderException("DominionClient payload too large: " + readable);
                }
                byte[] data = new byte[readable];
                buffer.readBytes(data);
                return new RawPayload(data);
            }
    );

    private final byte[] data;

    public RawPayload(byte[] data) {
        this.data = data.clone();
    }

    public byte[] data() {
        return data.clone();
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
