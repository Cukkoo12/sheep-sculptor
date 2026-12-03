package com.cukkoo.sheepsculptor.mixin;

import com.cukkoo.sheepsculptor.network.SyncSculptDataPayload;
import com.cukkoo.sheepsculptor.util.SculptableSheep;
import com.cukkoo.sheepsculptor.util.WoolColorUtil;
import com.cukkoo.sheepsculptor.voxel.SheepVoxelGrid;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SheepEntity.class)
public abstract class SheepEntityMixin implements SculptableSheep {
    @Unique private boolean sheepSculptor$frozen = false;
    @Unique private boolean sheepSculptor$sculpting = false;
    @Unique private boolean sheepSculptor$hasCustomWool = false;
    @Unique private float sheepSculptor$lockedYaw = 0.0F;
    @Unique private int sheepSculptor$carvedCounter = 0;
    @Unique private int sheepSculptor$addedCounter = 0;
    @Unique private int sheepSculptor$paintedCounter = 0;
    @Unique private final SheepVoxelGrid sheepSculptor$voxelGrid = new SheepVoxelGrid();

    @Inject(method = "interactMob", at = @At("HEAD"), cancellable = true)
    private void sheepSculptor$onInteractMob(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (hand != Hand.MAIN_HAND) return;
        SheepEntity self = (SheepEntity) (Object) this;
        ItemStack stack = player.getStackInHand(hand);

        // Stick: freeze or unfreeze
        if (stack.isOf(Items.STICK)) {
            if (!self.getWorld().isClient) {
                if (self.isBaby()) {
                    player.sendMessage(Text.translatable("message.sheepsculptor.baby_freeze"), true);
                    cir.setReturnValue(ActionResult.FAIL);
                    return;
                }

                boolean nextFrozen = !this.sheepSculptor$frozen;
                this.sheepSculptor$frozen = nextFrozen;

                if (nextFrozen) {
                    this.sheepSculptor$lockedYaw = self.getBodyYaw();
                    self.setAiDisabled(true);
                    self.setVelocity(Vec3d.ZERO);
                    self.getWorld().playSound(null, self.getX(), self.getY(), self.getZ(),
                            SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8F, 1.2F);
                    player.sendMessage(Text.translatable("message.sheepsculptor.frozen"), true);
                } else {
                    if (this.sheepSculptor$sculpting && this.sheepSculptor$voxelGrid.isEmpty()) {
                        self.setSheared(true);
                        this.sheepSculptor$hasCustomWool = false;
                    }
                    this.sheepSculptor$sculpting = false;
                    self.setAiDisabled(false);
                    self.getWorld().playSound(null, self.getX(), self.getY(), self.getZ(),
                            SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8F, 0.8F);
                    player.sendMessage(Text.translatable("message.sheepsculptor.unfrozen"), true);
                }
                this.sheepSculptor$syncToTracking();
            }
            cir.setReturnValue(ActionResult.success(self.getWorld().isClient));
            return;
        }

        // Block vanilla dyeing while frozen
        if ((this.sheepSculptor$frozen || this.sheepSculptor$sculpting) && WoolColorUtil.getDyeColor(stack) != null) {
            if (!self.getWorld().isClient && !this.sheepSculptor$sculpting) {
                player.sendMessage(Text.translatable("message.sheepsculptor.open_paint_hint"), true);
            }
            cir.setReturnValue(ActionResult.CONSUME);
            return;
        }

        // Shears: toggle sculpt mode
        if (stack.isOf(Items.SHEARS)) {
            if (player.isSneaking()) {
                if (!self.getWorld().isClient) {
                    if (!this.sheepSculptor$frozen) {
                        player.sendMessage(Text.translatable("message.sheepsculptor.freeze_first"), true);
                        cir.setReturnValue(ActionResult.FAIL);
                        return;
                    }
                    if (self.isBaby()) {
                        player.sendMessage(Text.translatable("message.sheepsculptor.baby_sculpt"), true);
                        cir.setReturnValue(ActionResult.FAIL);
                        return;
                    }

                    boolean nextSculpting = !this.sheepSculptor$sculpting;
                    this.sheepSculptor$sculpting = nextSculpting;

                    if (nextSculpting) {
                        if (!this.sheepSculptor$hasCustomWool) {
                            if (self.isSheared()) {
                                this.sheepSculptor$voxelGrid.clearAll();
                            } else {
                                this.sheepSculptor$voxelGrid.resetFull();
                            }
                            this.sheepSculptor$hasCustomWool = true;
                        }
                        self.getWorld().playSound(null, self.getX(), self.getY(), self.getZ(),
                                SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 0.8F, 1.1F);
                        player.sendMessage(Text.translatable("message.sheepsculptor.sculpt_on"), true);
                    } else {
                        if (this.sheepSculptor$voxelGrid.isEmpty()) {
                            self.setSheared(true);
                            this.sheepSculptor$hasCustomWool = false;
                        }
                        self.getWorld().playSound(null, self.getX(), self.getY(), self.getZ(),
                                SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.7F, 1.2F);
                        player.sendMessage(Text.translatable("message.sheepsculptor.sculpt_off"), true);
                    }
                    this.sheepSculptor$syncToTracking();
                }
                cir.setReturnValue(ActionResult.success(self.getWorld().isClient));
                return;
            } else if (this.sheepSculptor$frozen || this.sheepSculptor$sculpting) {
                if (!self.getWorld().isClient && !this.sheepSculptor$sculpting) {
                    player.sendMessage(Text.translatable("message.sheepsculptor.open_sculpt_hint"), true);
                }
                cir.setReturnValue(ActionResult.CONSUME);
                return;
            } else if (this.sheepSculptor$hasCustomWool && !self.getWorld().isClient) {
                this.sheepSculptor$hasCustomWool = false;
                this.sheepSculptor$syncToTracking();
            }
        }
    }

    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void sheepSculptor$onTickMovement(CallbackInfo ci) {
        if (this.sheepSculptor$frozen) {
            SheepEntity self = (SheepEntity) (Object) this;
            self.setVelocity(Vec3d.ZERO);
            self.setYaw(this.sheepSculptor$lockedYaw);
            self.setBodyYaw(this.sheepSculptor$lockedYaw);
            self.setHeadYaw(this.sheepSculptor$lockedYaw);
            self.prevYaw = this.sheepSculptor$lockedYaw;
            self.prevBodyYaw = this.sheepSculptor$lockedYaw;
            self.prevHeadYaw = this.sheepSculptor$lockedYaw;
            self.setPitch(0.0F);
            self.prevPitch = 0.0F;
        }
    }

    @Inject(method = "onEatingGrass", at = @At("TAIL"))
    private void sheepSculptor$onEatingGrass(CallbackInfo ci) {
        SheepEntity self = (SheepEntity) (Object) this;
        if (!self.getWorld().isClient && this.sheepSculptor$hasCustomWool && self.isSheared()) {
            this.sheepSculptor$hasCustomWool = false;
            this.sheepSculptor$voxelGrid.resetFull();
            this.sheepSculptor$syncToTracking();
        }
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void sheepSculptor$writeNbt(NbtCompound nbt, CallbackInfo ci) {
        nbt.putBoolean("SheepSculptorFrozen", this.sheepSculptor$frozen);
        nbt.putBoolean("SheepSculptorSculpting", this.sheepSculptor$sculpting);
        nbt.putBoolean("SheepSculptorHasCustom", this.sheepSculptor$hasCustomWool);
        nbt.putFloat("SheepSculptorLockedYaw", this.sheepSculptor$lockedYaw);
        nbt.putInt("SheepSculptorCarvedCount", this.sheepSculptor$carvedCounter);
        nbt.putInt("SheepSculptorAddedCount", this.sheepSculptor$addedCounter);
        nbt.putInt("SheepSculptorPaintedCount", this.sheepSculptor$paintedCounter);
        if (this.sheepSculptor$hasCustomWool) {
            nbt.putInt("SheepSculptorGridVer", 4);
            nbt.putByteArray("SheepSculptorVoxels", this.sheepSculptor$voxelGrid.toByteArray());
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void sheepSculptor$readNbt(NbtCompound nbt, CallbackInfo ci) {
        this.sheepSculptor$frozen = nbt.getBoolean("SheepSculptorFrozen");
        this.sheepSculptor$sculpting = nbt.getBoolean("SheepSculptorSculpting");
        this.sheepSculptor$hasCustomWool = nbt.getBoolean("SheepSculptorHasCustom");
        this.sheepSculptor$lockedYaw = nbt.getFloat("SheepSculptorLockedYaw");
        this.sheepSculptor$carvedCounter = nbt.getInt("SheepSculptorCarvedCount");
        this.sheepSculptor$addedCounter = nbt.getInt("SheepSculptorAddedCount");
        this.sheepSculptor$paintedCounter = nbt.getInt("SheepSculptorPaintedCount");
        int ver = nbt.getInt("SheepSculptorGridVer");
        if (this.sheepSculptor$hasCustomWool && (ver == 4 || ver == 3) && nbt.contains("SheepSculptorVoxels")) {
            this.sheepSculptor$voxelGrid.fromByteArray(nbt.getByteArray("SheepSculptorVoxels"));
        } else {
            this.sheepSculptor$voxelGrid.resetFull();
        }
    }

    @Override public boolean sheepSculptor$isFrozen() { return this.sheepSculptor$frozen; }
    @Override public void sheepSculptor$setFrozen(boolean frozen) { this.sheepSculptor$frozen = frozen; }
    @Override public boolean sheepSculptor$isSculpting() { return this.sheepSculptor$sculpting; }
    @Override public void sheepSculptor$setSculpting(boolean sculpting) { this.sheepSculptor$sculpting = sculpting; }
    @Override public boolean sheepSculptor$hasCustomWool() { return this.sheepSculptor$hasCustomWool; }
    @Override public void sheepSculptor$setHasCustomWool(boolean hasCustomWool) { this.sheepSculptor$hasCustomWool = hasCustomWool; }
    @Override public float sheepSculptor$getLockedYaw() { return this.sheepSculptor$lockedYaw; }
    @Override public void sheepSculptor$setLockedYaw(float yaw) { this.sheepSculptor$lockedYaw = yaw; }
    @Override public SheepVoxelGrid sheepSculptor$getVoxelGrid() { return this.sheepSculptor$voxelGrid; }
    @Override public int sheepSculptor$incrementCarvedCounter() { return ++this.sheepSculptor$carvedCounter; }
    @Override public int sheepSculptor$incrementAddedCounter() { return ++this.sheepSculptor$addedCounter; }
    @Override public int sheepSculptor$incrementPaintedCounter() { return ++this.sheepSculptor$paintedCounter; }

    @Override
    public SyncSculptDataPayload sheepSculptor$createSyncPayload(int entityId) {
        return new SyncSculptDataPayload(
                entityId,
                this.sheepSculptor$frozen,
                this.sheepSculptor$sculpting,
                this.sheepSculptor$hasCustomWool,
                this.sheepSculptor$lockedYaw,
                this.sheepSculptor$hasCustomWool ? this.sheepSculptor$voxelGrid.toByteArray() : new byte[0]
        );
    }

    @Override
    public void sheepSculptor$applySyncPayload(SyncSculptDataPayload payload) {
        this.sheepSculptor$frozen = payload.frozen();
        this.sheepSculptor$sculpting = payload.sculpting();
        this.sheepSculptor$hasCustomWool = payload.hasCustomWool();
        this.sheepSculptor$lockedYaw = payload.lockedYaw();
        if (payload.hasCustomWool()) {
            this.sheepSculptor$voxelGrid.fromByteArray(payload.voxelBytes());
        } else {
            this.sheepSculptor$voxelGrid.resetFull();
        }
    }

    @Override
    public void sheepSculptor$syncToTracking() {
        SheepEntity self = (SheepEntity) (Object) this;
        if (self.getWorld().isClient) return;
        SyncSculptDataPayload payload = this.sheepSculptor$createSyncPayload(self.getId());
        for (ServerPlayerEntity player : PlayerLookup.tracking(self)) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}