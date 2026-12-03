package top.wunanc.dominionclient.client.border;

/**
 * Fade in / hold / fade out state for one border.
 *
 * <p>All methods take a monotonic timestamp in milliseconds. The renderer only reads
 * {@link #alpha(long)}; the manager calls {@link #hide(long)} and {@link #isFinished(long)}.
 * Keeping the timing in one object prevents the renderer from mutating animation state.</p>
 */
public final class BorderAnimation {

    private long showStartedAtMillis;
    private long expiresAtMillis;
    private int fadeInMillis;
    private int fadeOutMillis;
    private float startAlpha;
    private boolean hiding;
    private long hideStartedAtMillis;
    private float hideStartAlpha;

    /**
     * Starts (or restarts) the animation.
     *
     * @param fromAlpha alpha to continue from; this avoids a visible flash when a border is
     *                  re-sent while it is still fading out
     */
    public void show(long nowMillis, int durationMillis, int fadeInMillis, int fadeOutMillis, float fromAlpha) {
        this.showStartedAtMillis = nowMillis;
        this.expiresAtMillis = durationMillis > 0 ? nowMillis + durationMillis : Long.MAX_VALUE;
        this.fadeInMillis = Math.max(0, fadeInMillis);
        this.fadeOutMillis = Math.max(0, fadeOutMillis);
        this.startAlpha = clamp01(fromAlpha);
        this.hiding = false;
    }

    /** Extends an already visible border without restarting the fade-in. */
    public void refresh(long nowMillis, int durationMillis) {
        if (hiding) {
            return;
        }
        this.expiresAtMillis = durationMillis > 0 ? nowMillis + durationMillis : Long.MAX_VALUE;
    }

    /** Starts a fade-out from the current alpha (idempotent). */
    public void hide(long nowMillis) {
        if (hiding) {
            return;
        }
        float current = alpha(nowMillis);
        this.hiding = true;
        this.hideStartedAtMillis = nowMillis;
        this.hideStartAlpha = current;
    }

    public boolean isHiding() {
        return hiding;
    }

    public float alpha(long nowMillis) {
        if (hiding) {
            if (fadeOutMillis <= 0) {
                return 0.0F;
            }
            float progress = (nowMillis - hideStartedAtMillis) / (float) fadeOutMillis;
            return clamp01(hideStartAlpha * (1.0F - progress));
        }

        if (nowMillis >= expiresAtMillis) {
            return 0.0F;
        }

        float alpha;
        if (fadeInMillis <= 0) {
            alpha = 1.0F;
        } else {
            float progress = clamp01((nowMillis - showStartedAtMillis) / (float) fadeInMillis);
            alpha = startAlpha + (1.0F - startAlpha) * progress;
        }

        // Automatic fade-out before the duration expires, so the border is fully gone at the end.
        if (expiresAtMillis != Long.MAX_VALUE && fadeOutMillis > 0) {
            long remaining = expiresAtMillis - nowMillis;
            if (remaining < fadeOutMillis) {
                alpha *= remaining / (float) fadeOutMillis;
            }
        }
        return clamp01(alpha);
    }

    public boolean isFinished(long nowMillis) {
        if (hiding) {
            return fadeOutMillis <= 0 || nowMillis - hideStartedAtMillis >= fadeOutMillis;
        }
        return nowMillis >= expiresAtMillis;
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
