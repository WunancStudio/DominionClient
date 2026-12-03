package top.wunanc.dominionclient.client.border;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import top.wunanc.dominionclient.client.config.ClientConfig;

/**
 * Draws the transient 3x3 grid on the boundary face the player just crossed.
 *
 * <p>The grid is deliberately short lived (about one second) and independent from the persistent
 * border, so leaving a claim can show the exit grid while the border itself fades out.</p>
 */
public final class CrossingGridRenderer {

    private static final double MAX_GRID_DISTANCE = 64.0;
    private static final double PLANE_OFFSET = 0.02;

    private final ClientConfig config;
    private final CrossingGridManager manager;

    public CrossingGridRenderer(ClientConfig config, CrossingGridManager manager) {
        this.config = config;
        this.manager = manager;
    }

    public void render(LevelRenderContext context) {
        CrossingGridManager.Snapshot snapshot = manager.snapshot();
        if (snapshot == null) {
            return;
        }
        CrossingGridData grid = snapshot.data();
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.level.dimension().identifier().equals(grid.dimension())) {
            return;
        }

        CameraRenderState camera = context.levelState().cameraRenderState;
        if (camera == null) {
            return;
        }
        Vec3 cameraPos = camera.pos;
        double maxDistance = Math.min(config.maxRenderDistance, MAX_GRID_DISTANCE);
        if (grid.centerDistanceSquaredTo(cameraPos.x(), cameraPos.y(), cameraPos.z()) > maxDistance * maxDistance) {
            return;
        }

        int alpha = Math.max(0, Math.min(255, Math.round(snapshot.alpha() * 255.0F)));
        if (alpha == 0) {
            return;
        }
        int color = (alpha << 24) | (grid.colorRgb() & 0xFFFFFF);

        // Put the grid just on the player's side of the plane to avoid z-fighting with the border.
        double playerCoord = switch (grid.face()) {
            case WEST, EAST -> client.player == null ? grid.plane() : client.player.getX();
            case NORTH, SOUTH -> client.player == null ? grid.plane() : client.player.getZ();
            case DOWN, UP -> client.player == null ? grid.plane() : client.player.getY();
        };
        double plane = grid.plane() + (playerCoord < grid.plane() ? -PLANE_OFFSET : PLANE_OFFSET);

        drawGrid(grid, plane, color);
    }

    private void drawGrid(CrossingGridData grid, double plane, int color) {
        float width = config.crossingGridLineWidth;
        int cells = grid.cells();
        int minX = grid.centerX() - cells / 2;
        int minY = grid.centerY() - cells / 2;
        int minZ = grid.centerZ() - cells / 2;
        int maxX = minX + cells;
        int maxY = minY + cells;
        int maxZ = minZ + cells;

        switch (grid.face()) {
            case WEST, EAST -> {
                for (int i = 0; i <= cells; i++) {
                    double y = minY + i;
                    double z = minZ + i;
                    line(plane, y, minZ, plane, y, maxZ, color, width);
                    line(plane, minY, z, plane, maxY, z, color, width);
                }
            }
            case NORTH, SOUTH -> {
                for (int i = 0; i <= cells; i++) {
                    double x = minX + i;
                    double y = minY + i;
                    line(x, minY, plane, x, maxY, plane, color, width);
                    line(minX, y, plane, maxX, y, plane, color, width);
                }
            }
            case DOWN, UP -> {
                for (int i = 0; i <= cells; i++) {
                    double x = minX + i;
                    double z = minZ + i;
                    line(x, plane, minZ, x, plane, maxZ, color, width);
                    line(minX, plane, z, maxX, plane, z, color, width);
                }
            }
        }
    }

    private static void line(
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            int color,
            float width
    ) {
        Gizmos.line(new Vec3(x1, y1, z1), new Vec3(x2, y2, z2), color, width);
    }
}
