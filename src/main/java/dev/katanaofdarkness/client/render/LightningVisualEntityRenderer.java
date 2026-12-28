package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.LightningVisualEntity;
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

public final class LightningVisualEntityRenderer extends EntityRenderer<LightningVisualEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public LightningVisualEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(LightningVisualEntity entity) { return TEXTURE; }

    @Override
    public void render(LightningVisualEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        float age = entity.getVisualAge() + tickDelta;
        float fade = Math.max(0.0F, 1.0F - age / entity.getLifetime());
        float pulse = 0.8F + (float) Math.sin(age * 1.7F) * 0.2F;
        int alpha = (int) (fade * 235.0F);
        if (alpha <= 0) return;

        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();
        float seed = entity.getId() * 0.731F;
        drawBolt(out, position, normal, vfxLight, seed, 0.105F * pulse, 88, 70, 165, (int) (alpha * 0.68F));
        drawBolt(out, position, normal, vfxLight, seed, 0.034F * pulse, 238, 242, 255, alpha);
        drawBranch(out, position, normal, vfxLight, seed, 0.052F * pulse, alpha);
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void drawBolt(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                                 float seed, float width, int r, int g, int b, int alpha) {
        Vec3d previous = point(0, seed);
        for (int i = 1; i <= 12; i++) {
            Vec3d next = point(i, seed);
            tubeSegment(out, p, n, light, previous, next, width, r, g, b, alpha);
            previous = next;
        }
    }

    private static Vec3d point(int i, float seed) {
        double t = i / 12.0;
        double y = 12.0 - t * 12.0;
        double x = (i == 0 || i == 12) ? 0.0 : Math.sin(i * 2.41 + seed) * 0.52;
        double z = (i == 0 || i == 12) ? 0.0 : Math.cos(i * 1.73 + seed * 1.3) * 0.46;
        return new Vec3d(x, y, z);
    }

    private static void drawBranch(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                                   float seed, float width, int alpha) {
        Vec3d start = point(5, seed);
        Vec3d mid = start.add(Math.sin(seed + 2.0) * 0.55, -0.75, Math.cos(seed + 1.0) * 0.55);
        Vec3d end = mid.add(Math.sin(seed + 3.0) * 0.65, -1.15, Math.cos(seed + 4.0) * 0.65);
        tubeSegment(out,p,n,light,start,mid,width,110,96,190,(int)(alpha*.78F));
        tubeSegment(out,p,n,light,mid,end,width*.72F,220,225,255,(int)(alpha*.82F));
    }

    private static void tubeSegment(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                                    Vec3d a, Vec3d b, float width, int r, int g, int blue, int alpha) {
        Vec3d direction = b.subtract(a).normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (side.lengthSquared() < 0.0001) side = new Vec3d(1, 0, 0);
        Vec3d up = direction.crossProduct(side).normalize();
        Vec3d[] offsets = {
                side.multiply(width).add(up.multiply(width)),
                side.multiply(-width).add(up.multiply(width)),
                side.multiply(-width).add(up.multiply(-width)),
                side.multiply(width).add(up.multiply(-width))
        };
        for (int i = 0; i < 4; i++) {
            Vec3d a0 = a.add(offsets[i]);
            Vec3d a1 = a.add(offsets[(i + 1) % 4]);
            Vec3d b1 = b.add(offsets[(i + 1) % 4]);
            Vec3d b0 = b.add(offsets[i]);
            vertex(out,p,n,light,r,g,blue,alpha,a0,0,0);
            vertex(out,p,n,light,r,g,blue,alpha,a1,1,0);
            vertex(out,p,n,light,r,g,blue,alpha,b1,1,1);
            vertex(out,p,n,light,r,g,blue,alpha,b0,0,1);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                               int r,int g,int b,int a,Vec3d v,float u,float t) {
        out.vertex(p,(float)v.x,(float)v.y,(float)v.z).color(r,g,b,a).texture(u,t)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n,0,1,0).next();
    }
}
