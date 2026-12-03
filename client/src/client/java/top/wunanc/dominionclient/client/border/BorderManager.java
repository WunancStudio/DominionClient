package top.wunanc.dominionclient.client.border;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import top.wunanc.dominionclient.DominionClient;
import top.wunanc.dominionclient.client.config.ClientConfig;

import java.util.Objects;

/**
 * Holds the border currently shown to this client and its animation.
 *
 * <p>All entry points are called from the client thread (network payload handlers and client
 * ticks); the renderer only takes an immutable {@link Snapshot}. No level, entity or render object
 * is kept in the snapshot, which keeps the render phase free of client-world access.</p>
 */
public final class BorderManager {

    private static final float MIN_VISIBLE_ALPHA = 0.002F;

    private final ClientConfig config;
    private BorderData current;
    private BorderAnimation animation;
    private Identifier lastDimension;
    private boolean dimensionInitialized;

    public BorderManager(ClientConfig config) {
        this.config = config;
    }

    /** Monotonic clock in milliseconds; wall-clock changes must not affect animations. */
    public static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public void show(BorderData data) {
        BorderData effective = withConfiguredColor(data);
        long now = now();
        float previousAlpha = animation == null ? 0.0F : animation.alpha(now);

        if (current != null && animation != null && !animation.isHiding() && current.sameGeometry(effective)) {
            // /dom info while the same border is visible: extend it instead of restarting the fade.
            animation.refresh(now, effective.durationMillis());
            current = effective;
            debug("Refreshed border " + effective.id());
            return;
        }

        current = effective;
        animation = new BorderAnimation();
        // If a new border replaces a fading one, continue from its alpha to avoid a flash.
        animation.show(now, effective.durationMillis(), effective.fadeInMillis(), effective.fadeOutMillis(), previousAlpha);
        debug("Showing border " + effective.id() + " in " + effective.dimension()
                + " [" + effective.minX() + "," + effective.minY() + "," + effective.minZ()
                + "]..[" + effective.maxX() + "," + effective.maxY() + "," + effective.maxZ() + "]");
    }

    /** Hides the matching border, or every border when {@code id == 0}. */
    public void hide(long id) {
        if (current == null || animation == null) {
            return;
        }
        if (id != 0L && id != current.id()) {
            return;
        }
        animation.hide(now());
        debug("Hiding border " + current.id());
    }

    /** Immediately removes the border (disconnect, world change). */
    public void clear() {
        current = null;
        animation = null;
    }

    /** Clears state when leaving a server so a later connection cannot inherit stale data. */
    public void reset() {
        clear();
        lastDimension = null;
        dimensionInitialized = false;
    }

    public void tick(ClientLevel level) {
        Identifier dimension = level == null ? null : level.dimension().identifier();
        if (!dimensionInitialized) {
            lastDimension = dimension;
            dimensionInitialized = true;
        } else if (!Objects.equals(lastDimension, dimension)) {
            // The server also sends HIDE on a world change, but the client must not render a border
            // that belongs to another dimension if the packet arrives late.
            lastDimension = dimension;
            clear();
        }

        if (current != null && animation != null && animation.isFinished(now())) {
            clear();
        }
    }

    public Snapshot snapshot() {
        if (current == null || animation == null) {
            return null;
        }
        float alpha = animation.alpha(now());
        if (alpha <= MIN_VISIBLE_ALPHA) {
            return null;
        }
        return new Snapshot(current, alpha);
    }

    private BorderData withConfiguredColor(BorderData data) {
        if (config.useServerColor) {
            return data;
        }
        return new BorderData(
                data.id(),
                data.dimension(),
                data.minX(), data.minY(), data.minZ(),
                data.maxX(), data.maxY(), data.maxZ(),
                config.fallbackColorRgb(),
                data.durationMillis(),
                data.fadeInMillis(),
                data.fadeOutMillis(),
                data.style()
        );
    }

    private void debug(String message) {
        if (config.debug) {
            DominionClient.LOGGER.info("[border] {}", message);
        }
    }

    /** Immutable data required for one frame. */
    public record Snapshot(BorderData data, float alpha) {
    }
}
