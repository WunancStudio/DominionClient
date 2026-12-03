package top.wunanc.dominionclient.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import top.wunanc.dominionclient.DominionClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Small JSON client configuration. Minecraft already bundles Gson, so no extra dependency is
 * needed and the file remains human editable.
 */
public final class ClientConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int DEFAULT_COLOR = 0x00B4FF;

    /** Use the color sent by the server (the Dominion map color). */
    public boolean useServerColor = true;

    /** Fallback color when the server color is unavailable, in {@code #RRGGBB} form. */
    public String fallbackColor = "#00B4FF";

    /** OpenGL line width in pixels, clamped to 1..8. */
    public float lineWidth = 2.0F;

    /** Borders whose nearest point is farther than this many blocks are skipped. */
    public int maxRenderDistance = 512;

    /** Draw the four edges at the minimum Y and the four edges at the maximum Y. */
    public boolean renderTopAndBottom = true;

    /** Draw the four vertical corner edges. */
    public boolean renderVerticalEdges = true;

    /** Verbose logging for protocol and rendering diagnostics. */
    public boolean debug = false;

    private transient int fallbackColorRgb = DEFAULT_COLOR;

    public static ClientConfig load() {
        Path path = configPath();
        ClientConfig config = new ClientConfig();
        if (!Files.exists(path)) {
            config.sanitize();
            config.save(path);
            return config;
        }

        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            ClientConfig loaded = GSON.fromJson(json, ClientConfig.class);
            if (loaded == null) {
                loaded = config;
            }
            loaded.sanitize();
            loaded.save(path);
            return loaded;
        } catch (Exception exception) {
            DominionClient.LOGGER.warn("Could not read {}, using defaults: {}", path, exception.getMessage());
            config.sanitize();
            return config;
        }
    }

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("dominionclient.json");
    }

    private void sanitize() {
        if (fallbackColor == null || fallbackColor.isBlank()) {
            fallbackColor = "#00B4FF";
        }
        if (Float.isNaN(lineWidth)) {
            lineWidth = 2.0F;
        } else if (lineWidth < 1.0F || lineWidth > 8.0F) {
            lineWidth = Math.max(1.0F, Math.min(8.0F, lineWidth));
        }
        if (maxRenderDistance < 16) {
            maxRenderDistance = 16;
        } else if (maxRenderDistance > 2048) {
            maxRenderDistance = 2048;
        }
        fallbackColorRgb = parseColor(fallbackColor);
    }

    private void save(Path path) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this) + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            DominionClient.LOGGER.warn("Could not write {}: {}", path, exception.getMessage());
        }
    }

    public int fallbackColorRgb() {
        return fallbackColorRgb;
    }

    private static int parseColor(String value) {
        String raw = value.trim();
        if (raw.startsWith("#")) {
            raw = raw.substring(1);
        }
        try {
            return Integer.parseInt(raw, 16) & 0xFFFFFF;
        } catch (NumberFormatException exception) {
            DominionClient.LOGGER.warn("Invalid fallbackColor '{}', using #00B4FF", value);
            return DEFAULT_COLOR;
        }
    }
}
