package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.SiphonLinkEntity;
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
import net.minecraft.util.math.Vec3d;

/** Volumetric, pulsing energy tube from a victim back to the katana wielder. */
public final class SiphonLinkEntityRenderer extends EntityRenderer<SiphonLinkEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public SiphonLinkEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(SiphonLinkEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SiphonLinkEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        float age = entity.getVisualAge() + tickDelta;
        float fade = Math.max(0.0F, 1.0F - age / entity.getLifetime());
        int alpha = (int) (fade * 220.0F);
        if (alpha <= 0) return;

        Vec3d start = Vec3d.ZERO;
        Vec3d end = new Vec3d(entity.getOriginX() - entity.getX(),
                entity.getOriginY() - entity.getY(), entity.getOriginZ() - entity.getZ());
        if (end.lengthSquared() < 0.0001) return;
        Vec3d direction = end.normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (side.lengthSquared() < 0.0001) side = new Vec3d(1, 0, 0);
        Vec3d up = direction.crossProduct(side).normalize();

        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();
        float pulse = 0.85F + (float) Math.sin(age * 0.8F) * 0.15F;
        drawTube(out, position, normal, vfxLight, start, end, side, up,
                0.105F * pulse, 55, 22, 100, (int) (alpha * 0.72F), age * 0.08F);
        drawTube(out, position, normal, vfxLight, start, end, side, up,
                0.032F * pulse, 218, 228, 255, alpha, age * 0.12F);
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void drawTube(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                                 Vec3d start, Vec3d end, Vec3d side, Vec3d up,
                                 float radius, int red, int green, int blue, int alpha, float phase) {
        Vec3d[] offsets = {
                side.multiply(radius).add(up.multiply(radius)),
                side.multiply(-radius).add(up.multiply(radius)),
                side.multiply(-radius).add(up.multiply(-radius)),
                side.multiply(radius).add(up.multiply(-radius))
        };
        for (int i = 0; i < 4; i++) {
            Vec3d a = start.add(offsets[i]);
            Vec3d b = start.add(offsets[(i + 1) % 4]);
            Vec3d c = end.add(offsets[(i + 1) % 4]);
            Vec3d d = end.add(offsets[i]);
            float u0 = phase;
            float u1 = phase + 1.0F;
            vertex(out,matrix,normal,light,red,green,blue,alpha,a,u0,0.0F);
            vertex(out,matrix,normal,light,red,green,blue,alpha,b,u0,1.0F);
            vertex(out,matrix,normal,light,red,green,blue,alpha,c,u1,1.0F);
            vertex(out,matrix,normal,light,red,green,blue,alpha,d,u1,0.0F);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                               int r, int g, int b, int a, Vec3d p, float u, float v) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a)
                .texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light)
                .normal(normal, 0.0F, 1.0F, 0.0F).next();
    }
}
