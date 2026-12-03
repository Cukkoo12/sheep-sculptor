package com.cukkoo.sheepsculptor.mixin;

import com.cukkoo.sheepsculptor.client.ClientSculptHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Hand;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    @Nullable
    public ClientPlayerEntity player;

    @Shadow
    private int itemUseCooldown;

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void sheepSculptor$onDoItemUse(CallbackInfo ci) {
        if (this.player != null && !this.player.isSneaking()) {
            MinecraftClient self = (MinecraftClient) (Object) this;
            if (ClientSculptHandler.trySculptTarget(self)) {
                this.player.swingHand(Hand.MAIN_HAND);
                this.itemUseCooldown = 4;
                ci.cancel();
            }
        }
    }

    @Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
    private void sheepSculptor$onDoItemPick(CallbackInfo ci) {
        MinecraftClient self = (MinecraftClient) (Object) this;
        if (ClientSculptHandler.canOpenRadialMenu(self)) {
            ci.cancel();
        }
    }
}