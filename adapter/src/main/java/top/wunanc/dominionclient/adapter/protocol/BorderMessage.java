package top.wunanc.dominionclient.adapter.protocol;

/**
 * One border to render on the client.
 *
 * <p>Only data the renderer needs is transmitted: the dimension, the inclusive/exclusive cuboid
 * bounds, the dominion color and animation timings. Dominion ids, names, flags and member data are
 * deliberately not sent.</p>
 *
 * @param id             positive session-local border id, used to match HIDE_BORDER
 * @param dimension      namespaced dimension key, for example {@code minecraft:overworld}
 * @param minX           lower x bound (inclusive block coordinate)
 * @param minY           lower y bound
 * @param minZ           lower z bound
 * @param maxX           upper x bound (exclusive block coordinate)
 * @param maxY           upper y bound
 * @param maxZ           upper z bound
 * @param colorRgb       24 bit RGB color
 * @param durationMillis total visible time in milliseconds, 0 means until hidden
 * @param fadeInMillis   fade-in time
 * @param fadeOutMillis  fade-out time
 * @param styleId        0 = three-dimensional wireframe
 */
public record BorderMessage(
        long id,
        String dimension,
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
        int styleId
) {
    public BorderMessage {
        if (id <= 0) {
            throw new IllegalArgumentException("Border id must be positive");
        }
        if (dimension == null || dimension.isBlank()) {
            throw new IllegalArgumentException("Dimension must not be blank");
        }
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Border bounds are not normalized");
        }
        if (styleId != 0) {
            throw new IllegalArgumentException("Unknown border style " + styleId);
        }
    }

    public BorderMessage withId(long newId) {
        return new BorderMessage(newId, dimension, minX, minY, minZ, maxX, maxY, maxZ,
                colorRgb, durationMillis, fadeInMillis, fadeOutMillis, styleId);
    }
}
