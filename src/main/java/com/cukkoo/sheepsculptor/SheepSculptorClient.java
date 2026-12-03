package com.cukkoo.sheepsculptor;

import com.cukkoo.sheepsculptor.client.ClientSculptHandler;
import com.cukkoo.sheepsculptor.client.SculptRadialScreen;
import com.cukkoo.sheepsculptor.client.SculptedWoolFeatureRenderer;
import com.cukkoo.sheepsculptor.network.SyncSculptDataPayload;
import com.cukkoo.sheepsculptor.util.SculptableSheep;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.entity.SheepEntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import org.lwjgl.glfw.GLFW;

public class SheepSculptorClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SyncSculptDataPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                if (context.client().world == null) return;
                Entity entity = context.client().world.getEntityById(payload.entityId());
                if (entity instanceof SculptableSheep sculptable) {
                    sculptable.sheepSculptor$applySyncPayload(payload);
                }
            });
        });

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityType == EntityType.SHEEP && entityRenderer instanceof SheepEntityRenderer sheepRenderer) {
                registrationHelper.register(new SculptedWoolFeatureRenderer(sheepRenderer));
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(ClientSculptHandler::renderVoxelSelection);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen == null && ClientSculptHandler.canOpenRadialMenu(client)) {
                long window = client.getWindow().getHandle();
                if (GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS) {
                    client.setScreen(new SculptRadialScreen());
                }
            }
        });
    }
}