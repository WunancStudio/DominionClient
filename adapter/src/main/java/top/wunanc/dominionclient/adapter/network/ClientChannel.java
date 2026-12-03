package top.wunanc.dominionclient.adapter.network;

import cn.lunadeer.dominion.api.dtos.DominionDTO;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import top.wunanc.dominionclient.adapter.config.AdapterConfig;
import top.wunanc.dominionclient.adapter.dominion.DominionHook;
import top.wunanc.dominionclient.adapter.protocol.BorderMessage;
import top.wunanc.dominionclient.adapter.protocol.CrossingGridMessage;
import top.wunanc.dominionclient.adapter.protocol.HelloMessage;
import top.wunanc.dominionclient.adapter.protocol.Protocol;
import top.wunanc.dominionclient.adapter.protocol.ProtocolException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the {@code dominionclient:main} plugin-message channel and the per-player handshake state.
 *
 * <p>Messages are only ever sent to players that completed a valid HELLO handshake. Bukkit plugin
 * messages are limited to 32767 bytes and run on the server thread, so the tiny fixed-size protocol
 * used here cannot block or exhaust a connection.</p>
 */
public final class ClientChannel implements PluginMessageListener, Listener {

    /** Namespaced channel shared by the adapter and the Fabric mod. */
    public static final String CHANNEL = "dominionclient:main";

    private static final int CAPABILITIES = Protocol.CAPABILITY_WIREFRAME_3D | Protocol.CAPABILITY_FADE;
    private static final long REFRESH_THROTTLE_MILLIS = 200L;

    private final JavaPlugin plugin;
    private final AdapterConfig config;
    private final DominionHook dominion;
    private final String serverVersion;
    private final Map<UUID, ClientSession> sessions = new ConcurrentHashMap<>();

    public ClientChannel(JavaPlugin plugin, AdapterConfig config, DominionHook dominion) {
        this.plugin = plugin;
        this.config = config;
        this.dominion = dominion;
        this.serverVersion = plugin.getDescription().getVersion();
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        if (!CHANNEL.equals(channel)) {
            return;
        }
        try {
            int remoteVersion = Protocol.readVersion(data);
            if (remoteVersion != Protocol.VERSION) {
                debug("Rejected " + player.getName() + " with protocol " + remoteVersion);
                runOnPlayer(player, () -> sendWelcome(player, Protocol.STATUS_VERSION_MISMATCH));
                return;
            }

            HelloMessage hello = Protocol.decodeHello(data);
            // On Folia the packet may be handled outside the player's ticking region. Decoding is
            // pure and can stay here, but session mutation and the reply are scheduled on the
            // player's EntityScheduler. On Paper this maps to the main thread.
            runOnPlayer(player, () -> completeHandshake(player, hello));
        } catch (ProtocolException exception) {
            debug("Ignoring malformed plugin message from " + player.getName() + ": " + exception.getMessage());
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Failed to handle DominionClient handshake from "
                    + player.getName() + ": " + exception.getMessage());
        }
    }

    private void completeHandshake(Player player, HelloMessage hello) {
        if (!player.isOnline()) {
            return;
        }
        ClientSession session = new ClientSession(player.getName());
        session.markHandshaken(Protocol.VERSION, hello.clientVersion());
        sessions.put(player.getUniqueId(), session);
        debug("Handshake from " + player.getName() + " (mod " + hello.clientVersion()
                + ", capabilities " + hello.capabilities() + ")");

        sendWelcome(player, Protocol.STATUS_OK);
        // A fresh client starts with no border. SYNC makes reconnects/reloads deterministic.
        sendSync(player, List.of());
    }

    /**
     * Runs an action on the player's region thread. This is a no-op wrapper on regular Paper and
     * the required thread hand-off on Folia.
     */
    private void runOnPlayer(Player player, Runnable action) {
        if (!player.isOnline()) {
            return;
        }
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            action.run();
            return;
        }
        try {
            player.getScheduler().run(plugin, task -> action.run(), null);
        } catch (RuntimeException exception) {
            debug("Could not schedule player task for " + player.getName() + ": " + exception.getMessage());
        }
    }

    /**
     * Shows a dominion border to one player.
     *
     * @param refresh when true, an identical border is re-sent (used by {@code /dom info}); otherwise
     *                identical data is suppressed
     */
    public void showBorder(Player player, DominionDTO target, boolean refresh) {
        ClientSession session = sessions.get(player.getUniqueId());
        if (session == null || !session.isHandshaken()) {
            return;
        }
        if (config.respectShowBorderFlag() && !dominion.isBorderEnabled(target)) {
            hideBorder(player);
            return;
        }

        long now = System.currentTimeMillis();
        if (refresh && now - session.lastMessageAtMillis() < REFRESH_THROTTLE_MILLIS) {
            return;
        }

        // Build once with a provisional id so the duplicate key includes the exact color sent.
        long probeId = session.currentBorderId() > 0 ? session.currentBorderId() : 1L;
        BorderMessage probe = dominion.createBorder(target, probeId, config);
        if (probe == null) {
            debug("Dominion " + target.getId() + " has no usable world/bounds");
            hideBorder(player);
            return;
        }

        ClientSession.BorderKey key = new ClientSession.BorderKey(
                target.getId(),
                probe.dimension(),
                probe.minX(),
                probe.minY(),
                probe.minZ(),
                probe.maxX(),
                probe.maxY(),
                probe.maxZ(),
                probe.colorRgb()
        );

        boolean sameAsCurrent = key.equals(session.currentBorderKey());
        if (!refresh && sameAsCurrent) {
            return;
        }

        long borderId = sameAsCurrent && session.currentBorderId() > 0
                ? session.currentBorderId()
                : session.allocateBorderId();
        BorderMessage border = probe.id() == borderId ? probe : probe.withId(borderId);

        send(player, Protocol.encodeShowBorder(border));
        session.rememberBorder(borderId, key);
        session.markMessageSent(now);
        debug("SHOW_BORDER id=" + borderId + " -> " + player.getName() + " dominion=" + target.getName()
                + " " + border.dimension() + " [" + border.minX() + "," + border.minY() + "," + border.minZ()
                + "]..[" + border.maxX() + "," + border.maxY() + "," + border.maxZ() + "]");
    }

    /**
     * Sends the transient 3x3 crossing grid for the wall the player just crossed.
     */
    public void sendCrossingGrid(Player player, DominionDTO target) {
        ClientSession session = sessions.get(player.getUniqueId());
        if (session == null || !session.isHandshaken()) {
            return;
        }
        if (config.respectShowBorderFlag() && !dominion.isBorderEnabled(target)) {
            return;
        }
        CrossingGridMessage grid = dominion.createCrossingGrid(target, player, config);
        if (grid == null) {
            return;
        }
        send(player, Protocol.encodeCrossingGrid(grid));
        debug("CROSSING_GRID -> " + player.getName() + " " + grid.dimension()
                + " face=" + grid.face() + " plane=" + grid.plane()
                + " center=" + grid.centerX() + "," + grid.centerY() + "," + grid.centerZ());
    }

    /**
     * Removes the border from one mod client. Safe to call for vanilla players and for players that
     * never completed a handshake.
     */
    public void hideBorder(Player player) {
        ClientSession session = sessions.get(player.getUniqueId());
        if (session == null || !session.isHandshaken()) {
            return;
        }
        send(player, Protocol.encodeHideBorder(Protocol.ALL_BORDERS));
        session.clearBorderState();
        session.markMessageSent(System.currentTimeMillis());
        debug("HIDE_BORDER -> " + player.getName());
    }

    public boolean isHandshaken(Player player) {
        ClientSession session = sessions.get(player.getUniqueId());
        return session != null && session.isHandshaken();
    }

    private void sendWelcome(Player player, byte status) {
        send(player, Protocol.encodeWelcome(status, serverVersion, CAPABILITIES));
        debug("WELCOME status=" + status + " -> " + player.getName());
    }

    private void sendSync(Player player, List<BorderMessage> borders) {
        send(player, Protocol.encodeSyncBorder(borders));
    }

    private void send(Player player, byte[] payload) {
        if (!player.isOnline()) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(player)) {
            // Folia: never write to a player from another region thread.
            runOnPlayer(player, () -> sendNow(player, payload));
            return;
        }
        sendNow(player, payload);
    }

    private void sendNow(Player player, byte[] payload) {
        if (!player.isOnline()) {
            return;
        }
        try {
            player.sendPluginMessage(plugin, CHANNEL, payload);
        } catch (RuntimeException exception) {
            debug("Could not send to " + player.getName() + ": " + exception.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        ClientSession removed = sessions.remove(event.getPlayer().getUniqueId());
        if (removed != null) {
            debug("Session removed for " + removed.playerName());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        // The client independently drops borders from another dimension, but hiding explicitly keeps
        // the server and client state in sync when the player returns later.
        hideBorder(event.getPlayer());
    }

    public void shutdown() {
        // Do not leave a border on mod clients when the plugin is disabled or the server reloads.
        for (UUID playerId : sessions.keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                send(player, Protocol.encodeHideBorder(Protocol.ALL_BORDERS));
            }
        }
        sessions.clear();
    }

    private void debug(String message) {
        if (config.debug()) {
            plugin.getLogger().info("[debug] " + message);
        }
    }
}
