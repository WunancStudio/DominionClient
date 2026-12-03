package top.wunanc.dominionclient.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import top.wunanc.dominionclient.DominionClient;
import top.wunanc.dominionclient.client.border.BorderManager;
import top.wunanc.dominionclient.client.border.BorderRenderer;
import top.wunanc.dominionclient.client.border.CrossingGridManager;
import top.wunanc.dominionclient.client.border.CrossingGridRenderer;
import top.wunanc.dominionclient.client.config.ClientConfig;
import top.wunanc.dominionclient.client.network.ClientNetworkHandler;

/**
 * Client entrypoint: config, networking, animation ticking and world rendering registration.
 */
public final class DominionClientClient implements ClientModInitializer {

    private ClientConfig config;
    private BorderManager borderManager;
    private CrossingGridManager gridManager;
    private ClientNetworkHandler networkHandler;

    @Override
    public void onInitializeClient() {
        config = ClientConfig.load();
        borderManager = new BorderManager(config);
        gridManager = new CrossingGridManager(config);
        networkHandler = new ClientNetworkHandler(config, borderManager, gridManager);
        networkHandler.initialize();

        BorderRenderer borderRenderer = new BorderRenderer(config, borderManager);
        CrossingGridRenderer gridRenderer = new CrossingGridRenderer(config, gridManager);
        LevelRenderEvents.BEFORE_GIZMOS.register(borderRenderer::render);
        LevelRenderEvents.BEFORE_GIZMOS.register(gridRenderer::render);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            borderManager.tick(client.level);
            gridManager.tick(client.level);
            networkHandler.tick(client);
        });

        DominionClient.LOGGER.info("DominionClient initialized (client-only, protocol v{})",
                top.wunanc.dominionclient.client.network.Protocol.VERSION);
    }
}
