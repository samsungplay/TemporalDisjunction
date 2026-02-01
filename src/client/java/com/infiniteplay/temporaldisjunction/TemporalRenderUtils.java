package com.infiniteplay.temporaldisjunction;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

public class TemporalRenderUtils {

    public static void drawFilledCube(MatrixStack ms, VertexConsumerProvider provider,
                                      double x1, double y1, double z1,
                                      double x2, double y2, double z2,
                                      float r, float g, float b, float a) {

        VertexConsumer buffer = provider.getBuffer(RenderLayers.debugQuads());
        Matrix4f mat = ms.peek().getPositionMatrix();

        // 6 faces, defined as quads
        quad(buffer, mat, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, r, g, b, a); // bottom
        quad(buffer, mat, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, r, g, b, a); // top
        quad(buffer, mat, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, r, g, b, a); // front
        quad(buffer, mat, x2, y1, z2, x2, y2, z2, x1, y2, z2, x1, y1, z2, r, g, b, a); // back
        quad(buffer, mat, x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, r, g, b, a); // left
        quad(buffer, mat, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, r, g, b, a); // right

    }

    private static void quad(VertexConsumer buf, Matrix4f mat,
                             double x1, double y1, double z1,
                             double x2, double y2, double z2,
                             double x3, double y3, double z3,
                             double x4, double y4, double z4,
                             float r, float g, float b, float a) {
        buf.vertex(mat, (float) x1, (float) y1, (float) z1).color(r, g, b, a);
        buf.vertex(mat, (float) x2, (float) y2, (float) z2).color(r, g, b, a);
        buf.vertex(mat, (float) x3, (float) y3, (float) z3).color(r, g, b, a);
        buf.vertex(mat, (float) x4, (float) y4, (float) z4).color(r, g, b, a);
    }

    public static void drawLine(MatrixStack ms, VertexConsumerProvider provider,
                                double x1, double y1, double z1,
                                double x2, double y2, double z2,
                                float r, float g, float b, float a) {
        double thickness = 0.01;
        double minX = Math.min(x1, x2) - thickness;
        double minY = Math.min(y1, y2) - thickness;
        double minZ = Math.min(z1, z2) - thickness;
        double maxX = Math.max(x1, x2) + thickness;
        double maxY = Math.max(y1, y2) + thickness;
        double maxZ = Math.max(z1, z2) + thickness;
        drawFilledCube(ms, provider, minX, minY, minZ, maxX, maxY, maxZ, r, g, b, a);
    }

    public static void drawBoxGrid(MatrixStack ms, VertexConsumerProvider provider,
                                   double minX, double minY, double minZ,
                                   double maxX, double maxY, double maxZ,
                                   double step,
                                   float r, float g, float b, float a) {
        // Edges.
        drawLine(ms, provider, minX, minY, minZ, maxX, minY, minZ, r, g, b, a);
        drawLine(ms, provider, minX, minY, maxZ, maxX, minY, maxZ, r, g, b, a);
        drawLine(ms, provider, minX, maxY, minZ, maxX, maxY, minZ, r, g, b, a);
        drawLine(ms, provider, minX, maxY, maxZ, maxX, maxY, maxZ, r, g, b, a);

        drawLine(ms, provider, minX, minY, minZ, minX, maxY, minZ, r, g, b, a);
        drawLine(ms, provider, maxX, minY, minZ, maxX, maxY, minZ, r, g, b, a);
        drawLine(ms, provider, minX, minY, maxZ, minX, maxY, maxZ, r, g, b, a);
        drawLine(ms, provider, maxX, minY, maxZ, maxX, maxY, maxZ, r, g, b, a);

        drawLine(ms, provider, minX, minY, minZ, minX, minY, maxZ, r, g, b, a);
        drawLine(ms, provider, maxX, minY, minZ, maxX, minY, maxZ, r, g, b, a);
        drawLine(ms, provider, minX, maxY, minZ, minX, maxY, maxZ, r, g, b, a);
        drawLine(ms, provider, maxX, maxY, minZ, maxX, maxY, maxZ, r, g, b, a);

        // Grid lines on faces.
        double x = minX;
        while (x <= maxX) {
            drawLine(ms, provider, x, minY, minZ, x, minY, maxZ, r, g, b, a);
            drawLine(ms, provider, x, maxY, minZ, x, maxY, maxZ, r, g, b, a);
            drawLine(ms, provider, x, minY, minZ, x, maxY, minZ, r, g, b, a);
            drawLine(ms, provider, x, minY, maxZ, x, maxY, maxZ, r, g, b, a);
            x += step;
        }

        double z = minZ;
        while (z <= maxZ) {
            drawLine(ms, provider, minX, minY, z, maxX, minY, z, r, g, b, a);
            drawLine(ms, provider, minX, maxY, z, maxX, maxY, z, r, g, b, a);
            drawLine(ms, provider, minX, minY, z, minX, maxY, z, r, g, b, a);
            drawLine(ms, provider, maxX, minY, z, maxX, maxY, z, r, g, b, a);
            z += step;
        }
    }

}
