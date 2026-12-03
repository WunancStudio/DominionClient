package top.wunanc.dominionclient.adapter.dominion;

import cn.lunadeer.dominion.api.DominionAPI;
import cn.lunadeer.dominion.api.dtos.CuboidDTO;
import cn.lunadeer.dominion.api.dtos.DominionDTO;
import cn.lunadeer.dominion.api.dtos.flag.Flags;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import top.wunanc.dominionclient.adapter.config.AdapterConfig;
import top.wunanc.dominionclient.adapter.protocol.BorderMessage;
import top.wunanc.dominionclient.adapter.protocol.Protocol;

/**
 * Thin, defensive wrapper around the public DominionAPI.
 *
 * <p>Only documented API methods are used. No Dominion internal class, reflection or NMS access is
 * involved, so the adapter keeps working when Dominion changes its implementation.</p>
 */
public final class DominionHook {

    private final DominionAPI api;

    public DominionHook(DominionAPI api) {
        this.api = api;
    }

    /**
     * Returns the dominion at the player's current location, or {@code null} when the player is in
     * wilderness. This is the same lookup Dominion's {@code /dom info} performs.
     */
    public DominionDTO getDominionAt(Player player) {
        return api.getDominion(player.getLocation());
    }

    /**
     * Mirrors Dominion's per-dominion {@code show_border} environment flag. The flag is a property
     * of the dominion, not of the player; this method only decides whether the custom border should
     * be offered for that dominion.
     */
    public boolean isBorderEnabled(DominionDTO dominion) {
        try {
            return dominion.getEnvFlagValue(Flags.SHOW_BORDER);
        } catch (RuntimeException exception) {
            // A removed/renamed flag should not break the whole integration.
            return true;
        }
    }

    /**
     * Converts a Dominion into the minimal border description sent to the client.
     *
     * @return the border, or {@code null} when the dominion has no loaded world or its bounds are
     *         outside the range the protocol can safely represent
     */
    public BorderMessage createBorder(DominionDTO dominion, long borderId, AdapterConfig config) {
        World world = dominion.getWorld();
        if (world == null) {
            return null;
        }
        CuboidDTO cuboid = dominion.getCuboid();
        if (!isSafeCuboid(cuboid)) {
            return null;
        }

        NamespacedKey key = world.getKey();
        String dimension = key.getNamespace() + ":" + key.getKey();

        return new BorderMessage(
                borderId,
                dimension,
                cuboid.x1(),
                cuboid.y1(),
                cuboid.z1(),
                cuboid.x2(),
                cuboid.y2(),
                cuboid.z2(),
                colorOf(dominion, config),
                config.durationMillis(),
                config.fadeInMillis(),
                config.fadeOutMillis(),
                0
        );
    }

    private static int colorOf(DominionDTO dominion, AdapterConfig config) {
        try {
            int red = dominion.getColorR() & 0xFF;
            int green = dominion.getColorG() & 0xFF;
            int blue = dominion.getColorB() & 0xFF;
            return (red << 16) | (green << 8) | blue;
        } catch (RuntimeException exception) {
            return config.fallbackColorRgb();
        }
    }

    private static boolean isSafeCuboid(CuboidDTO cuboid) {
        return isSafeXZ(cuboid.x1()) && isSafeXZ(cuboid.x2())
                && isSafeXZ(cuboid.z1()) && isSafeXZ(cuboid.z2())
                && isSafeY(cuboid.y1()) && isSafeY(cuboid.y2());
    }

    private static boolean isSafeXZ(int value) {
        return value >= -Protocol.MAX_COORDINATE && value <= Protocol.MAX_COORDINATE;
    }

    private static boolean isSafeY(int value) {
        return value >= -Protocol.MAX_Y && value <= Protocol.MAX_Y;
    }
}
