package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.SlashVisualEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Matrix3f;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3f;

/** Animated, two-sided volumetric slash ribbon with a dark outer shell and white cutting edge. */
public final class SlashVisualEntityRenderer extends EntityRenderer<SlashVisualEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public SlashVisualEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(SlashVisualEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SlashVisualEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        int stage = entity.getStage();
        float age = entity.getVisualAge() + tickDelta;
        float fade = Math.max(0.0F, 1.0F - age / 9.0F);
        int alpha = Math.min(235, (int) (fade * 235.0F));
        if (alpha <= 0) return;

        float outer = stage == 3 ? 2.45F : (stage == 2 ? 2.05F : 1.72F);
        float inner = stage == 3 ? 1.42F : (stage == 2 ? 1.26F : 1.10F);
        float tilt = stage == 1 ? -24.0F : (stage == 2 ? 28.0F : 0.0F);

        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-yaw));
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(entity.getPitch(tickDelta)));
        matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(tilt));
        VertexConsumer vertices = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();

        drawRibbon(vertices, position, normal, vfxLight, outer + 0.20F, inner - 0.12F,
                stage, 42, 18, 68, (int) (alpha * 0.70F), 0.055F);
        drawRibbon(vertices, position, normal, vfxLight, outer, outer - 0.14F,
                stage, 145, 150, 170, (int) (alpha * 0.90F), 0.075F);
        drawRibbon(vertices, position, normal, vfxLight, outer - 0.015F, outer - 0.075F,
                stage, 245, 248, 255, alpha, 0.095F);
        if (stage == 3) {
            drawRibbon(vertices, position, normal, vfxLight, inner - 0.10F, inner - 0.28F,
                    stage, 25, 10, 40, (int) (alpha * 0.65F), -0.065F);
        }
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void drawRibbon(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                                   float outer, float inner, int stage,
                                   int red, int green, int blue, int alpha, float z) {
        int segments = 22;
        float start = stage == 2 ? -0.72F : (stage == 3 ? -1.52F : -1.20F);
        float end = stage == 2 ? 1.72F : (stage == 3 ? 1.52F : 1.20F);
        for (int i = 0; i < segments; i++) {
            float a0 = start + (end - start) * i / segments;
            float a1 = start + (end - start) * (i + 1) / segments;
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            vertex(out, matrix, normal, outer * (float) Math.cos(a0), outer * (float) Math.sin(a0), z,
                    u0, 0.05F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, outer * (float) Math.cos(a1), outer * (float) Math.sin(a1), z,
                    u1, 0.05F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, inner * (float) Math.cos(a1), inner * (float) Math.sin(a1), z,
                    u1, 0.95F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, inner * (float) Math.cos(a0), inner * (float) Math.sin(a0), z,
                    u0, 0.95F, red, green, blue, alpha, light);

            float back = z - 0.075F;
            vertex(out, matrix, normal, inner * (float) Math.cos(a0), inner * (float) Math.sin(a0), back,
                    u0, 0.95F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, inner * (float) Math.cos(a1), inner * (float) Math.sin(a1), back,
                    u1, 0.95F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, outer * (float) Math.cos(a1), outer * (float) Math.sin(a1), back,
                    u1, 0.05F, red, green, blue, alpha, light);
            vertex(out, matrix, normal, outer * (float) Math.cos(a0), outer * (float) Math.sin(a0), back,
                    u0, 0.05F, red, green, blue, alpha, light);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               int r, int g, int b, int alpha, int light) {
        out.vertex(matrix, x, y, z).color(r, g, b, alpha).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light)
                .normal(normal, 0.0F, 0.0F, 1.0F).next();
    }
}
