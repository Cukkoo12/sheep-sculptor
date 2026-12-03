package com.cukkoo.sheepsculptor;

import com.cukkoo.sheepsculptor.network.CarveVoxelPayload;
import com.cukkoo.sheepsculptor.network.SyncSculptDataPayload;
import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.util.WoolColorUtil;
import com.cukkoo.sheepsculptor.voxel.SculptBrush;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class SheepSculptorMod implements ModInitializer {
    public static final String MOD_ID = "sheepsculptor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(CarveVoxelPayload.ID, CarveVoxelPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncSculptDataPayload.ID, SyncSculptDataPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(CarveVoxelPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> handleSculptAction(player, payload));
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            if (trackedEntity instanceof SheepEntity sheep && trackedEntity instanceof SculptableSheep sculptable) {
                if (sculptable.sheepSculptor$isFrozen()
                        || sculptable.sheepSculptor$isSculpting()
                        || sculptable.sheepSculptor$hasCustomWool()) {
                    ServerPlayNetworking.send(player, sculptable.sheepSculptor$createSyncPayload(sheep.getId()));
                }
            }
        });

        LOGGER.info("Sheep Sculptor loaded!");
    }

    private static void handleSculptAction(ServerPlayerEntity player, CarveVoxelPayload payload) {
        ServerWorld world = player.getServerWorld();
        Entity entity = world.getEntityById(payload.entityId());
        if (!(entity instanceof SheepEntity sheep) || !(entity instanceof SculptableSheep sculptable)) {
            return;
        }
        if (!sculptable.sheepSculptor$isFrozen() || !sculptable.sheepSculptor$isSculpting()) {
            return;
        }
        if (player.squaredDistanceTo(sheep) > 144.0) {
            return;
        }

        int packed = payload.packedBrush();
        int action = SculptBrush.unpackAction(packed);
        ItemStack mainHand = player.getMainHandStack();
        SheepVoxelGrid grid = sculptable.sheepSculptor$getVoxelGrid();
        float yaw = sculptable.sheepSculptor$getLockedYaw();

        if (action == SculptBrush.ACTION_CARVE) {
            if (!mainHand.isOf(Items.SHEARS)) return;
            List<int[]> targets = SculptBrush.collectVoxels(
                    grid, payload.part(), payload.x(), payload.y(), payload.z(),
                    SculptBrush.unpackFace(packed), SculptBrush.unpackShape(packed),
                    SculptBrush.unpackSize(packed), SculptBrush.unpackLength(packed), false
            );

            int removedCount = 0;
            int particleBudget = 12;
            for (int[] pos : targets) {
                byte oldState = grid.getVoxelState(payload.part(), pos[0], pos[1], pos[2]);
                if (grid.removeVoxel(payload.part(), pos[0], pos[1], pos[2])) {
                    removedCount++;
                    DyeColor dropColor = SheepVoxelGrid.colorFromState(oldState, sheep.getColor());
                    if (particleBudget > 0) {
                        particleBudget--;
                        Vec3d worldPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), pos[0], pos[1], pos[2], yaw);
                        world.spawnParticles(
                                new BlockStateParticleEffect(ParticleTypes.BLOCK, WoolColorUtil.getWoolBlock(dropColor).getDefaultState()),
                                worldPos.x, worldPos.y, worldPos.z, 2, 0.02, 0.02, 0.02, 0.04
                        );
                    }
                    int carved = sculptable.sheepSculptor$incrementCarvedCounter();
                    if (carved % 16 == 0 && !player.isCreative()) {
                        mainHand.damage(1, player, EquipmentSlot.MAINHAND);
                    }
                    if (carved % 64 == 0) {
                        sheep.dropStack(new ItemStack(WoolColorUtil.getWoolBlock(dropColor), 1));
                    }
                }
            }
            if (removedCount == 0) return;

            sculptable.sheepSculptor$setHasCustomWool(true);
            Vec3d centerPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), payload.x(), payload.y(), payload.z(), yaw);
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z,
                    SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 0.5F, 1.3F + world.random.nextFloat() * 0.25F);
            sculptable.sheepSculptor$syncToTracking();

        } else if (action == SculptBrush.ACTION_ADD) {
            DyeColor woolColor = WoolColorUtil.getWoolColor(mainHand);
            if (woolColor == null) return;

            List<int[]> targets = SculptBrush.collectVoxels(
                    grid, payload.part(), payload.x(), payload.y(), payload.z(),
                    SculptBrush.unpackFace(packed), SculptBrush.unpackShape(packed),
                    SculptBrush.unpackSize(packed), SculptBrush.unpackLength(packed), true
            );

            byte targetState = (woolColor == sheep.getColor())
                    ? SheepVoxelGrid.STATE_BASE
                    : SheepVoxelGrid.stateForColor(woolColor);
            BlockStateParticleEffect particle = new BlockStateParticleEffect(
                    ParticleTypes.BLOCK, WoolColorUtil.getWoolBlock(woolColor).getDefaultState()
            );

            int addedCount = 0;
            int particleBudget = 12;
            for (int[] pos : targets) {
                if (!player.isCreative() && mainHand.isEmpty()) break;
                if (grid.setVoxelState(payload.part(), pos[0], pos[1], pos[2], targetState)) {
                    addedCount++;
                    if (particleBudget > 0) {
                        particleBudget--;
                        Vec3d worldPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), pos[0], pos[1], pos[2], yaw);
                        world.spawnParticles(particle, worldPos.x, worldPos.y, worldPos.z, 2, 0.02, 0.02, 0.02, 0.03);
                    }
                    int addedTotal = sculptable.sheepSculptor$incrementAddedCounter();
                    if (addedTotal % 64 == 0 && !player.isCreative()) {
                        mainHand.decrement(1);
                    }
                }
            }
            if (addedCount == 0) return;

            if (sheep.isSheared()) {
                sheep.setSheared(false);
            }
            sculptable.sheepSculptor$setHasCustomWool(true);
            Vec3d centerPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), payload.x(), payload.y(), payload.z(), yaw);
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z,
                    SoundEvents.BLOCK_WOOL_PLACE, SoundCategory.PLAYERS, 0.55F, 1.15F + world.random.nextFloat() * 0.2F);
            sculptable.sheepSculptor$syncToTracking();

        } else if (action == SculptBrush.ACTION_PAINT) {
            DyeColor dyeColor = WoolColorUtil.getDyeColor(mainHand);
            if (dyeColor == null) return;

            List<int[]> targets = SculptBrush.collectVoxels(
                    grid, payload.part(), payload.x(), payload.y(), payload.z(),
                    SculptBrush.unpackFace(packed), SculptBrush.unpackShape(packed),
                    SculptBrush.unpackSize(packed), SculptBrush.unpackLength(packed), false
            );

            byte targetState = SheepVoxelGrid.stateForColor(dyeColor);
            BlockStateParticleEffect particle = new BlockStateParticleEffect(
                    ParticleTypes.BLOCK, WoolColorUtil.getWoolBlock(dyeColor).getDefaultState()
            );

            int paintedCount = 0;
            int particleBudget = 12;
            for (int[] pos : targets) {
                if (!player.isCreative() && mainHand.isEmpty()) break;
                if (grid.setVoxelState(payload.part(), pos[0], pos[1], pos[2], targetState)) {
                    paintedCount++;
                    if (particleBudget > 0) {
                        particleBudget--;
                        Vec3d worldPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), pos[0], pos[1], pos[2], yaw);
                        world.spawnParticles(particle, worldPos.x, worldPos.y, worldPos.z, 2, 0.02, 0.02, 0.02, 0.03);
                    }
                    int paintedTotal = sculptable.sheepSculptor$incrementPaintedCounter();
                    if (paintedTotal % 64 == 0 && !player.isCreative()) {
                        mainHand.decrement(1);
                    }
                }
            }
            if (paintedCount == 0) return;

            sculptable.sheepSculptor$setHasCustomWool(true);
            Vec3d centerPos = SheepVoxelGrid.voxelCenterToWorld(sheep, payload.part(), payload.x(), payload.y(), payload.z(), yaw);
            world.playSound(null, centerPos.x, centerPos.y, centerPos.z,
                    SoundEvents.ITEM_DYE_USE, SoundCategory.PLAYERS, 0.65F, 1.1F + world.random.nextFloat() * 0.2F);
            sculptable.sheepSculptor$syncToTracking();
        }
    }
}