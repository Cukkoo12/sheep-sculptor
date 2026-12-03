package com.cukkoo.sheepsculptor.client;

import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.voxel.SculptBrush;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public final class VoxelRaycaster {
    private VoxelRaycaster() {}

    public record VoxelHit(SheepEntity sheep, int part, int x, int y, int z, int faceId, double distance) {}

    public static VoxelHit raycast(World world, Vec3d rayOrigin, Vec3d rayDir, double maxDistance, boolean forAdd) {
        Box searchBox = new Box(rayOrigin, rayOrigin.add(rayDir.multiply(maxDistance))).expand(8.0);
        List<SheepEntity> candidates = world.getEntitiesByClass(
                SheepEntity.class,
                searchBox,
                sheep -> !sheep.isBaby()
                        && sheep instanceof SculptableSheep s
                        && s.sheepSculptor$isFrozen()
                        && s.sheepSculptor$isSculpting()
        );

        VoxelHit closest = null;
        for (SheepEntity sheep : candidates) {
            SculptableSheep sculptable = (SculptableSheep) sheep;
            SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
            float yaw = sculptable.sheepSculptor$getLockedYaw();

            double rad = Math.toRadians(yaw);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);

            double ox = rayOrigin.x - sheep.getX();
            double oy = rayOrigin.y - sheep.getY();
            double oz = rayOrigin.z - sheep.getZ();

            Vec3d localOrigin = new Vec3d(ox * cos + oz * sin, oy, -ox * sin + oz * cos);
            Vec3d localDir = new Vec3d(rayDir.x * cos + rayDir.z * sin, rayDir.y, -rayDir.x * sin + rayDir.z * cos).normalize();

            for (int part = 0; part < SheepVoxelGrid.PART_COUNT; part++) {
                double limit = closest != null ? closest.distance() : maxDistance;
                VoxelHit hit = raycastPart(sheep, grid, SheepVoxelGrid.PARTS[part], localOrigin, localDir, limit, forAdd);
                if (hit != null) {
                    closest = hit;
                }
            }
        }

        return closest;
    }

    private static VoxelHit raycastPart(
            SheepEntity sheep,
            SheepVoxelGrid grid,
            SheepVoxelGrid.PartSpec spec,
            Vec3d origin,
            Vec3d dir,
            double maxDist,
            boolean forAdd
    ) {
        int[] bounds = grid.getPartBounds(spec.id(), forAdd);
        if (bounds == null) return null;

        double baseX = spec.pivotX() + spec.originX();
        double baseY = spec.pivotY() + spec.originY();
        double baseZ = spec.pivotZ() + spec.originZ();

        double vxSize = spec.voxelX();
        double vySize = spec.voxelY();
        double vzSize = spec.voxelZ();

        double minX = baseX + bounds[0] * vxSize;
        double minY = baseY + bounds[1] * vySize;
        double minZ = baseZ + bounds[2] * vzSize;

        double maxX = baseX + (bounds[3] + 1) * vxSize;
        double maxY = baseY + (bounds[4] + 1) * vySize;
        double maxZ = baseZ + (bounds[5] + 1) * vzSize;

        double tMin = 0.0;
        double tMax = maxDist;
        int entryFace = 2;

        double[] o = {origin.x, origin.y, origin.z};
        double[] d = {dir.x, dir.y, dir.z};
        double[] bMin = {minX, minY, minZ};
        double[] bMax = {maxX, maxY, maxZ};

        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-9) {
                if (o[i] < bMin[i] || o[i] > bMax[i]) return null;
            } else {
                double invD = 1.0 / d[i];
                double t1 = (bMin[i] - o[i]) * invD;
                double t2 = (bMax[i] - o[i]) * invD;
                int faceIfT1 = i * 2 + 1;
                if (t1 > t2) {
                    double tmp = t1; t1 = t2; t2 = tmp;
                    faceIfT1 = i * 2;
                }
                if (t1 > tMin) {
                    tMin = t1;
                    entryFace = faceIfT1;
                }
                tMax = Math.min(tMax, t2);
                if (tMin > tMax) return null;
            }
        }

        double startT = Math.max(0.0, tMin) + 1e-5;
        if (startT > tMax) return null;

        int vx = clamp((int) Math.floor((origin.x + dir.x * startT - baseX) / vxSize), bounds[0], bounds[3]);
        int vy = clamp((int) Math.floor((origin.y + dir.y * startT - baseY) / vySize), bounds[1], bounds[4]);
        int vz = clamp((int) Math.floor((origin.z + dir.z * startT - baseZ) / vzSize), bounds[2], bounds[5]);

        int stepX = dir.x > 0 ? 1 : (dir.x < 0 ? -1 : 0);
        int stepY = dir.y > 0 ? 1 : (dir.y < 0 ? -1 : 0);
        int stepZ = dir.z > 0 ? 1 : (dir.z < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(vxSize / dir.x) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? Math.abs(vySize / dir.y) : Double.POSITIVE_INFINITY;
        double tDeltaZ = stepZ != 0 ? Math.abs(vzSize / dir.z) : Double.POSITIVE_INFINITY;

        double nextBoundaryX = baseX + (vx + (stepX > 0 ? 1 : 0)) * vxSize;
        double nextBoundaryY = baseY + (vy + (stepY > 0 ? 1 : 0)) * vySize;
        double nextBoundaryZ = baseZ + (vz + (stepZ > 0 ? 1 : 0)) * vzSize;

        double tMaxX = stepX != 0 ? (nextBoundaryX - origin.x) / dir.x : Double.POSITIVE_INFINITY;
        double tMaxY = stepY != 0 ? (nextBoundaryY - origin.y) / dir.y : Double.POSITIVE_INFINITY;
        double tMaxZ = stepZ != 0 ? (nextBoundaryZ - origin.z) / dir.z : Double.POSITIVE_INFINITY;

        double currentT = startT;
        int currentFace = entryFace;
        int maxSteps = (bounds[3] - bounds[0] + 1) + (bounds[4] - bounds[1] + 1) + (bounds[5] - bounds[2] + 1) + 4;

        for (int step = 0; step < maxSteps; step++) {
            if (vx < bounds[0] || vx > bounds[3] || vy < bounds[1] || vy > bounds[4] || vz < bounds[2] || vz > bounds[5]) {
                break;
            }
            if (currentT > tMax) {
                break;
            }

            boolean hasWool = grid.getVoxel(spec.id(), vx, vy, vz);
            if (!forAdd) {
                if (hasWool) {
                    return new VoxelHit(sheep, spec.id(), vx, vy, vz, currentFace, currentT);
                }
            } else {
                boolean isSkin = SheepVoxelGrid.isInsideSkin(spec.id(), vx, vy, vz);
                if (hasWool || isSkin) {
                    int[] n = SculptBrush.FACE_NORMALS[currentFace];
                    int ax = vx + n[0];
                    int ay = vy + n[1];
                    int az = vz + n[2];
                    if (SheepVoxelGrid.inBounds(spec.id(), ax, ay, az)
                            && !grid.getVoxel(spec.id(), ax, ay, az)
                            && !SheepVoxelGrid.isInsideSkin(spec.id(), ax, ay, az)) {
                        return new VoxelHit(sheep, spec.id(), ax, ay, az, currentFace, currentT);
                    }
                    return null;
                }
            }

            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                currentT = tMaxX;
                tMaxX += tDeltaX;
                vx += stepX;
                currentFace = stepX > 0 ? 1 : 0;
            } else if (tMaxY < tMaxZ) {
                currentT = tMaxY;
                tMaxY += tDeltaY;
                vy += stepY;
                currentFace = stepY > 0 ? 3 : 2;
            } else {
                currentT = tMaxZ;
                tMaxZ += tDeltaZ;
                vz += stepZ;
                currentFace = stepZ > 0 ? 5 : 4;
            }
        }

        return null;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}