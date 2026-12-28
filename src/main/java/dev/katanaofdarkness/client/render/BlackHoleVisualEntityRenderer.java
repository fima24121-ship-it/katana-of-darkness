package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.BlackHoleVisualEntity;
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

/** 3D black-hole core, luminous accretion disk and three independently tilted orbital rings. */
public final class BlackHoleVisualEntityRenderer extends EntityRenderer<BlackHoleVisualEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public BlackHoleVisualEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(BlackHoleVisualEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(BlackHoleVisualEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        float age = entity.getVisualAge() + tickDelta;
        float life = entity.getLifetime();
        float chargeTicks = entity.getChargeTicks();
        float fade = Math.min(1.0F, Math.max(0.0F, (life - age) / 18.0F));

        matrices.push();
        matrices.translate(0.0, 5.0, 0.0);
        if (age < chargeTicks) {
            float progress = Math.max(0.0F, Math.min(1.0F, age / Math.max(1.0F, chargeTicks)));
            VertexConsumer chargeOut = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
            for (int orb = 0; orb < 5; orb++) {
                float angle = orb * (float) (Math.PI * 2.0 / 5.0) + age * 0.075F;
                float orbit = 2.6F * (1.0F - progress) + 0.18F;
                float rise = -4.7F + progress * 4.7F + (float) Math.sin(age * 0.18F + orb) * 0.18F;
                matrices.push();
                matrices.translate(Math.cos(angle) * orbit, rise, Math.sin(angle) * orbit);
                drawSphere(chargeOut, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(),
                        0xF000F0, 0.28F, 8, 12);
                drawRing(chargeOut, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(),
                        0xF000F0, 0.39F, 0.045F, 230, 235, 250, (int) (220 * fade),
                        0.0F, age * 0.09F + orb);
                matrices.pop();
            }
            matrices.pop();
            super.render(entity, yaw, tickDelta, matrices, consumers, light);
            return;
        }

        float activeAge = age - chargeTicks;
        float grow = Math.min(1.0F, activeAge / 18.0F);
        float pulse = 1.0F + (float) Math.sin(activeAge * 0.13F) * 0.035F;
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(activeAge * 1.8F));
        matrices.scale(grow * pulse, grow * pulse, grow * pulse);

        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();

        // Dense black central sphere with a restrained silver rim.
        drawSphere(out, position, normal, vfxLight, 1.05F, 12, 24);
        drawRing(out, position, normal, vfxLight, 1.45F, 0.20F, 238, 241, 250,
                (int) (235 * fade), 0.12F, 0.0F);
        drawRing(out, position, normal, vfxLight, 1.85F, 0.055F, 65, 60, 85,
                (int) (190 * fade), -0.10F, 0.0F);

        // Orbital rings occupy different planes so the singularity has real depth.
        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(64.0F));
        drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                2.35F, 0.075F, 210, 216, 230, (int) (190 * fade), 0.0F, age * 0.045F);
        matrices.pop();

        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(58.0F));
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-age * 1.2F));
        drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                2.75F, 0.045F, 95, 88, 125, (int) (170 * fade), 0.0F, age * 0.035F);
        matrices.pop();

        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void drawSphere(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                                   int light, float radius, int latitude, int longitude) {
        for (int lat = 0; lat < latitude; lat++) {
            float p0 = (float) (-Math.PI / 2.0 + Math.PI * lat / latitude);
            float p1 = (float) (-Math.PI / 2.0 + Math.PI * (lat + 1) / latitude);
            for (int lon = 0; lon < longitude; lon++) {
                float t0 = (float) (Math.PI * 2.0 * lon / longitude);
                float t1 = (float) (Math.PI * 2.0 * (lon + 1) / longitude);
                sphereVertex(out, matrix, normal, radius, p0, t0, lon / (float) longitude, lat / (float) latitude, light);
                sphereVertex(out, matrix, normal, radius, p0, t1, (lon + 1) / (float) longitude, lat / (float) latitude, light);
                sphereVertex(out, matrix, normal, radius, p1, t1, (lon + 1) / (float) longitude, (lat + 1) / (float) latitude, light);
                sphereVertex(out, matrix, normal, radius, p1, t0, lon / (float) longitude, (lat + 1) / (float) latitude, light);
            }
        }
    }

    private static void sphereVertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                                     float radius, float phi, float theta, float u, float v, int light) {
        float nx = (float) (Math.cos(phi) * Math.cos(theta));
        float ny = (float) Math.sin(phi);
        float nz = (float) (Math.cos(phi) * Math.sin(theta));
        vertex(out, matrix, normal, nx * radius, ny * radius, nz * radius, u, v,
                13, 11, 20, 255, nx, ny, nz, light);
    }

    private static void drawRing(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                                 float radius, float width, int red, int green, int blue,
                                 int alpha, float y, float rotation) {
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            float a0 = rotation + (float) (Math.PI * 2.0 * i / segments);
            float a1 = rotation + (float) (Math.PI * 2.0 * (i + 1) / segments);
            float outer = radius + width * 0.5F;
            float inner = radius - width * 0.5F;
            vertex(out, matrix, normal, (float) Math.cos(a0) * outer, y, (float) Math.sin(a0) * outer,
                    i / (float) segments, 0.05F, red, green, blue, alpha, 0, 1, 0, light);
            vertex(out, matrix, normal, (float) Math.cos(a1) * outer, y, (float) Math.sin(a1) * outer,
                    (i + 1) / (float) segments, 0.05F, red, green, blue, alpha, 0, 1, 0, light);
            vertex(out, matrix, normal, (float) Math.cos(a1) * inner, y, (float) Math.sin(a1) * inner,
                    (i + 1) / (float) segments, 0.95F, red, green, blue, alpha, 0, 1, 0, light);
            vertex(out, matrix, normal, (float) Math.cos(a0) * inner, y, (float) Math.sin(a0) * inner,
                    i / (float) segments, 0.95F, red, green, blue, alpha, 0, 1, 0, light);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               int r, int g, int b, int alpha,
                               float nx, float ny, float nz, int light) {
        out.vertex(matrix, x, y, z).color(r, g, b, alpha).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light)
                .normal(normal, nx, ny, nz).next();
    }
}
