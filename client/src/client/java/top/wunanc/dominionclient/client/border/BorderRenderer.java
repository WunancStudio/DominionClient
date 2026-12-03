package top.wunanc.dominionclient.client.border;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import top.wunanc.dominionclient.client.config.ClientConfig;

/**
 * Draws the active border with Minecraft 26.3's extraction/submit render pipeline.
 *
 * <p>The event fires after vanilla has collected its render states. The supplied pose stack is at the
 * camera origin, so every vertex is emitted in camera-relative coordinates after translating by
 * {@code -cameraPos}. Using {@code submitCustomGeometry} with the vanilla line render type keeps the
 * geometry inside the normal frame graph and avoids opening our own OpenGL pass.</p>
 *
 * <p>One border is 12 edges -> 24 vertices per frame, so the cost is negligible even on integrated
 * GPUs. Borders farther than {@code maxRenderDistance} are skipped entirely.</p>
 */
public final class BorderRenderer {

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

        PoseStack poseStack = context.poseStack();
        if (poseStack == null) {
            return;
        }

        int alpha = Math.max(0, Math.min(255, Math.round(snapshot.alpha() * 255.0F)));
        int argb = (alpha << 24) | (border.colorRgb() & 0xFFFFFF);
        float lineWidth = config.lineWidth;

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x(), -cameraPos.y(), -cameraPos.z());
        context.submitNodeCollector().submitCustomGeometry(
                poseStack,
                RenderTypes.linesTranslucent(),
                (pose, buffer) -> drawEdges(buffer, pose, border, argb, lineWidth)
        );
        poseStack.popPose();
    }

    private void drawEdges(VertexConsumer buffer, PoseStack.Pose pose, BorderData border, int argb, float width) {
        float x1 = border.minX();
        float y1 = border.minY();
        float z1 = border.minZ();
        float x2 = border.maxX();
        float y2 = border.maxY();
        float z2 = border.maxZ();

        if (config.renderTopAndBottom) {
            // Bottom rectangle.
            line(buffer, pose, x1, y1, z1, x2, y1, z1, argb, width, 0, 1, 0);
            line(buffer, pose, x1, y1, z2, x2, y1, z2, argb, width, 0, 1, 0);
            line(buffer, pose, x1, y1, z1, x1, y1, z2, argb, width, 0, 1, 0);
            line(buffer, pose, x2, y1, z1, x2, y1, z2, argb, width, 0, 1, 0);

            // Top rectangle.
            line(buffer, pose, x1, y2, z1, x2, y2, z1, argb, width, 0, 1, 0);
            line(buffer, pose, x1, y2, z2, x2, y2, z2, argb, width, 0, 1, 0);
            line(buffer, pose, x1, y2, z1, x1, y2, z2, argb, width, 0, 1, 0);
            line(buffer, pose, x2, y2, z1, x2, y2, z2, argb, width, 0, 1, 0);
        }

        if (config.renderVerticalEdges) {
            // The four corners that turn the two rectangles into a full 3D box.
            line(buffer, pose, x1, y1, z1, x1, y2, z1, argb, width, 1, 0, 0);
            line(buffer, pose, x2, y1, z1, x2, y2, z1, argb, width, 1, 0, 0);
            line(buffer, pose, x1, y1, z2, x1, y2, z2, argb, width, 1, 0, 0);
            line(buffer, pose, x2, y1, z2, x2, y2, z2, argb, width, 1, 0, 0);
        }
    }

    private static void line(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            int argb,
            float width,
            float normalX, float normalY, float normalZ
    ) {
        // RenderTypes.linesTranslucent() uses POSITION_COLOR_NORMAL_LINE_WIDTH vertices.
        buffer.addVertex(pose, x1, y1, z1)
                .setColor(argb)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(width);
        buffer.addVertex(pose, x2, y2, z2)
                .setColor(argb)
                .setNormal(pose, normalX, normalY, normalZ)
                .setLineWidth(width);
    }
}
