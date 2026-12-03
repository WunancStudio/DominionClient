package top.wunanc.dominionclient.client.border;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import top.wunanc.dominionclient.client.config.ClientConfig;

import java.util.Objects;

/**
 * Holds the transient 3x3 grid shown after crossing a dominion boundary. It is independent from the
 * persistent border so it can outlive a HIDE_BORDER (leaving the claim).
 */
public final class CrossingGridManager {

    private static final float MIN_VISIBLE_ALPHA = 0.002F;

    private final ClientConfig config;
    private CrossingGridData current;
    private BorderAnimation animation;
    private Identifier lastDimension;
    private boolean dimensionInitialized;

    public CrossingGridManager(ClientConfig config) {
        this.config = config;
    }

    public void show(CrossingGridData data) {
        if (!config.showCrossingGrid) {
            return;
        }
        long now = BorderManager.now();
        current = withConfiguredColor(data);
        animation = new BorderAnimation();
        // No fade-in: the grid appears immediately at the crossing plane, then fades out.
        animation.show(now, current.durationMillis(), 0, current.fadeOutMillis(), 1.0F);
    }

    public void tick(ClientLevel level) {
        Identifier dimension = level == null ? null : level.dimension().identifier();
        if (!dimensionInitialized) {
            lastDimension = dimension;
            dimensionInitialized = true;
        } else if (!Objects.equals(lastDimension, dimension)) {
            lastDimension = dimension;
            clear();
        }
        if (current != null && animation != null && animation.isFinished(BorderManager.now())) {
            clear();
        }
    }

    public void clear() {
        current = null;
        animation = null;
    }

    public void reset() {
        clear();
        lastDimension = null;
        dimensionInitialized = false;
    }

    public Snapshot snapshot() {
        if (current == null || animation == null) {
            return null;
        }
        float alpha = animation.alpha(BorderManager.now());
        if (alpha <= MIN_VISIBLE_ALPHA) {
            return null;
        }
        return new Snapshot(current, alpha);
    }

    private CrossingGridData withConfiguredColor(CrossingGridData data) {
        if (config.useServerColor) {
            return data;
        }
        return new CrossingGridData(
                data.dimension(),
                data.face(),
                data.plane(),
                data.centerX(),
                data.centerY(),
                data.centerZ(),
                data.cells(),
                config.fallbackColorRgb(),
                data.durationMillis(),
                data.fadeOutMillis()
        );
    }

    public record Snapshot(CrossingGridData data, float alpha) {
    }
}
