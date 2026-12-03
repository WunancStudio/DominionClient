package top.wunanc.dominionclient.client.border;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import top.wunanc.dominionclient.client.config.ClientConfig;

/**
 * Draws the persistent territory border using Minecraft's gizmo API, the same primitive family used
 * by the F3+G chunk border renderer.
 *
 * <p>Gizmos are collected during {@code LevelRenderEvents.BEFORE_GIZMOS}, immediately before vanilla
 * finalises its gizmo collection, and are submitted through the normal frame graph. Using the gizmo
 * line renderer gives the same thick, depth-tested lines as F3+G instead of the very thin custom line
 * geometry used in the previous version.</p>
 *
 * <p>The 12 box edges use the configured width (default 4 px). Optional vertical guides every 16
 * blocks along the four walls provide the chunk-grid appearance without exploding the number of
 * primitives for large domains.</p>
 */
public final class BorderRenderer {

    private static final int CHUNK_SIZE = 16;
    private static final int MAX_GUIDES = 256;
    private static final int GUIDE_ALPHA = 70;

    private final ClientConfig config;
    private final BorderManager manager;

    public BorderRenderer(ClientConfig config, BorderManager manager) {
        this.config = config;
        this.manager = manager;
    }

    public void render(LevelRenderContext context) {
        BorderManager.Snapshot snapshot = manager.snapshot();
        if (snapshot == null) {
            return;
        }

        BorderData border = snapshot.data();
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.level.dimension().identifier().equals(border.dimension())) {
            return;
        }

        CameraRenderState camera = context.levelState().cameraRenderState;
        if (camera == null) {
            return;
        }
        Vec3 cameraPos = camera.pos;
        double maxDistance = config.maxRenderDistance;
        if (border.distanceSquaredTo(cameraPos.x(), cameraPos.y(), cameraPos.z()) > maxDistance * maxDistance) {
            return;
        }

        if (border.style() != BorderStyle.WIREFRAME_3D) {
            return;
        }

        int alpha = Math.max(0, Math.min(255, Math.round(snapshot.alpha() * 255.0F)));
        if (alpha == 0) {
            return;
        }
        int color = (alpha << 24) | (border.colorRgb() & 0xFFFFFF);

        drawEdges(border, color);
        if (config.showChunkGuides) {
            drawChunkGuides(border, alpha);
        }
    }

    private void drawEdges(BorderData border, int color) {
        double x1 = border.minX();
        double y1 = border.minY();
        double z1 = border.minZ();
        double x2 = border.maxX();
        double y2 = border.maxY();
        double z2 = border.maxZ();
        float width = config.lineWidth;

        // Bottom rectangle.
        line(x1, y1, z1, x2, y1, z1, color, width);
        line(x1, y1, z2, x2, y1, z2, color, width);
        line(x1, y1, z1, x1, y1, z2, color, width);
        line(x2, y1, z1, x2, y1, z2, color, width);

        // Top rectangle.
        line(x1, y2, z1, x2, y2, z1, color, width);
        line(x1, y2, z2, x2, y2, z2, color, width);
        line(x1, y2, z1, x1, y2, z2, color, width);
        line(x2, y2, z1, x2, y2, z2, color, width);

        // Vertical corners.
        line(x1, y1, z1, x1, y2, z1, color, width);
        line(x2, y1, z1, x2, y2, z1, color, width);
        line(x1, y1, z2, x1, y2, z2, color, width);
        line(x2, y1, z2, x2, y2, z2, color, width);
    }

    /**
     * Vertical lines every 16 blocks on the four walls. This is the part visually closest to the
     * F3+G chunk grid; the number of guides is capped so a huge claim stays cheap.
     */
    private void drawChunkGuides(BorderData border, int borderAlpha) {
        int guideAlpha = Math.max(0, Math.min(255, Math.round(borderAlpha * (GUIDE_ALPHA / 255.0F))));
        if (guideAlpha == 0) {
            return;
        }
        int color = (guideAlpha << 24) | (border.colorRgb() & 0xFFFFFF);
        int step = guideStep(border.maxX() - border.minX(), border.maxZ() - border.minZ());

        double minY = border.minY();
        double maxY = border.maxY();
        double minZ = border.minZ();
        double maxZ = border.maxZ();

        int startX = alignAfter(border.minX(), step);
        for (int x = startX; x < border.maxX(); x += step) {
            line(x, minY, minZ, x, maxY, minZ, color, 1.5F);
            if (maxZ != minZ) {
                line(x, minY, maxZ, x, maxY, maxZ, color, 1.5F);
            }
        }

        int startZ = alignAfter(border.minZ(), step);
        for (int z = startZ; z < border.maxZ(); z += step) {
            line(border.minX(), minY, z, border.minX(), maxY, z, color, 1.5F);
            if (border.maxX() != border.minX()) {
                line(border.maxX(), minY, z, border.maxX(), maxY, z, color, 1.5F);
            }
        }
    }

    private static int guideStep(int rangeX, int rangeZ) {
        long count = (long) rangeX / CHUNK_SIZE + (long) rangeZ / CHUNK_SIZE;
        if (count <= MAX_GUIDES) {
            return CHUNK_SIZE;
        }
        long multiplier = (count + MAX_GUIDES - 1) / MAX_GUIDES;
        return (int) Math.min(1_000_000L, CHUNK_SIZE * multiplier);
    }

    /** First multiple of {@code step} strictly greater than the lower bound. */
    private static int alignAfter(int min, int step) {
        int aligned = Math.floorDiv(min, step) * step;
        if (aligned <= min && aligned <= Integer.MAX_VALUE - step) {
            aligned += step;
        }
        return aligned;
    }

    private static void line(
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            int color,
            float width
    ) {
        if (x1 == x2 && y1 == y2 && z1 == z2) {
            return;
        }
        Gizmos.line(new Vec3(x1, y1, z1), new Vec3(x2, y2, z2), color, width);
    }
}
