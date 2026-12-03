package top.wunanc.dominionclient.adapter;

import cn.lunadeer.dominion.api.DominionAPI;
import org.bukkit.plugin.java.JavaPlugin;
import top.wunanc.dominionclient.adapter.command.DomInfoListener;
import top.wunanc.dominionclient.adapter.config.AdapterConfig;
import top.wunanc.dominionclient.adapter.dominion.DominionEventListener;
import top.wunanc.dominionclient.adapter.dominion.DominionHook;
import top.wunanc.dominionclient.adapter.network.ClientChannel;
import top.wunanc.dominionclient.adapter.protocol.Protocol;

/**
 * Server-side bridge between Dominion and the optional DominionClient Fabric mod.
 *
 * <p>The adapter is completely optional from a player's point of view: it does nothing to players
 * that never send a HELLO handshake, and it never changes Dominion's own rendering for them.</p>
 */
public final class DominionClientPlugin extends JavaPlugin {

    private ClientChannel channel;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        AdapterConfig config = AdapterConfig.load(this);

        if (!getServer().getPluginManager().isPluginEnabled("Dominion")) {
            getLogger().severe("Dominion is not enabled; DominionClient Adapter will disable itself.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        DominionAPI api = DominionAPI.getInstance();
        if (api == null) {
            getLogger().severe("DominionAPI is not initialized; DominionClient Adapter will disable itself.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        DominionHook dominion = new DominionHook(api);
        channel = new ClientChannel(this, config, dominion);

        getServer().getMessenger().registerOutgoingPluginChannel(this, ClientChannel.CHANNEL);
        getServer().getMessenger().registerIncomingPluginChannel(this, ClientChannel.CHANNEL, channel);

        getServer().getPluginManager().registerEvents(channel, this);
        getServer().getPluginManager().registerEvents(new DominionEventListener(channel, config), this);
        getServer().getPluginManager().registerEvents(new DomInfoListener(this, config, dominion, channel), this);

        getLogger().info("DominionClient Adapter enabled (protocol v" + Protocol.VERSION
                + ", channel " + ClientChannel.CHANNEL + ").");
        if (config.debug()) {
            getLogger().info(config.toString());
        }
    }

    @Override
    public void onDisable() {
        if (channel != null) {
            // Send HIDE before unregistering the channel so no client keeps a stale border.
            channel.shutdown();
            getServer().getMessenger().unregisterIncomingPluginChannel(this, ClientChannel.CHANNEL);
            getServer().getMessenger().unregisterOutgoingPluginChannel(this, ClientChannel.CHANNEL);
            channel = null;
        }
    }
}
