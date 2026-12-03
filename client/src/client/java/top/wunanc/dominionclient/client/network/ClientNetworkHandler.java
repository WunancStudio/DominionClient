package top.wunanc.dominionclient.client.network;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import top.wunanc.dominionclient.DominionClient;
import top.wunanc.dominionclient.client.border.BorderData;
import top.wunanc.dominionclient.client.border.BorderManager;
import top.wunanc.dominionclient.client.border.CrossingGridManager;
import top.wunanc.dominionclient.client.config.ClientConfig;

/**
 * Client side of the handshake and border protocol.
 *
 * <p>Payload handlers are documented by Fabric as running on the render thread, but the state
 * update is still scheduled through {@link Minecraft#execute(Runnable)} so the threading contract is
 * explicit and does not depend on that implementation detail.</p>
 */
@Environment(EnvType.CLIENT)
public final class ClientNetworkHandler {

    private static final int RETRY_INTERVAL_TICKS = 20;
    private static final int MAX_ATTEMPTS = 10;
    private static final int HANDSHAKE_DEADLINE_TICKS = 20 * 15;

    private final ClientConfig config;
    private final BorderManager manager;
    private final CrossingGridManager gridManager;
    private final String modVersion;

    private int ticksSinceJoin;
    private int attempts;
    private boolean welcomed;
    private boolean incompatible;

    public ClientNetworkHandler(ClientConfig config, BorderManager manager, CrossingGridManager gridManager) {
        this.config = config;
        this.manager = manager;
        this.gridManager = gridManager;
        this.modVersion = FabricLoader.getInstance()
                .getModContainer(DominionClient.MOD_ID)
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("dev");
    }

    public void initialize() {
        PayloadTypeRegistry.clientboundPlay().register(RawPayload.TYPE, RawPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RawPayload.TYPE, RawPayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(RawPayload.TYPE, (payload, context) -> {
            byte[] data = payload.data();
            context.client().execute(() -> handle(data));
        });

        ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> client.execute(() -> {
            resetConnectionState();
            manager.reset();
            gridManager.reset();
            sendHello();
        }));

        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
            resetConnectionState();
            manager.reset();
            gridManager.reset();
        }));
    }

    /** Called from the end-of-client-tick event. */
    public void tick(Minecraft client) {
        if (client.player == null || welcomed || incompatible) {
            return;
        }
        ticksSinceJoin++;
        if (ticksSinceJoin > HANDSHAKE_DEADLINE_TICKS || attempts >= MAX_ATTEMPTS) {
            incompatible = true;
            debug("Server did not complete the DominionClient handshake; staying silent.");
            return;
        }
        if (ticksSinceJoin % RETRY_INTERVAL_TICKS == 0) {
            sendHello();
        }
    }

    private void sendHello() {
        if (welcomed || incompatible) {
            return;
        }
        try {
            if (!ClientPlayNetworking.canSend(RawPayload.TYPE)) {
                // The server has not advertised the channel (adapter absent or still starting).
                return;
            }
            ClientPlayNetworking.send(new RawPayload(
                    Protocol.encodeHello(modVersion, Protocol.CLIENT_CAPABILITIES)
            ));
            attempts++;
            debug("Sent HELLO (attempt " + attempts + ", mod " + modVersion + ")");
        } catch (RuntimeException exception) {
            debug("Could not send HELLO: " + exception.getMessage());
        }
    }

    private void handle(byte[] data) {
        try {
            ServerMessage message = Protocol.decodeServer(data);
            switch (message) {
                case ServerMessage.Welcome welcome -> handleWelcome(welcome);
                case ServerMessage.Show show -> {
                    if (welcomed) {
                        manager.show(show.border());
                    }
                }
                case ServerMessage.Hide hide -> manager.hide(hide.borderId());
                case ServerMessage.Sync sync -> {
                    manager.clear();
                    for (BorderData border : sync.borders()) {
                        manager.show(border);
                    }
                    debug("SYNC received with " + sync.borders().size() + " border(s)");
                }
                case ServerMessage.CrossingGrid grid -> gridManager.show(grid.grid());
            }
        } catch (ProtocolException exception) {
            DominionClient.LOGGER.warn("Ignoring invalid DominionClient packet: {}", exception.getMessage());
        } catch (RuntimeException exception) {
            DominionClient.LOGGER.warn("Failed to apply DominionClient packet: {}", exception.getMessage());
        }
    }

    private void handleWelcome(ServerMessage.Welcome welcome) {
        if (welcome.status() == Protocol.STATUS_OK) {
            welcomed = true;
            debug("Handshake accepted by server " + welcome.serverVersion());
        } else {
            incompatible = true;
            DominionClient.LOGGER.warn("Server rejected DominionClient protocol v{} (server {}, status {})",
                    Protocol.VERSION, welcome.serverVersion(), welcome.status());
        }
    }

    private void resetConnectionState() {
        ticksSinceJoin = 0;
        attempts = 0;
        welcomed = false;
        incompatible = false;
    }

    private void debug(String message) {
        if (config.debug) {
            DominionClient.LOGGER.info("[network] {}", message);
        }
    }
}
