package com.cukkoo.sheepsculptor.network;

import com.cukkoo.sheepsculptor.SheepSculptorMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SyncSculptDataPayload(
        int entityId,
        boolean frozen,
        boolean sculpting,
        boolean hasCustomWool,
        float lockedYaw,
        byte[] voxelBytes
) implements CustomPayload {
    public static final CustomPayload.Id<SyncSculptDataPayload> ID =
            new CustomPayload.Id<>(Identifier.of(SheepSculptorMod.MOD_ID, "sync_sculpt_data"));

    public static final PacketCodec<RegistryByteBuf, SyncSculptDataPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, SyncSculptDataPayload::entityId,
            PacketCodecs.BOOL, SyncSculptDataPayload::frozen,
            PacketCodecs.BOOL, SyncSculptDataPayload::sculpting,
            PacketCodecs.BOOL, SyncSculptDataPayload::hasCustomWool,
            PacketCodecs.FLOAT, SyncSculptDataPayload::lockedYaw,
            PacketCodecs.BYTE_ARRAY, SyncSculptDataPayload::voxelBytes,
            SyncSculptDataPayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
