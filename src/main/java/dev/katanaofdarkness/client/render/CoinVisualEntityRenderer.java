package dev.katanaofdarkness.client.render;

import dev.katanaofdarkness.KatanaOfDarkness;
import dev.katanaofdarkness.entity.CoinVisualEntity;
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

/**
 * Dedicated coin mesh renderer: two textured medallion faces and a visible metallic rim.
 * The server owns projectile movement; the client interpolates and renders the 3D body.
 */
public final class CoinVisualEntityRenderer extends EntityRenderer<CoinVisualEntity> {
    private static final Identifier TEXTURE =
            new Identifier(KatanaOfDarkness.MOD_ID, "textures/item/coin.png");

    public CoinVisualEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public Identifier getTexture(CoinVisualEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(CoinVisualEntity entity, float yaw, float tickDelta,
                       MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        matrices.push();
        matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(yaw));
        matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(entity.getPitch(tickDelta)));
        matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(entity.getRoll()));
        float coinScale = entity.isLarge() ? 0.51F : 0.34F;
        matrices.scale(coinScale, coinScale, coinScale);

        VertexConsumer vertices = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        MatrixStack.Entry entry = matrices.peek();
        Matrix4f position = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();

        // Front and reverse medallion faces. The transparent corners in the PNG make the
        // square quad read as a circular coin while preserving the original coin artwork.
        face(vertices, position, normal, light, 0.0F, 0.0F, 0.055F, false);
        face(vertices, position, normal, light, 0.0F, 0.0F, -0.055F, true);

        // Four thin metal side walls make the projectile visibly three-dimensional.
        side(vertices, position, normal, light,
                -0.5F, -0.5F, 0.055F, 0.5F, -0.5F, -0.055F, 0.50F, 0.46F, 0.50F, 0.54F,
                0.0F, -1.0F, 0.0F);
        side(vertices, position, normal, light,
                0.5F, -0.5F, 0.055F, 0.5F, 0.5F, -0.055F, 0.50F, 0.46F, 0.50F, 0.54F,
                1.0F, 0.0F, 0.0F);
        side(vertices, position, normal, light,
                0.5F, 0.5F, 0.055F, -0.5F, 0.5F, -0.055F, 0.50F, 0.46F, 0.50F, 0.54F,
                0.0F, 1.0F, 0.0F);
        side(vertices, position, normal, light,
                -0.5F, 0.5F, 0.055F, -0.5F, -0.5F, -0.055F, 0.50F, 0.46F, 0.50F, 0.54F,
                -1.0F, 0.0F, 0.0F);

        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void face(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                             float ignoredX, float ignoredY, float z, boolean reverse) {
        float[][] p = reverse
                ? new float[][]{{-0.5F,-0.5F},{-0.5F,0.5F},{0.5F,0.5F},{0.5F,-0.5F}}
                : new float[][]{{-0.5F,-0.5F},{0.5F,-0.5F},{0.5F,0.5F},{-0.5F,0.5F}};
        float[][] uv = reverse
                ? new float[][]{{0,1},{0,0},{1,0},{1,1}}
                : new float[][]{{0,1},{1,1},{1,0},{0,0}};
        float nz = reverse ? -1.0F : 1.0F;
        for (int i = 0; i < 4; i++) {
            vertex(out, matrix, normal, p[i][0], p[i][1], z, uv[i][0], uv[i][1],
                    255, 255, 255, nz, light);
        }
    }

    private static void side(VertexConsumer out, Matrix4f matrix, Matrix3f normal, int light,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz) {
        float[][] p = {{ax,ay,az},{bx,by,az},{bx,by,bz},{ax,ay,bz}};
        float[][] uv = {{u0,v0},{u1,v0},{u1,v1},{u0,v1}};
        for (int i = 0; i < 4; i++) {
            vertex(out, matrix, normal, p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1],
                    155, 160, 178, nx, ny, nz, light);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               int r, int g, int b, float nz, int light) {
        vertex(out, matrix, normal, x, y, z, u, v, r, g, b, 0.0F, 0.0F, nz, light);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               int r, int g, int b, float nx, float ny, float nz, int light) {
        out.vertex(matrix, x, y, z).color(r, g, b, 255).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(light)
                .normal(normal, nx, ny, nz).next();
    }
}
