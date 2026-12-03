package com.cukkoo.sheepsculptor.voxel;

import it.unimi.dsi.fastutil.ints.Int2ByteMap;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterable;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.Vec3d;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

public class SheepVoxelGrid {
    public static final int PART_BODY = 0;
    public static final int PART_HEAD = 1;
    public static final int PART_LEG_RH = 2;
    public static final int PART_LEG_LH = 3;
    public static final int PART_LEG_RF = 4;
    public static final int PART_LEG_LF = 5;
    public static final int PART_COUNT = 6;

    public static final int MIN_COORD = -120;
    public static final int MAX_COORD = 120;

    public static final byte STATE_EMPTY = 0;
    public static final byte STATE_BASE = 1;

    private static final int SPARSE_MAGIC = 0x53535634; // Sparse format header

    public record PartSpec(
            int id,
            float pivotX, float pivotY, float pivotZ,
            float originX, float originY, float originZ,
            int sizeX, int sizeY, int sizeZ,
            float voxelX, float voxelY, float voxelZ,
            int legacyOffset
    ) {
        public int count() {
            return sizeX * sizeY * sizeZ;
        }
    }

    public static final PartSpec[] PARTS = new PartSpec[PART_COUNT];
    public static final int LEGACY_TOTAL_VOXELS;

    static {
        int offset = 0;

        PARTS[PART_BODY] = createPart(
                PART_BODY, 0.0F, 0.0F, 0.0F,
                -5.75F, 10.25F, -9.75F, 11.5F, 9.5F, 19.5F, 12, 10, 20, offset
        );
        offset += PARTS[PART_BODY].count();

        PARTS[PART_HEAD] = createPart(
                PART_HEAD, 0.0F, 18.0F, 8.0F,
                -3.6F, -2.6F, -2.6F, 7.2F, 7.2F, 7.2F, 8, 8, 8, offset
        );
        offset += PARTS[PART_HEAD].count();

        PARTS[PART_LEG_RH] = createPart(
                PART_LEG_RH, -3.0F, 12.0F, -7.0F,
                -2.5F, -6.5F, -2.5F, 5.0F, 7.0F, 5.0F, 5, 7, 5, offset
        );
        offset += PARTS[PART_LEG_RH].count();

        PARTS[PART_LEG_LH] = createPart(
                PART_LEG_LH, 3.0F, 12.0F, -7.0F,
                -2.5F, -6.5F, -2.5F, 5.0F, 7.0F, 5.0F, 5, 7, 5, offset
        );
        offset += PARTS[PART_LEG_LH].count();

        PARTS[PART_LEG_RF] = createPart(
                PART_LEG_RF, -3.0F, 12.0F, 5.0F,
                -2.5F, -6.5F, -2.5F, 5.0F, 7.0F, 5.0F, 5, 7, 5, offset
        );
        offset += PARTS[PART_LEG_RF].count();

        PARTS[PART_LEG_LF] = createPart(
                PART_LEG_LF, 3.0F, 12.0F, 5.0F,
                -2.5F, -6.5F, -2.5F, 5.0F, 7.0F, 5.0F, 5, 7, 5, offset
        );
        offset += PARTS[PART_LEG_LF].count();

        LEGACY_TOTAL_VOXELS = offset;
    }

    private static PartSpec createPart(
            int id,
            float pivotPxX, float pivotPxY, float pivotPxZ,
            float originPxX, float originPxY, float originPxZ,
            float spanPxX, float spanPxY, float spanPxZ,
            int sizeX, int sizeY, int sizeZ,
            int legacyOffset
    ) {
        return new PartSpec(
                id,
                pivotPxX / 16.0F, pivotPxY / 16.0F, pivotPxZ / 16.0F,
                originPxX / 16.0F, originPxY / 16.0F, originPxZ / 16.0F,
                sizeX, sizeY, sizeZ,
                spanPxX / (sizeX * 16.0F), spanPxY / (sizeY * 16.0F), spanPxZ / (sizeZ * 16.0F),
                legacyOffset
        );
    }

    private final Int2ByteOpenHashMap[] partMaps = new Int2ByteOpenHashMap[PART_COUNT];
    private final int[][] cachedBounds = new int[PART_COUNT][6];
    private final boolean[] boundsDirty = new boolean[PART_COUNT];

    public SheepVoxelGrid() {
        for (int i = 0; i < PART_COUNT; i++) {
            partMaps[i] = new Int2ByteOpenHashMap();
            partMaps[i].defaultReturnValue(STATE_EMPTY);
            boundsDirty[i] = true;
        }
        resetFull();
    }

    public static int packKey(int x, int y, int z) {
        return ((x + 128) & 0xFF) | (((y + 128) & 0xFF) << 8) | (((z + 128) & 0xFF) << 16);
    }

    public static int unpackX(int key) { return (key & 0xFF) - 128; }
    public static int unpackY(int key) { return ((key >> 8) & 0xFF) - 128; }
    public static int unpackZ(int key) { return ((key >> 16) & 0xFF) - 128; }

    public static byte stateForColor(DyeColor color) {
        return (byte) (2 + color.getId());
    }

    public static DyeColor colorFromState(byte state, DyeColor fallback) {
        int val = state & 0xFF;
        if (val >= 2 && val <= 17) {
            return DyeColor.byId(val - 2);
        }
        return fallback;
    }

    public static boolean isInsideSkin(int part, int x, int y, int z) {
        if (part < 0 || part >= PART_COUNT) return false;
        PartSpec spec = PARTS[part];
        if (part == PART_BODY) {
            return (x >= 2 && x < spec.sizeX - 2)
                    && (y >= 2 && y < spec.sizeY - 2)
                    && (z >= 2 && z < spec.sizeZ - 2);
        } else if (part == PART_HEAD) {
            return (x >= 1 && x < spec.sizeX - 1)
                    && (y >= 1 && y < spec.sizeY - 1)
                    && (z >= 1 && z < spec.sizeZ);
        } else {
            return (x >= 1 && x < spec.sizeX - 1)
                    && (z >= 1 && z < spec.sizeZ - 1)
                    && (y >= 0 && y < spec.sizeY - 1);
        }
    }

    public static boolean inBounds(int part, int x, int y, int z) {
        return part >= 0 && part < PART_COUNT
                && x >= MIN_COORD && x <= MAX_COORD
                && y >= MIN_COORD && y <= MAX_COORD
                && z >= MIN_COORD && z <= MAX_COORD;
    }

    public void clearAll() {
        for (int i = 0; i < PART_COUNT; i++) {
            partMaps[i].clear();
            boundsDirty[i] = true;
        }
    }

    public void resetFull() {
        clearAll();
        for (int part = 0; part < PART_COUNT; part++) {
            PartSpec spec = PARTS[part];
            Int2ByteOpenHashMap map = partMaps[part];
            for (int x = 0; x < spec.sizeX; x++) {
                for (int y = 0; y < spec.sizeY; y++) {
                    for (int z = 0; z < spec.sizeZ; z++) {
                        if (!isInsideSkin(part, x, y, z)) {
                            map.put(packKey(x, y, z), STATE_BASE);
                        }
                    }
                }
            }
            boundsDirty[part] = true;
        }
    }

    public boolean getVoxel(int part, int x, int y, int z) {
        return getVoxelState(part, x, y, z) != STATE_EMPTY;
    }

    public byte getVoxelState(int part, int x, int y, int z) {
        if (!inBounds(part, x, y, z)) return STATE_EMPTY;
        return partMaps[part].get(packKey(x, y, z));
    }

    public boolean setVoxelState(int part, int x, int y, int z, byte state) {
        if (!inBounds(part, x, y, z)) return false;
        if (state != STATE_EMPTY && isInsideSkin(part, x, y, z)) return false;
        Int2ByteOpenHashMap map = partMaps[part];
        int key = packKey(x, y, z);
        if (state == STATE_EMPTY) {
            byte prev = map.remove(key);
            if (prev == STATE_EMPTY) return false;
            boundsDirty[part] = true;
            return true;
        } else {
            byte prev = map.put(key, state);
            if (prev == state) return false;
            if (prev == STATE_EMPTY) boundsDirty[part] = true;
            return true;
        }
    }

    public boolean removeVoxel(int part, int x, int y, int z) {
        return setVoxelState(part, x, y, z, STATE_EMPTY);
    }

    public boolean isEmpty() {
        for (int i = 0; i < PART_COUNT; i++) {
            if (!partMaps[i].isEmpty()) return false;
        }
        return true;
    }

    public ObjectIterable<Int2ByteMap.Entry> getPartEntries(int part) {
        return partMaps[part].int2ByteEntrySet();
    }
    public int[] getPartBounds(int part, boolean includeVanillaSkin) {
        Int2ByteOpenHashMap map = partMaps[part];
        if (map.isEmpty() && !includeVanillaSkin) {
            return null;
        }
        if (boundsDirty[part]) {
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (Int2ByteMap.Entry entry : map.int2ByteEntrySet()) {
                int k = entry.getIntKey();
                int x = unpackX(k), y = unpackY(k), z = unpackZ(k);
                if (x < minX) minX = x; if (x > maxX) maxX = x;
                if (y < minY) minY = y; if (y > maxY) maxY = y;
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
            }
            cachedBounds[part][0] = minX;
            cachedBounds[part][1] = minY;
            cachedBounds[part][2] = minZ;
            cachedBounds[part][3] = maxX;
            cachedBounds[part][4] = maxY;
            cachedBounds[part][5] = maxZ;
            boundsDirty[part] = false;
        }

        PartSpec spec = PARTS[part];
        if (map.isEmpty()) {
            return new int[]{0, 0, 0, spec.sizeX - 1, spec.sizeY - 1, spec.sizeZ - 1};
        }
        int[] b = cachedBounds[part];
        if (!includeVanillaSkin) {
            return new int[]{b[0], b[1], b[2], b[3], b[4], b[5]};
        }
        return new int[]{
                Math.min(0, b[0]),
                Math.min(0, b[1]),
                Math.min(0, b[2]),
                Math.max(spec.sizeX - 1, b[3]),
                Math.max(spec.sizeY - 1, b[4]),
                Math.max(spec.sizeZ - 1, b[5])
        };
    }

    public byte[] toByteArray() {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(512);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(baos))) {
            out.writeInt(SPARSE_MAGIC);
            for (int part = 0; part < PART_COUNT; part++) {
                Int2ByteOpenHashMap map = partMaps[part];
                out.writeInt(map.size());
                for (Int2ByteMap.Entry entry : map.int2ByteEntrySet()) {
                    int k = entry.getIntKey();
                    out.writeByte(unpackX(k));
                    out.writeByte(unpackY(k));
                    out.writeByte(unpackZ(k));
                    out.writeByte(entry.getByteValue());
                }
            }
        } catch (IOException ignored) {
        }
        return baos.toByteArray();
    }

    public void fromByteArray(byte[] data) {
        clearAll();
        if (data == null || data.length == 0) return;

        // Sparse format
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)))) {
            int magic = in.readInt();
            if (magic == SPARSE_MAGIC) {
                for (int part = 0; part < PART_COUNT; part++) {
                    int count = in.readInt();
                    Int2ByteOpenHashMap map = partMaps[part];
                    for (int i = 0; i < count; i++) {
                        int x = in.readByte();
                        int y = in.readByte();
                        int z = in.readByte();
                        byte st = in.readByte();
                        if (inBounds(part, x, y, z) && st != STATE_EMPTY && (st & 0xFF) <= 17) {
                            map.put(packKey(x, y, z), st);
                        }
                    }
                    boundsDirty[part] = true;
                }
                return;
            }
        } catch (IOException ignored) {
        }

        // Legacy fallback
        if (data.length == LEGACY_TOTAL_VOXELS) {
            for (int part = 0; part < PART_COUNT; part++) {
                PartSpec spec = PARTS[part];
                Int2ByteOpenHashMap map = partMaps[part];
                for (int y = 0; y < spec.sizeY; y++) {
                    for (int z = 0; z < spec.sizeZ; z++) {
                        for (int x = 0; x < spec.sizeX; x++) {
                            int idx = spec.legacyOffset + (y * spec.sizeZ + z) * spec.sizeX + x;
                            byte st = data[idx];
                            if (st != STATE_EMPTY && (st & 0xFF) <= 17) {
                                map.put(packKey(x, y, z), st);
                            }
                        }
                    }
                }
                boundsDirty[part] = true;
            }
        }
    }

    public static Vec3d voxelCenterToWorld(SheepEntity sheep, int part, int x, int y, int z, float bodyYaw) {
        PartSpec spec = PARTS[part];
        double lx = spec.pivotX + spec.originX + (x + 0.5) * spec.voxelX;
        double ly = spec.pivotY + spec.originY + (y + 0.5) * spec.voxelY;
        double lz = spec.pivotZ + spec.originZ + (z + 0.5) * spec.voxelZ;

        double rad = Math.toRadians(-bodyYaw);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double wx = sheep.getX() + lx * cos + lz * sin;
        double wy = sheep.getY() + ly;
        double wz = sheep.getZ() - lx * sin + lz * cos;
        return new Vec3d(wx, wy, wz);
    }
}