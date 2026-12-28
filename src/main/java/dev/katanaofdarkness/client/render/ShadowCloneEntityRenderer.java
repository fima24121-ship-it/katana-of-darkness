package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.ShadowCloneEntity;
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

/** Blocky 3D spectral humanoid afterimage with a short independent attack pose. */
public final class ShadowCloneEntityRenderer extends EntityRenderer<ShadowCloneEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/blade.png");

    public ShadowCloneEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(ShadowCloneEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(ShadowCloneEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) { 
        int vfxLight = 0xF000F0;
        float age = entity.getVisualAge() + tickDelta;
        float fade = Math.max(0.0F, 1.0F - age / entity.getLifetime());
        int alpha = (int) (fade * 185.0F);
        if (alpha <= 0) return;

        float attack = age < 4.0F ? -0.95F + age * 0.20F : 0.15F;
        float run = (float) Math.sin(age * 0.8F) * 0.42F;

        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(180.0F - yaw));
        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));

        // Torso and head.
        box(out, matrices, vfxLight, -0.23F, 0.78F, -0.12F, 0.23F, 1.42F, 0.12F,
                24, 13, 43, alpha);
        box(out, matrices, vfxLight, -0.17F, 1.43F, -0.14F, 0.17F, 1.77F, 0.14F,
                33, 19, 57, alpha);

        // Arms pivot at the shoulders; the lead arm snaps forward during the clone strike.
        matrices.push();
        matrices.translate(-0.29F, 1.34F, 0.0F);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion((run + attack) * 57.2958F));
        box(out, matrices, vfxLight, -0.09F, -0.66F, -0.10F, 0.09F, 0.02F, 0.10F,
                34, 17, 61, alpha);
        matrices.pop();

        matrices.push();
        matrices.translate(0.29F, 1.34F, 0.0F);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion((-run - attack * 0.25F) * 57.2958F));
        box(out, matrices, vfxLight, -0.09F, -0.66F, -0.10F, 0.09F, 0.02F, 0.10F,
                30, 15, 54, alpha);
        matrices.pop();

        // Legs have their own stride phase rather than copying the player's walk animation.
        matrices.push();
        matrices.translate(-0.12F, 0.78F, 0.0F);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(run * 42.0F));
        box(out, matrices, vfxLight, -0.10F, -0.76F, -0.11F, 0.10F, 0.02F, 0.11F,
                19, 11, 34, alpha);
        matrices.pop();

        matrices.push();
        matrices.translate(0.12F, 0.78F, 0.0F);
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-run * 42.0F));
        box(out, matrices, vfxLight, -0.10F, -0.76F, -0.11F, 0.10F, 0.02F, 0.11F,
                19, 11, 34, alpha);
        matrices.pop();

        // Small pale eyes make the silhouette readable at speed.
        box(out, matrices, vfxLight, -0.105F, 1.54F, -0.151F, -0.045F, 1.59F, -0.135F,
                175, 185, 225, alpha);
        box(out, matrices, vfxLight, 0.045F, 1.54F, -0.151F, 0.105F, 1.59F, -0.135F,
                175, 185, 225, alpha);

        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void box(VertexConsumer out, MatrixStack matrices, int light,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int red, int green, int blue, int alpha) {
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f p = entry.getPositionMatrix();
        Matrix3f n = entry.getNormalMatrix();
        quad(out,p,n,light,red,green,blue,alpha,0,0,1,
                x0,y0,z0, x1,y0,z0, x1,y1,z0, x0,y1,z0);
        quad(out,p,n,light,red,green,blue,alpha,0,0,-1,
                x1,y0,z1, x0,y0,z1, x0,y1,z1, x1,y1,z1);
        quad(out,p,n,light,red,green,blue,alpha,-1,0,0,
                x0,y0,z1, x0,y0,z0, x0,y1,z0, x0,y1,z1);
        quad(out,p,n,light,red,green,blue,alpha,1,0,0,
                x1,y0,z0, x1,y0,z1, x1,y1,z1, x1,y1,z0);
        quad(out,p,n,light,red,green,blue,alpha,0,1,0,
                x0,y1,z0, x1,y1,z0, x1,y1,z1, x0,y1,z1);
        quad(out,p,n,light,red,green,blue,alpha,0,-1,0,
                x0,y0,z1, x1,y0,z1, x1,y0,z0, x0,y0,z0);
    }

    private static void quad(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                             int r, int g, int b, int a, float nx, float ny, float nz,
                             float x0,float y0,float z0,float x1,float y1,float z1,
                             float x2,float y2,float z2,float x3,float y3,float z3) {
        vertex(out,p,n,light,r,g,b,a,nx,ny,nz,x0,y0,z0,0,1);
        vertex(out,p,n,light,r,g,b,a,nx,ny,nz,x1,y1,z1,1,1);
        vertex(out,p,n,light,r,g,b,a,nx,ny,nz,x2,y2,z2,1,0);
        vertex(out,p,n,light,r,g,b,a,nx,ny,nz,x3,y3,z3,0,0);
    }

    private static void vertex(VertexConsumer out, Matrix4f p, Matrix3f n, int light,
                               int r,int g,int b,int a,float nx,float ny,float nz,
                               float x,float y,float z,float u,float v) {
        out.vertex(p,x,y,z).color(r,g,b,a).texture(u,v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(n,nx,ny,nz).next();
    }
}
