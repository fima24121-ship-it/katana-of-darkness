package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.CoinImpactVisualEntity;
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

public final class CoinImpactVisualEntityRenderer extends EntityRenderer<CoinImpactVisualEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public CoinImpactVisualEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override public Identifier getTexture(CoinImpactVisualEntity entity) { return TEXTURE; }

    @Override
    public void render(CoinImpactVisualEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        float age = entity.getVisualAge() + tickDelta;
        float progress = Math.min(1.0F, age / entity.getLifetime());
        float fade = 1.0F - progress;
        float maxRadius = entity.isWave() ? 3.0F : (entity.isFinisher() ? 3.6F : 1.15F);
        float radius = maxRadius * (0.18F + progress * 0.82F);
        float width = entity.isWave() ? 0.095F : (entity.isFinisher() ? 0.13F : 0.075F);
        int alpha = (int) (fade * 225.0F);
        if (alpha <= 0) return;

        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(age * (entity.isFinisher() ? 9.0F : 5.0F)));
        drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                radius, width, 225, 230, 255, alpha);
        if (entity.isWave()) {
            drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                    radius * 0.68F, width * 0.72F, 115, 108, 142, (int) (alpha * 0.78F));
            drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                    radius * 0.36F, width * 0.55F, 245, 247, 255, (int) (alpha * 0.88F));
        }
        if (entity.isFinisher()) {
            matrices.push();
            matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(72.0F));
            drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                    radius * 0.78F, width * 0.72F, 118, 94, 190, (int) (alpha * 0.85F));
            matrices.pop();
            matrices.push();
            matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(55.0F));
            drawRing(out, matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), vfxLight,
                    radius * 0.62F, width * 0.55F, 190, 195, 230, (int) (alpha * 0.75F));
            matrices.pop();
        }
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void drawRing(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                                 float radius, float width, int r, int g, int b, int alpha) {
        int segments = 48;
        float halfThickness = Math.max(0.012F, width * 0.25F);
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0 * i / segments);
            float a1 = (float) (Math.PI * 2.0 * (i + 1) / segments);
            float outer = radius + width * 0.5F;
            float inner = radius - width * 0.5F;
            float x0o=(float)Math.cos(a0)*outer, z0o=(float)Math.sin(a0)*outer;
            float x1o=(float)Math.cos(a1)*outer, z1o=(float)Math.sin(a1)*outer;
            float x0i=(float)Math.cos(a0)*inner, z0i=(float)Math.sin(a0)*inner;
            float x1i=(float)Math.cos(a1)*inner, z1i=(float)Math.sin(a1)*inner;
            face(out,p,n,light,r,g,b,alpha,x0o,halfThickness,z0o,x1o,halfThickness,z1o,x1i,halfThickness,z1i,x0i,halfThickness,z0i,0,1,0);
            face(out,p,n,light,r,g,b,alpha,x0i,-halfThickness,z0i,x1i,-halfThickness,z1i,x1o,-halfThickness,z1o,x0o,-halfThickness,z0o,0,-1,0);
            face(out,p,n,light,r,g,b,alpha,x0o,-halfThickness,z0o,x1o,-halfThickness,z1o,x1o,halfThickness,z1o,x0o,halfThickness,z0o,(float)Math.cos(a0),0,(float)Math.sin(a0));
            face(out,p,n,light,r,g,b,alpha,x1i,-halfThickness,z1i,x0i,-halfThickness,z0i,x0i,halfThickness,z0i,x1i,halfThickness,z1i,-(float)Math.cos(a0),0,-(float)Math.sin(a0));
        }
    }

    private static void face(VertexConsumer out,Matrix4f p,Matrix3f n,int light,int r,int g,int b,int a,
                             float x0,float y0,float z0,float x1,float y1,float z1,
                             float x2,float y2,float z2,float x3,float y3,float z3,
                             float nx,float ny,float nz) {
        vertex(out,p,n,light,r,g,b,a,x0,y0,z0,0,0,nx,ny,nz);
        vertex(out,p,n,light,r,g,b,a,x1,y1,z1,1,0,nx,ny,nz);
        vertex(out,p,n,light,r,g,b,a,x2,y2,z2,1,1,nx,ny,nz);
        vertex(out,p,n,light,r,g,b,a,x3,y3,z3,0,1,nx,ny,nz);
    }

    private static void vertex(VertexConsumer out,Matrix4f p,Matrix3f n,int light,int r,int g,int b,int a,
                               float x,float y,float z,float u,float v,float nx,float ny,float nz) {
        out.vertex(p,x,y,z).color(r,g,b,a).texture(u,v).overlay(OverlayTexture.DEFAULT_UV)
                .light(light).normal(n,nx,ny,nz).next();
    }
}
