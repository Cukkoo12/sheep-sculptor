package com.cukkoo.sheepsculptor.util;

import com.cukkoo.sheepsculptor.network.SyncSculptDataPayload;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;

public interface SculptableSheep {
    boolean sheepSculptor$isFrozen();
    void sheepSculptor$setFrozen(boolean frozen);

    boolean sheepSculptor$isSculpting();
    void sheepSculptor$setSculpting(boolean sculpting);

    boolean sheepSculptor$hasCustomWool();
    void sheepSculptor$setHasCustomWool(boolean hasCustomWool);

    float sheepSculptor$getLockedYaw();
    void sheepSculptor$setLockedYaw(float yaw);

    SheepVoxelGrid sheepSculptor$getVoxelGrid();
    int sheepSculptor$incrementCarvedCounter();
    int sheepSculptor$incrementAddedCounter();
    int sheepSculptor$incrementPaintedCounter();

    SyncSculptDataPayload sheepSculptor$createSyncPayload(int entityId);
    void sheepSculptor$applySyncPayload(SyncSculptDataPayload payload);
    void sheepSculptor$syncToTracking();
}