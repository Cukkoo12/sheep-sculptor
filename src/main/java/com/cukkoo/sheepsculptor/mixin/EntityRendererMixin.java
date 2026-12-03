package com.cukkoo.sheepsculptor.mixin;

import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void sheepSculptor$expandSculptedFrustum(
            T entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(entity instanceof SheepEntity sheep) || !(entity instanceof SculptableSheep sculptable)) {
            return;
        }
        if (sheep.isBaby() || (!sculptable.sheepSculptor$hasCustomWool() && !sculptable.sheepSculptor$isSculpting())) {
            return;
        }
        if (!entity.shouldRender(x, y, z)) {
            return;
        }

        SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
        if (grid.isEmpty()) {
            return;
        }

        double maxHoriz = 1.0;
        double minY = 0.0;
        double maxY = 1.5;

        for (int p = 0; p < SheepVoxelGrid.PART_COUNT; p++) {
            int[] b = grid.getPartBounds(p, false);
            if (b == null) continue;

            SheepVoxelGrid.PartSpec s = SheepVoxelGrid.PARTS[p];
            double ox0 = s.originX() + b[0] * s.voxelX();
            double ox1 = s.originX() + (b[3] + 1) * s.voxelX();
            double oy0 = s.originY() + b[1] * s.voxelY();
            double oy1 = s.originY() + (b[4] + 1) * s.voxelY();
            double oz0 = s.originZ() + b[2] * s.voxelZ();
            double oz1 = s.originZ() + (b[5] + 1) * s.voxelZ();

            if (p == SheepVoxelGrid.PART_BODY) {
                double pxMax = Math.max(Math.abs(s.pivotX() + ox0), Math.abs(s.pivotX() + ox1));
                double pzMax = Math.max(Math.abs(s.pivotZ() + oz0), Math.abs(s.pivotZ() + oz1));
                maxHoriz = Math.max(maxHoriz, Math.hypot(pxMax, pzMax));
                minY = Math.min(minY, s.pivotY() + oy0);
                maxY = Math.max(maxY, s.pivotY() + oy1);
            } else {
                double dx = Math.max(Math.abs(ox0), Math.abs(ox1));
                double dy = Math.max(Math.abs(oy0), Math.abs(oy1));
                double dz = Math.max(Math.abs(oz0), Math.abs(oz1));
                double partRadius = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double pivotHoriz = Math.hypot(s.pivotX(), s.pivotZ());
                maxHoriz = Math.max(maxHoriz, pivotHoriz + partRadius);
                minY = Math.min(minY, s.pivotY() - partRadius - 0.6);
                maxY = Math.max(maxY, s.pivotY() + partRadius);
            }
        }

        double pad = 0.5;
        Box sculptBox = new Box(
                sheep.getX() - maxHoriz - pad,
                sheep.getY() + minY - pad,
                sheep.getZ() - maxHoriz - pad,
                sheep.getX() + maxHoriz + pad,
                sheep.getY() + maxY + pad,
                sheep.getZ() + maxHoriz + pad
        );

        if (frustum.isVisible(sculptBox)) {
            cir.setReturnValue(true);
        }
    }
}