package top.wunanc.dominionclient.client.border;

import net.minecraft.resources.Identifier;

/**
 * Transient 3x3 boundary grid received when the player crosses in or out of a dominion.
 *
 * <p>The face is a vertical wall in the normal case. The grid is centered on the player's block
 * coordinate and spans {@code cells} blocks along the two tangent axes.</p>
 */
public record CrossingGridData(
        Identifier dimension,
        GridFace face,
        int plane,
        int centerX,
        int centerY,
        int centerZ,
        int cells,
        int colorRgb,
        int durationMillis,
        int fadeOutMillis
) {

    public CrossingGridData {
        if (dimension == null) {
            throw new IllegalArgumentException("Dimension must not be null");
        }
        if (face == null) {
            throw new IllegalArgumentException("Grid face must not be null");
        }
        if (cells < 1 || cells > 9) {
            throw new IllegalArgumentException("Invalid grid cell count " + cells);
        }
        colorRgb &= 0xFFFFFF;
        durationMillis = Math.max(1, durationMillis);
        fadeOutMillis = Math.min(Math.max(0, fadeOutMillis), durationMillis);
    }

    public double centerDistanceSquaredTo(double x, double y, double z) {
        double dx = x - centerX;
        double dy = y - centerY;
        double dz = z - centerZ;
        return dx * dx + dy * dy + dz * dz;
    }
}
