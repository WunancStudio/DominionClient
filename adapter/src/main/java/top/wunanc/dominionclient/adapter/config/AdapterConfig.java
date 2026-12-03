package top.wunanc.dominionclient.adapter.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import top.wunanc.dominionclient.adapter.protocol.Protocol;

import java.util.Locale;

/**
 * Immutable snapshot of {@code config.yml}.
 */
public final class AdapterConfig {

    private static final int DEFAULT_COLOR = 0x00B4FF;

    private final boolean showOnCrossing;
    private final boolean showOnDomInfo;
    private final boolean respectShowBorderFlag;
    private final int durationMillis;
    private final int fadeInMillis;
    private final int fadeOutMillis;
    private final int gridDurationMillis;
    private final int gridFadeMillis;
    private final int fallbackColorRgb;
    private final boolean debug;

    private AdapterConfig(
            boolean showOnCrossing,
            boolean showOnDomInfo,
            boolean respectShowBorderFlag,
            int durationMillis,
            int fadeInMillis,
            int fadeOutMillis,
            int gridDurationMillis,
            int gridFadeMillis,
            int fallbackColorRgb,
            boolean debug
    ) {
        this.showOnCrossing = showOnCrossing;
        this.showOnDomInfo = showOnDomInfo;
        this.respectShowBorderFlag = respectShowBorderFlag;
        this.durationMillis = durationMillis;
        this.fadeInMillis = fadeInMillis;
        this.fadeOutMillis = fadeOutMillis;
        this.gridDurationMillis = gridDurationMillis;
        this.gridFadeMillis = gridFadeMillis;
        this.fallbackColorRgb = fallbackColorRgb;
        this.debug = debug;
    }

    public static AdapterConfig load(JavaPlugin plugin) {
        FileConfiguration config = plugin.getConfig();
        return new AdapterConfig(
                config.getBoolean("show-on-crossing", true),
                config.getBoolean("show-on-dom-info", true),
                config.getBoolean("respect-show-border-flag", true),
                clamp(config.getInt("border-duration-seconds", 10), 0, Protocol.MAX_DURATION_MILLIS / 1000) * 1000,
                clamp(config.getInt("fade-in-millis", 250), 0, Protocol.MAX_FADE_MILLIS),
                clamp(config.getInt("fade-out-millis", 750), 0, Protocol.MAX_FADE_MILLIS),
                clamp(config.getInt("crossing-grid-duration-millis", 1200), 100, Protocol.MAX_DURATION_MILLIS),
                clamp(config.getInt("crossing-grid-fade-millis", 600), 0, Protocol.MAX_FADE_MILLIS),
                parseColor(plugin, config.getString("fallback-color", "#00B4FF")),
                config.getBoolean("debug", false)
        );
    }

    public boolean showOnCrossing() {
        return showOnCrossing;
    }

    public boolean showOnDomInfo() {
        return showOnDomInfo;
    }

    public boolean respectShowBorderFlag() {
        return respectShowBorderFlag;
    }

    public int durationMillis() {
        return durationMillis;
    }

    public int fadeInMillis() {
        return fadeInMillis;
    }

    public int fadeOutMillis() {
        return fadeOutMillis;
    }

    public int gridDurationMillis() {
        return gridDurationMillis;
    }

    public int gridFadeMillis() {
        return gridFadeMillis;
    }

    public int fallbackColorRgb() {
        return fallbackColorRgb;
    }

    public boolean debug() {
        return debug;
    }

    private static int parseColor(JavaPlugin plugin, String raw) {
        if (raw == null) {
            return DEFAULT_COLOR;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        try {
            return Integer.parseInt(value, 16) & 0xFFFFFF;
        } catch (NumberFormatException exception) {
            plugin.getLogger().warning("Invalid fallback-color '" + raw + "', using #00B4FF");
            return DEFAULT_COLOR;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT,
                "AdapterConfig{crossing=%s, domInfo=%s, respectFlag=%s, durationMs=%d, fadeIn=%d, fadeOut=%d, "
                        + "gridDuration=%d, gridFade=%d, color=#%06X, debug=%s}",
                showOnCrossing, showOnDomInfo, respectShowBorderFlag, durationMillis, fadeInMillis,
                fadeOutMillis, gridDurationMillis, gridFadeMillis, fallbackColorRgb, debug);
    }
}
