package com.cukkoo.sheepsculptor.client;

import com.cukkoo.sheepsculptor.network.CarveVoxelPayload;
import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.util.WoolColorUtil;
import com.cukkoo.sheepsculptor.voxel.SculptBrush;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class ClientSculptHandler {
    private static final double CARVE_REACH = 5.0;

    private static SculptBrush.SculptShape currentShape = SculptBrush.SculptShape.SINGLE;
    private static int brushSize = 2;
    private static int brushLength = 3;

    private ClientSculptHandler() {}

    public static SculptBrush.SculptShape getShape() { return currentShape; }
    public static void setShape(SculptBrush.SculptShape shape) { currentShape = shape != null ? shape : SculptBrush.SculptShape.SINGLE; }
    public static int getBrushSize() { return brushSize; }
    public static void setBrushSize(int size) { brushSize = SculptBrush.clampSize(size); }
    public static int getBrushLength() { return brushLength; }
    public static void setBrushLength(int length) { brushLength = SculptBrush.clampLength(length); }

    public static int getActionForStack(ItemStack stack) {
        if (stack.isOf(Items.SHEARS)) return SculptBrush.ACTION_CARVE;
        if (WoolColorUtil.getWoolColor(stack) != null) return SculptBrush.ACTION_ADD;
        if (WoolColorUtil.getDyeColor(stack) != null) return SculptBrush.ACTION_PAINT;
        return -1;
    }

    public static boolean canOpenRadialMenu(MinecraftClient client) {
        if (client.player == null || client.world == null) return false;
        ItemStack stack = client.player.getMainHandStack();
        if (stack.isOf(Items.SHEARS)) return true;
        int action = getActionForStack(stack);
        if (action == -1) return false;
        return !client.world.getEntitiesByClass(
                SheepEntity.class,
                client.player.getBoundingBox().expand(8.0),
                sheep -> !sheep.isBaby()
                        && sheep instanceof SculptableSheep s
                        && s.sheepSculptor$isFrozen()
                        && s.sheepSculptor$isSculpting()
        ).isEmpty();
    }

    public static boolean trySculptTarget(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.isSneaking()) return false;

        ItemStack stack = player.getMainHandStack();
        int action = getActionForStack(stack);
        if (action == -1) return false;

        boolean forAdd = (action == SculptBrush.ACTION_ADD);
        float tickDelta = client.getRenderTickCounter().getTickDelta(false);
        Vec3d eyePos = player.getCameraPosVec(tickDelta);
        Vec3d lookDir = player.getRotationVec(tickDelta);

        VoxelRaycaster.VoxelHit hit = VoxelRaycaster.raycast(client.world, eyePos, lookDir, CARVE_REACH, forAdd);
        if (hit == null) return false;

        if (hit.sheep() instanceof SculptableSheep sculptable) {
            SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
            List<int[]> targets = SculptBrush.collectVoxels(
                    grid, hit.part(), hit.x(), hit.y(), hit.z(),
                    hit.faceId(), currentShape, brushSize, brushLength, forAdd
            );
            if (targets.isEmpty()) return false;

            if (action == SculptBrush.ACTION_CARVE) {
                for (int[] pos : targets) {
                    grid.removeVoxel(hit.part(), pos[0], pos[1], pos[2]);
                }
            } else if (action == SculptBrush.ACTION_ADD) {
                DyeColor c = WoolColorUtil.getWoolColor(stack);
                byte st = (c == null || c == hit.sheep().getColor())
                        ? SheepVoxelGrid.STATE_BASE
                        : SheepVoxelGrid.stateForColor(c);
                for (int[] pos : targets) {
                    grid.setVoxelState(hit.part(), pos[0], pos[1], pos[2], st);
                }
                if (hit.sheep().isSheared()) {
                    hit.sheep().setSheared(false);
                }
            } else if (action == SculptBrush.ACTION_PAINT) {
                DyeColor c = WoolColorUtil.getDyeColor(stack);
                if (c != null) {
                    byte st = SheepVoxelGrid.stateForColor(c);
                    for (int[] pos : targets) {
                        grid.setVoxelState(hit.part(), pos[0], pos[1], pos[2], st);
                    }
                }
            }
        }

        int packed = SculptBrush.pack(currentShape, brushSize, brushLength, hit.faceId(), action);
        ClientPlayNetworking.send(new CarveVoxelPayload(
                hit.sheep().getId(), hit.part(), hit.x(), hit.y(), hit.z(), packed
        ));
        return true;
    }

    public static void renderVoxelSelection(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || player.isSneaking()) return;

        ItemStack stack = player.getMainHandStack();
        int action = getActionForStack(stack);
        if (action == -1) return;

        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        boolean forAdd = (action == SculptBrush.ACTION_ADD);
        float tickDelta = context.tickCounter().getTickDelta(false);
        Vec3d eyePos = player.getCameraPosVec(tickDelta);
        Vec3d lookDir = player.getRotationVec(tickDelta);

        VoxelRaycaster.VoxelHit hit = VoxelRaycaster.raycast(client.world, eyePos, lookDir, CARVE_REACH, forAdd);
        if (hit == null) return;

        SculptableSheep sculptable = (SculptableSheep) hit.sheep();
        SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
        float yaw = sculptable.sheepSculptor$getLockedYaw();
        Vec3d camPos = context.camera().getPos();

        List<int[]> targets = SculptBrush.collectVoxels(
                grid, hit.part(), hit.x(), hit.y(), hit.z(),
                hit.faceId(), currentShape, brushSize, brushLength, forAdd
        );
        if (targets.isEmpty()) return;

        float cr = 1.0F, cg = 0.85F, cb = 0.2F;
        if (action == SculptBrush.ACTION_ADD) {
            cr = 0.25F; cg = 0.95F; cb = 0.45F;
        } else if (action == SculptBrush.ACTION_PAINT) {
            DyeColor c = WoolColorUtil.getDyeColor(stack);
            if (c != null) {
                int argb = SheepEntity.getRgbColor(c);
                cr = ((argb >> 16) & 0xFF) / 255.0F;
                cg = ((argb >> 8) & 0xFF) / 255.0F;
                cb = (argb & 0xFF) / 255.0F;
            }
        }

        SheepVoxelGrid.PartSpec spec = SheepVoxelGrid.PARTS[hit.part()];
        double pad = 0.0018;

        matrices.push();
        matrices.translate(
                hit.sheep().getX() - camPos.x,
                hit.sheep().getY() - camPos.y,
                hit.sheep().getZ() - camPos.z
        );
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));

        VertexConsumer lineConsumer = consumers.getBuffer(RenderLayer.getLines());
        for (int[] pos : targets) {
            double x0 = spec.pivotX() + spec.originX() + pos[0] * spec.voxelX();
            double y0 = spec.pivotY() + spec.originY() + pos[1] * spec.voxelY();
            double z0 = spec.pivotZ() + spec.originZ() + pos[2] * spec.voxelZ();
            boolean isCenter = pos[0] == hit.x() && pos[1] == hit.y() && pos[2] == hit.z();
            WorldRenderer.drawBox(
                    matrices,
                    lineConsumer,
                    x0 - pad, y0 - pad, z0 - pad,
                    x0 + spec.voxelX() + pad, y0 + spec.voxelY() + pad, z0 + spec.voxelZ() + pad,
                    cr, cg, cb, isCenter ? 0.98F : 0.72F
            );
        }
        matrices.pop();
    }
}