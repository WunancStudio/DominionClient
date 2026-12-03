package top.wunanc.dominionclient.client.border;

import net.minecraft.resources.Identifier;

/**
 * Immutable border description received from the adapter.
 *
 * <p>Bounds follow Dominion's convention: the lower bound is inclusive and the upper bound is
 * exclusive. The renderer draws the outline at the exact block boundaries, so a 16x16 dominion from
 * x=0 to x=16 gets edges at x=0 and x=16.</p>
 */
public record BorderData(
        long id,
        Identifier dimension,
        int minX,
        int minY,
        int minZ,
        int maxX,
        int maxY,
        int maxZ,
        int colorRgb,
        int durationMillis,
        int fadeInMillis,
        int fadeOutMillis,
        BorderStyle style
) {

    public BorderData {
        if (id <= 0) {
            throw new IllegalArgumentException("Border id must be positive");
        }
        if (dimension == null) {
            throw new IllegalArgumentException("Dimension must not be null");
        }
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Border bounds are not normalized");
        }
        if (style == null) {
            throw new IllegalArgumentException("Border style must not be null");
        }
        colorRgb &= 0xFFFFFF;
        durationMillis = Math.max(0, durationMillis);
        fadeInMillis = Math.max(0, fadeInMillis);
        fadeOutMillis = Math.max(0, fadeOutMillis);
    }

    public boolean sameGeometry(BorderData other) {
        return other != null
                && id == other.id
                && dimension.equals(other.dimension)
                && minX == other.minX
                && minY == other.minY
                && minZ == other.minZ
                && maxX == other.maxX
                && maxY == other.maxY
                && maxZ == other.maxZ;
    }

    public double centerX() {
        return (minX + (double) maxX) / 2.0;
    }

    public double centerY() {
        return (minY + (double) maxY) / 2.0;
    }

    public double centerZ() {
        return (minZ + (double) maxZ) / 2.0;
    }

    /** Squared distance from a point to the closest point of the box (0 when inside). */
    public double distanceSquaredTo(double x, double y, double z) {
        double dx = Math.max(Math.max(minX - x, 0.0), x - maxX);
        double dy = Math.max(Math.max(minY - y, 0.0), y - maxY);
        double dz = Math.max(Math.max(minZ - z, 0.0), z - maxZ);
        return dx * dx + dy * dy + dz * dz;
    }
}
