package top.wunanc.dominionclient.adapter.command;

import cn.lunadeer.dominion.api.dtos.DominionDTO;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import top.wunanc.dominionclient.adapter.config.AdapterConfig;
import top.wunanc.dominionclient.adapter.dominion.DominionHook;
import top.wunanc.dominionclient.adapter.network.ClientChannel;

import java.util.Locale;

/**
 * Detects Dominion's {@code /dom info} command and shows the same dominion to the mod client.
 *
 * <p>Dominion's {@code /dom info} describes the dominion at the sender's current location and has no
 * target argument. The adapter therefore observes the command, lets Dominion execute it normally,
 * and one tick later resolves the location with the public API. This avoids depending on Dominion
 * command classes and keeps the vanilla output unchanged.</p>
 *
 * <p>The command is intentionally <em>not</em> cancelled: players without the mod, and players
 * without the mod's channel, must see exactly the normal Dominion behavior.</p>
 */
public final class DomInfoListener implements Listener {

    private static final String DEFAULT_PERMISSION = "dominion.default";

    private final JavaPlugin plugin;
    private final AdapterConfig config;
    private final DominionHook dominion;
    private final ClientChannel channel;

    public DomInfoListener(JavaPlugin plugin, AdapterConfig config, DominionHook dominion, ClientChannel channel) {
        this.plugin = plugin;
        this.config = config;
        this.dominion = dominion;
        this.channel = channel;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (!config.showOnDomInfo()) {
            return;
        }

        Player player = event.getPlayer();
        if (!channel.isHandshaken(player) || !isDomInfo(event.getMessage())) {
            return;
        }
        if (!player.hasPermission(DEFAULT_PERMISSION)) {
            // Dominion would refuse the command; do not add a border for a command that did nothing.
            return;
        }

        // Resolve the target after Dominion has processed the command. /dom info uses the player's
        // current location, so the next tick is the earliest point where the output is complete.
        // EntityScheduler follows the player across region/thread changes on Folia and is internally
        // mapped to the main thread on regular Paper.
        try {
            player.getScheduler().runDelayed(plugin, task -> {
                if (!player.isOnline() || !channel.isHandshaken(player)) {
                    return;
                }
                DominionDTO target = dominion.getDominionAt(player);
                if (target != null) {
                    channel.showBorder(player, target, true);
                } else {
                    // /dom info outside a dominion reports "no dominion"; clear any stale border so
                    // the client matches the command output.
                    channel.hideBorder(player);
                }
            }, null, 1L);
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not schedule /dom info border for "
                    + player.getName() + ": " + exception.getMessage());
        }
    }

    /**
     * Returns true for {@code /dom info}, {@code /dominion info}, namespaced variants such as
     * {@code /dominion:dom info}, and extra arguments after {@code info}.
     */
    static boolean isDomInfo(String rawMessage) {
        if (rawMessage == null) {
            return false;
        }
        String message = rawMessage.trim();
        if (!message.startsWith("/")) {
            return false;
        }
        String withoutSlash = message.substring(1).trim();
        if (withoutSlash.isEmpty()) {
            return false;
        }
        String[] parts = withoutSlash.split("\\s+");
        if (parts.length < 2) {
            return false;
        }

        String root = parts[0].toLowerCase(Locale.ROOT);
        int namespaceSeparator = root.indexOf(':');
        if (namespaceSeparator >= 0) {
            root = root.substring(namespaceSeparator + 1);
        }

        return ("dom".equals(root) || "dominion".equals(root))
                && "info".equalsIgnoreCase(parts[1]);
    }
}
