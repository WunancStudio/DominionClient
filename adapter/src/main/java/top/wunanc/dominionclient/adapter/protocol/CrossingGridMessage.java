package top.wunanc.dominionclient.adapter.protocol;

/**
 * Transient 3x3 grid shown on the boundary face the player just crossed.
 *
 * @param dimension      namespaced dimension key
 * @param face           face id, see {@link GridFace}
 * @param plane          block coordinate of the face plane
 * @param centerX        grid center block x
 * @param centerY        grid center block y
 * @param centerZ        grid center block z
 * @param cells          grid cell count (3 for the requested 3x3 grid)
 * @param colorRgb       24 bit RGB
 * @param durationMillis total visible time
 * @param fadeOutMillis  fade-out time at the end
 */
public record CrossingGridMessage(
        String dimension,
        int face,
        int plane,
        int centerX,
        int centerY,
        int centerZ,
        int cells,
        int colorRgb,
        int durationMillis,
        int fadeOutMillis
) {
    public CrossingGridMessage {
        if (dimension == null || dimension.isBlank()) {
            throw new IllegalArgumentException("Dimension must not be blank");
        }
        if (face < 0 || face >= GridFace.values().length) {
            throw new IllegalArgumentException("Unknown grid face " + face);
        }
        if (cells < 1 || cells > Protocol.MAX_GRID_CELLS) {
            throw new IllegalArgumentException("Invalid grid cell count " + cells);
        }
        if (durationMillis <= 0 || durationMillis > Protocol.MAX_DURATION_MILLIS) {
            throw new IllegalArgumentException("Invalid grid duration " + durationMillis);
        }
        if (fadeOutMillis < 0 || fadeOutMillis > Protocol.MAX_FADE_MILLIS || fadeOutMillis > durationMillis) {
            throw new IllegalArgumentException("Invalid grid fade-out " + fadeOutMillis);
        }
    }
}
