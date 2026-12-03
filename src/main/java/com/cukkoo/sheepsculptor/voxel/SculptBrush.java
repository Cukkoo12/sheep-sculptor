package com.cukkoo.sheepsculptor.voxel;

import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SculptBrush {
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 4;
    public static final int MIN_LENGTH = 1;
    public static final int MAX_LENGTH = 6;

    public static final int ACTION_CARVE = 0;
    public static final int ACTION_ADD = 1;
    public static final int ACTION_PAINT = 2;

    public enum SculptShape {
        SINGLE(0, "shape.sheepsculptor.single"),
        CUBE(1, "shape.sheepsculptor.cube"),
        SPHERE(2, "shape.sheepsculptor.sphere"),
        LINE_H(3, "shape.sheepsculptor.line_h"),
        LINE_V(4, "shape.sheepsculptor.line_v"),
        PLANE(5, "shape.sheepsculptor.plane"),
        TUNNEL(6, "shape.sheepsculptor.tunnel"),
        CROSS(7, "shape.sheepsculptor.cross");

        public final int id;
        public final String translationKey;

        SculptShape(int id, String translationKey) {
            this.id = id;
            this.translationKey = translationKey;
        }

        public Text getDisplayName() {
            return Text.translatable(this.translationKey);
        }

        public static SculptShape byId(int id) {
            SculptShape[] all = values();
            return (id >= 0 && id < all.length) ? all[id] : SINGLE;
        }
    }

    public static final int[][] FACE_NORMALS = {
            { 1,  0,  0}, // 0: +X
            {-1,  0,  0}, // 1: -X
            { 0,  1,  0}, // 2: +Y
            { 0, -1,  0}, // 3: -Y
            { 0,  0,  1}, // 4: +Z
            { 0,  0, -1}  // 5: -Z
    };

    private SculptBrush() {}

    public static int clampSize(int size) { return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size)); }
    public static int clampLength(int length) { return Math.max(MIN_LENGTH, Math.min(MAX_LENGTH, length)); }

    public static int pack(SculptShape shape, int size, int length, int faceId, int action) {
        int s = shape.id & 0xF;
        int sz = clampSize(size) & 0xF;
        int len = clampLength(length) & 0xF;
        int face = Math.max(0, Math.min(5, faceId)) & 0xF;
        int act = Math.max(0, Math.min(2, action)) & 0xF;
        return s | (sz << 4) | (len << 8) | (face << 12) | (act << 16);
    }

    public static SculptShape unpackShape(int packed) { return SculptShape.byId(packed & 0xF); }
    public static int unpackSize(int packed) { return clampSize((packed >> 4) & 0xF); }
    public static int unpackLength(int packed) { return clampLength((packed >> 8) & 0xF); }
    public static int unpackFace(int packed) {
        int f = (packed >> 12) & 0xF;
        return (f >= 0 && f < 6) ? f : 2;
    }
    public static int unpackAction(int packed) {
        int a = (packed >> 16) & 0xF;
        return (a >= 0 && a <= 2) ? a : ACTION_CARVE;
    }

    public static List<int[]> collectVoxels(
            SheepVoxelGrid grid,
            int part,
            int hx, int hy, int hz,
            int faceId,
            SculptShape shape,
            int rawSize,
            int rawLength,
            boolean forAdd
    ) {
        int size = clampSize(rawSize);
        int length = clampLength(rawLength);
        int f = (faceId >= 0 && faceId < 6) ? faceId : 2;
        int nx = FACE_NORMALS[f][0];
        int ny = FACE_NORMALS[f][1];
        int nz = FACE_NORMALS[f][2];
        int depthSign = forAdd ? 1 : -1;

        int ux, uy, uz;
        int vx, vy, vz;
        if (ny != 0) {
            ux = 1; uy = 0; uz = 0;
            vx = 0; vy = 0; vz = 1;
        } else if (nx != 0) {
            ux = 0; uy = 0; uz = 1;
            vx = 0; vy = 1; vz = 0;
        } else {
            ux = 1; uy = 0; uz = 0;
            vx = 0; vy = 1; vz = 0;
        }

        List<int[]> result = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();

        switch (shape) {
            case SINGLE -> addCandidate(grid, part, hx, hy, hz, forAdd, seen, result);
            case CUBE -> {
                int start = -(size / 2);
                int end = start + size;
                for (int dx = start; dx < end; dx++) {
                    for (int dy = start; dy < end; dy++) {
                        for (int dz = start; dz < end; dz++) {
                            addCandidate(grid, part, hx + dx, hy + dy, hz + dz, forAdd, seen, result);
                        }
                    }
                }
            }
            case SPHERE -> {
                double r = Math.max(0.5, size - 0.35);
                int lim = (int) Math.ceil(r);
                double r2 = r * r;
                for (int dx = -lim; dx <= lim; dx++) {
                    for (int dy = -lim; dy <= lim; dy++) {
                        for (int dz = -lim; dz <= lim; dz++) {
                            if (dx * dx + dy * dy + dz * dz <= r2) {
                                addCandidate(grid, part, hx + dx, hy + dy, hz + dz, forAdd, seen, result);
                            }
                        }
                    }
                }
            }
            case LINE_H -> {
                int lStart = -(length / 2);
                int lEnd = lStart + length;
                int sStart = -(size / 2);
                int sEnd = sStart + size;
                for (int dl = lStart; dl < lEnd; dl++) {
                    for (int ds = sStart; ds < sEnd; ds++) {
                        addCandidate(grid, part,
                                hx + ux * dl + vx * ds,
                                hy + uy * dl + vy * ds,
                                hz + uz * dl + vz * ds,
                                forAdd, seen, result);
                    }
                }
            }
            case LINE_V -> {
                int lStart = -(length / 2);
                int lEnd = lStart + length;
                int sStart = -(size / 2);
                int sEnd = sStart + size;
                for (int dl = lStart; dl < lEnd; dl++) {
                    for (int ds = sStart; ds < sEnd; ds++) {
                        addCandidate(grid, part,
                                hx + vx * dl + ux * ds,
                                hy + vy * dl + uy * ds,
                                hz + vz * dl + uz * ds,
                                forAdd, seen, result);
                    }
                }
            }
            case PLANE -> {
                int lStart = -(length / 2);
                int lEnd = lStart + length;
                for (int du = lStart; du < lEnd; du++) {
                    for (int dv = lStart; dv < lEnd; dv++) {
                        for (int d = 0; d < size; d++) {
                            addCandidate(grid, part,
                                    hx + ux * du + vx * dv + depthSign * nx * d,
                                    hy + uy * du + vy * dv + depthSign * ny * d,
                                    hz + uz * du + vz * dv + depthSign * nz * d,
                                    forAdd, seen, result);
                        }
                    }
                }
            }
            case TUNNEL -> {
                int sStart = -(size / 2);
                int sEnd = sStart + size;
                for (int du = sStart; du < sEnd; du++) {
                    for (int dv = sStart; dv < sEnd; dv++) {
                        for (int d = 0; d < length; d++) {
                            addCandidate(grid, part,
                                    hx + ux * du + vx * dv + depthSign * nx * d,
                                    hy + uy * du + vy * dv + depthSign * ny * d,
                                    hz + uz * du + vz * dv + depthSign * nz * d,
                                    forAdd, seen, result);
                        }
                    }
                }
            }
            case CROSS -> {
                int lStart = -(length / 2);
                int lEnd = lStart + length;
                for (int d = 0; d < size; d++) {
                    for (int du = lStart; du < lEnd; du++) {
                        addCandidate(grid, part,
                                hx + ux * du + depthSign * nx * d,
                                hy + uy * du + depthSign * ny * d,
                                hz + uz * du + depthSign * nz * d,
                                forAdd, seen, result);
                    }
                    for (int dv = lStart; dv < lEnd; dv++) {
                        addCandidate(grid, part,
                                hx + vx * dv + depthSign * nx * d,
                                hy + vy * dv + depthSign * ny * d,
                                hz + vz * dv + depthSign * nz * d,
                                forAdd, seen, result);
                    }
                }
            }
        }

        return result;
    }

    private static void addCandidate(
            SheepVoxelGrid grid, int part, int x, int y, int z,
            boolean forAdd, Set<Integer> seen, List<int[]> out
    ) {
        if (!SheepVoxelGrid.inBounds(part, x, y, z)) return;
        if (forAdd) {
            if (grid.getVoxel(part, x, y, z) || SheepVoxelGrid.isInsideSkin(part, x, y, z)) return;
        } else {
            if (!grid.getVoxel(part, x, y, z)) return;
        }
        if (seen.add(SheepVoxelGrid.packKey(x, y, z))) {
            out.add(new int[]{x, y, z});
        }
    }
}