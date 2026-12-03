package com.cukkoo.sheepsculptor.client;

import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import it.unimi.dsi.fastutil.ints.Int2ByteMap;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.SheepEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class SculptedWoolFeatureRenderer extends FeatureRenderer<SheepEntity, SheepEntityModel<SheepEntity>> {
    private static final Identifier SHEEP_FUR_TEXTURE = Identifier.ofVanilla("textures/entity/sheep/sheep_fur.png");
    private static final float TEX_W = 64.0F;
    private static final float TEX_H = 32.0F;

    public SculptedWoolFeatureRenderer(FeatureRendererContext<SheepEntity, SheepEntityModel<SheepEntity>> context) {
        super(context);
    }

    @Override
    public void render(
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            SheepEntity sheep,
            float limbAngle,
            float limbDistance,
            float tickDelta,
            float animationProgress,
            float headYaw,
            float headPitch
    ) {
        if (sheep.isInvisible() || sheep.isBaby()) return;
        if (!(sheep instanceof SculptableSheep sculptable)) return;
        if (!sculptable.sheepSculptor$hasCustomWool() && !sculptable.sheepSculptor$isSculpting()) return;

        SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
        if (grid.isEmpty()) return;

        int[] palette = new int[18];
        palette[SheepVoxelGrid.STATE_BASE] = computeSheepColor(sheep, tickDelta);
        for (int c = 0; c < 16; c++) {
            palette[2 + c] = SheepEntity.getRgbColor(DyeColor.byId(c));
        }

        int overlay = LivingEntityRenderer.getOverlay(sheep, 0.0F);
        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(SHEEP_FUR_TEXTURE));
        boolean frozen = sculptable.sheepSculptor$isFrozen();

        matrices.push();
        matrices.translate(0.0F, 1.501F, 0.0F);
        matrices.scale(-1.0F, -1.0F, 1.0F);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));

        // Body
        renderPart(matrices, consumer, grid, SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_BODY], palette, overlay, light);

        // Head
        SheepVoxelGrid.PartSpec headSpec = SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_HEAD];
        matrices.push();
        float neckDrop = frozen ? 0.0F : sheep.getNeckAngle(tickDelta) * (9.0F / 16.0F);
        matrices.translate(headSpec.pivotX(), headSpec.pivotY() - neckDrop, headSpec.pivotZ());
        if (!frozen) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-headYaw));
            float pitchDeg = neckDrop > 0.001F
                    ? (float) Math.toDegrees(sheep.getHeadAngle(tickDelta))
                    : headPitch;
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitchDeg));
        }
        renderPartLocal(matrices.peek(), consumer, grid, headSpec, palette, overlay, light);
        matrices.pop();

        // Legs
        float legPitchA = frozen ? 0.0F : MathHelper.cos(limbAngle * 0.6662F) * 1.4F * limbDistance;
        float legPitchB = frozen ? 0.0F : MathHelper.cos(limbAngle * 0.6662F + (float) Math.PI) * 1.4F * limbDistance;

        renderLeg(matrices, consumer, grid, SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_LEG_RH], legPitchA, palette, overlay, light);
        renderLeg(matrices, consumer, grid, SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_LEG_LH], legPitchB, palette, overlay, light);
        renderLeg(matrices, consumer, grid, SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_LEG_RF], legPitchB, palette, overlay, light);
        renderLeg(matrices, consumer, grid, SheepVoxelGrid.PARTS[SheepVoxelGrid.PART_LEG_LF], legPitchA, palette, overlay, light);

        matrices.pop();
    }

    private static void renderPart(
            MatrixStack matrices, VertexConsumer consumer, SheepVoxelGrid grid,
            SheepVoxelGrid.PartSpec spec, int[] palette, int overlay, int light
    ) {
        matrices.push();
        matrices.translate(spec.pivotX(), spec.pivotY(), spec.pivotZ());
        renderPartLocal(matrices.peek(), consumer, grid, spec, palette, overlay, light);
        matrices.pop();
    }

    private static void renderLeg(
            MatrixStack matrices, VertexConsumer consumer, SheepVoxelGrid grid,
            SheepVoxelGrid.PartSpec spec, float pitchRad, int[] palette, int overlay, int light
    ) {
        matrices.push();
        matrices.translate(spec.pivotX(), spec.pivotY(), spec.pivotZ());
        if (pitchRad != 0.0F) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(pitchRad));
        }
        renderPartLocal(matrices.peek(), consumer, grid, spec, palette, overlay, light);
        matrices.pop();
    }

    private static int computeSheepColor(SheepEntity sheep, float tickDelta) {
        if (sheep.hasCustomName() && "jeb_".equals(sheep.getName().getString())) {
            int n = sheep.age / 25 + sheep.getId();
            int len = DyeColor.values().length;
            DyeColor c1 = DyeColor.byId(n % len);
            DyeColor c2 = DyeColor.byId((n + 1) % len);
            float t = ((float) (sheep.age % 25) + tickDelta) / 25.0F;
            int rgb1 = SheepEntity.getRgbColor(c1);
            int rgb2 = SheepEntity.getRgbColor(c2);
            int r = (int) (((rgb1 >> 16) & 0xFF) * (1.0F - t) + ((rgb2 >> 16) & 0xFF) * t);
            int g = (int) (((rgb1 >> 8) & 0xFF) * (1.0F - t) + ((rgb2 >> 8) & 0xFF) * t);
            int b = (int) ((rgb1 & 0xFF) * (1.0F - t) + (rgb2 & 0xFF) * t);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return SheepEntity.getRgbColor(sheep.getColor());
    }

    private static void renderPartLocal(
            MatrixStack.Entry entry, VertexConsumer consumer, SheepVoxelGrid grid,
            SheepVoxelGrid.PartSpec spec, int[] palette, int overlay, int light
    ) {
        int part = spec.id();
        int w = spec.sizeX();
        int h = spec.sizeY();
        int l = spec.sizeZ();
        float ox = spec.originX();
        float oy = spec.originY();
        float oz = spec.originZ();
        float vx = spec.voxelX();
        float vy = spec.voxelY();
        float vz = spec.voxelZ();

        for (Int2ByteMap.Entry e : grid.getPartEntries(part)) {
            byte state = e.getByteValue();
            if (state == SheepVoxelGrid.STATE_EMPTY) continue;

            int k = e.getIntKey();
            int x = SheepVoxelGrid.unpackX(k);
            int y = SheepVoxelGrid.unpackY(k);
            int z = SheepVoxelGrid.unpackZ(k);

            int argb = palette[state & 0xFF];
            int r = (argb >> 16) & 0xFF;
            int g = (argb >> 8) & 0xFF;
            int b = argb & 0xFF;

            float x0 = ox + x * vx, x1 = x0 + vx;
            float y0 = oy + y * vy, y1 = y0 + vy;
            float z0 = oz + z * vz, z1 = z0 + vz;

            boolean isExtra = (x < 0 || x >= w || y < 0 || y >= h || z < 0 || z >= l);
            if (isExtra) {
                // Per-voxel light/dark wool shade variation for extra blocks
                float shade = 0.84F + ((hash(part, x, y, z) & 0xFF) / 255.0F) * 0.24F;
                r = Math.min(255, Math.round(r * shade));
                g = Math.min(255, Math.round(g * shade));
                b = Math.min(255, Math.round(b * shade));

                if (!grid.getVoxel(part, x, y + 1, z)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 0,
                            x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,
                            0, 1, 0, r, g, b, overlay, light);
                }
                if (!grid.getVoxel(part, x, y - 1, z)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 1,
                            x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,
                            0, -1, 0, r, g, b, overlay, light);
                }
                if (!grid.getVoxel(part, x, y, z + 1)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 2,
                            x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                            0, 0, 1, r, g, b, overlay, light);
                }
                if (!grid.getVoxel(part, x, y, z - 1)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 3,
                            x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                            0, 0, -1, r, g, b, overlay, light);
                }
                if (!grid.getVoxel(part, x + 1, y, z)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 4,
                            x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
                            1, 0, 0, r, g, b, overlay, light);
                }
                if (!grid.getVoxel(part, x - 1, y, z)) {
                    renderExtraFace(entry, consumer, part, x, y, z, 5,
                            x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
                            -1, 0, 0, r, g, b, overlay, light);
                }
                continue;
            }

            float fx0 = x / (float) w, fx1 = (x + 1) / (float) w;
            float fy0 = y / (float) h, fy1 = (y + 1) / (float) h;
            float fz0 = z / (float) l, fz1 = (z + 1) / (float) l;

            // Top (+Y)
            if (!grid.getVoxel(part, x, y + 1, z)) {
                float ux0, ux1, vz0, vz1;
                if (part == SheepVoxelGrid.PART_BODY) {
                    ux0 = u(56, 48, fx0); ux1 = u(56, 48, fx1);
                    vz0 = v(30, 14, fz0); vz1 = v(30, 14, fz1);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    ux0 = u(6, 12, fx0); ux1 = u(6, 12, fx1);
                    vz0 = v(0, 6, fz0); vz1 = v(0, 6, fz1);
                } else {
                    ux0 = u(4, 8, fx0); ux1 = u(4, 8, fx1);
                    vz0 = v(16, 20, fz0); vz1 = v(16, 20, fz1);
                }
                quadUV(entry, consumer,
                        x0, y1, z0, ux0, vz0,
                        x0, y1, z1, ux0, vz1,
                        x1, y1, z1, ux1, vz1,
                        x1, y1, z0, ux1, vz0,
                        0, 1, 0, r, g, b, overlay, light);
            }

            // Bottom (-Y)
            if (!grid.getVoxel(part, x, y - 1, z)) {
                float ux0, ux1, vz0, vz1;
                if (part == SheepVoxelGrid.PART_BODY) {
                    ux0 = u(34, 42, fx0); ux1 = u(34, 42, fx1);
                    vz0 = v(30, 14, fz0); vz1 = v(30, 14, fz1);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    ux0 = u(12, 18, fx0); ux1 = u(12, 18, fx1);
                    vz0 = v(0, 6, fz0); vz1 = v(0, 6, fz1);
                } else {
                    ux0 = u(8, 12, fx0); ux1 = u(8, 12, fx1);
                    vz0 = v(16, 20, fz0); vz1 = v(16, 20, fz1);
                }
                quadUV(entry, consumer,
                        x0, y0, z1, ux0, vz1,
                        x0, y0, z0, ux0, vz0,
                        x1, y0, z0, ux1, vz0,
                        x1, y0, z1, ux1, vz1,
                        0, -1, 0, r, g, b, overlay, light);
            }

            // Front (+Z)
            if (!grid.getVoxel(part, x, y, z + 1)) {
                float ux0, ux1, vy0, vy1;
                if (part == SheepVoxelGrid.PART_BODY) {
                    ux0 = u(34, 42, fx0); ux1 = u(34, 42, fx1);
                    vy0 = v(14, 8, fy0); vy1 = v(14, 8, fy1);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    ux0 = u(6, 12, fx0); ux1 = u(6, 12, fx1);
                    if (z == l - 1) {
                        vy0 = v(12, 6, fy0); vy1 = v(12, 6, fy1);
                    } else {
                        vy0 = v(6, 0, fy0); vy1 = v(6, 0, fy1);
                    }
                } else {
                    ux0 = u(4, 8, fx0); ux1 = u(4, 8, fx1);
                    vy0 = v(26, 20, fy0); vy1 = v(26, 20, fy1);
                }
                quadUV(entry, consumer,
                        x0, y0, z1, ux0, vy0,
                        x1, y0, z1, ux1, vy0,
                        x1, y1, z1, ux1, vy1,
                        x0, y1, z1, ux0, vy1,
                        0, 0, 1, r, g, b, overlay, light);
            }

            // Back (-Z)
            if (!grid.getVoxel(part, x, y, z - 1)) {
                float ux0, ux1, vy0, vy1;
                if (part == SheepVoxelGrid.PART_BODY) {
                    ux0 = u(42, 50, fx0); ux1 = u(42, 50, fx1);
                    vy0 = v(14, 8, fy0); vy1 = v(14, 8, fy1);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    ux0 = u(24, 18, fx0); ux1 = u(24, 18, fx1);
                    vy0 = v(12, 6, fy0); vy1 = v(12, 6, fy1);
                } else {
                    ux0 = u(16, 12, fx0); ux1 = u(16, 12, fx1);
                    vy0 = v(26, 20, fy0); vy1 = v(26, 20, fy1);
                }
                quadUV(entry, consumer,
                        x1, y0, z0, ux1, vy0,
                        x0, y0, z0, ux0, vy0,
                        x0, y1, z0, ux0, vy1,
                        x1, y1, z0, ux1, vy1,
                        0, 0, -1, r, g, b, overlay, light);
            }

            // Left (+X)
            if (!grid.getVoxel(part, x + 1, y, z)) {
                if (part == SheepVoxelGrid.PART_BODY) {
                    float uy0 = u(42, 48, fy0), uy1 = u(42, 48, fy1);
                    float vz0 = v(30, 14, fz0), vz1 = v(30, 14, fz1);
                    quadUV(entry, consumer,
                            x1, y0, z1, uy0, vz1,
                            x1, y0, z0, uy0, vz0,
                            x1, y1, z0, uy1, vz0,
                            x1, y1, z1, uy1, vz1,
                            1, 0, 0, r, g, b, overlay, light);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    float uz0 = u(18, 12, fz0), uz1 = u(18, 12, fz1);
                    float vy0 = v(12, 6, fy0), vy1 = v(12, 6, fy1);
                    quadUV(entry, consumer,
                            x1, y0, z1, uz1, vy0,
                            x1, y0, z0, uz0, vy0,
                            x1, y1, z0, uz0, vy1,
                            x1, y1, z1, uz1, vy1,
                            1, 0, 0, r, g, b, overlay, light);
                } else {
                    float uz0 = u(12, 8, fz0), uz1 = u(12, 8, fz1);
                    float vy0 = v(26, 20, fy0), vy1 = v(26, 20, fy1);
                    quadUV(entry, consumer,
                            x1, y0, z1, uz1, vy0,
                            x1, y0, z0, uz0, vy0,
                            x1, y1, z0, uz0, vy1,
                            x1, y1, z1, uz1, vy1,
                            1, 0, 0, r, g, b, overlay, light);
                }
            }

            // Right (-X)
            if (!grid.getVoxel(part, x - 1, y, z)) {
                if (part == SheepVoxelGrid.PART_BODY) {
                    float uy0 = u(34, 28, fy0), uy1 = u(34, 28, fy1);
                    float vz0 = v(30, 14, fz0), vz1 = v(30, 14, fz1);
                    quadUV(entry, consumer,
                            x0, y0, z0, uy0, vz0,
                            x0, y0, z1, uy0, vz1,
                            x0, y1, z1, uy1, vz1,
                            x0, y1, z0, uy1, vz0,
                            -1, 0, 0, r, g, b, overlay, light);
                } else if (part == SheepVoxelGrid.PART_HEAD) {
                    float uz0 = u(0, 6, fz0), uz1 = u(0, 6, fz1);
                    float vy0 = v(12, 6, fy0), vy1 = v(12, 6, fy1);
                    quadUV(entry, consumer,
                            x0, y0, z0, uz0, vy0,
                            x0, y0, z1, uz1, vy0,
                            x0, y1, z1, uz1, vy1,
                            x0, y1, z0, uz0, vy1,
                            -1, 0, 0, r, g, b, overlay, light);
                } else {
                    float uz0 = u(0, 4, fz0), uz1 = u(0, 4, fz1);
                    float vy0 = v(26, 20, fy0), vy1 = v(26, 20, fy1);
                    quadUV(entry, consumer,
                            x0, y0, z0, uz0, vy0,
                            x0, y0, z1, uz1, vy0,
                            x0, y1, z1, uz1, vy1,
                            x0, y1, z0, uz0, vy1,
                            -1, 0, 0, r, g, b, overlay, light);
                }
            }
        }
    }

    // Samples a deterministic wool pixel from the sheep back texture region
    private static void renderExtraFace(
            MatrixStack.Entry entry, VertexConsumer consumer,
            int part, int x, int y, int z, int face,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int r, int g, int b, int overlay, int light
    ) {
        int h = hash(x, y, z, part * 7 + face);
        int tx = 48 + Math.floorMod(h, 8);
        int ty = 14 + Math.floorMod(h >>> 8, 16);
        float u0 = tx / TEX_W;
        float u1 = (tx + 1) / TEX_W;
        float v0 = ty / TEX_H;
        float v1 = (ty + 1) / TEX_H;
        quadUV(entry, consumer,
                x0, y0, z0, u0, v1,
                x1, y1, z1, u1, v1,
                x2, y2, z2, u1, v0,
                x3, y3, z3, u0, v0,
                nx, ny, nz, r, g, b, overlay, light);
    }

    private static int hash(int a, int b, int c, int d) {
        int h = a * 374761393 + b * 668265263 + c * 2147483647 + d * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static float u(float minPx, float maxPx, float t) {
        return (minPx + (maxPx - minPx) * t) / TEX_W;
    }

    private static float v(float minPx, float maxPx, float t) {
        return (minPx + (maxPx - minPx) * t) / TEX_H;
    }

    private static void quadUV(
            MatrixStack.Entry entry, VertexConsumer consumer,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float nx, float ny, float nz,
            int r, int g, int b, int overlay, int light
    ) {
        consumer.vertex(entry, x0, y0, z0).color(r, g, b, 255).texture(u0, v0).overlay(overlay).light(light).normal(entry, nx, ny, nz);
        consumer.vertex(entry, x1, y1, z1).color(r, g, b, 255).texture(u1, v1).overlay(overlay).light(light).normal(entry, nx, ny, nz);
        consumer.vertex(entry, x2, y2, z2).color(r, g, b, 255).texture(u2, v2).overlay(overlay).light(light).normal(entry, nx, ny, nz);
        consumer.vertex(entry, x3, y3, z3).color(r, g, b, 255).texture(u3, v3).overlay(overlay).light(light).normal(entry, nx, ny, nz);
    }
}