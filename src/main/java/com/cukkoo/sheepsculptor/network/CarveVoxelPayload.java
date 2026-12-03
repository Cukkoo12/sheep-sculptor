package com.cukkoo.sheepsculptor.network;

import com.cukkoo.sheepsculptor.SheepSculptorMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record CarveVoxelPayload(
        int entityId,
        int part,
        int x,
        int y,
        int z,
        int packedBrush
) implements CustomPayload {
    public static final CustomPayload.Id<CarveVoxelPayload> ID =
            new CustomPayload.Id<>(Identifier.of(SheepSculptorMod.MOD_ID, "carve_voxel"));

    public static final PacketCodec<RegistryByteBuf, CarveVoxelPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CarveVoxelPayload::entityId,
            PacketCodecs.VAR_INT, CarveVoxelPayload::part,
            PacketCodecs.VAR_INT, CarveVoxelPayload::x,
            PacketCodecs.VAR_INT, CarveVoxelPayload::y,
            PacketCodecs.VAR_INT, CarveVoxelPayload::z,
            PacketCodecs.VAR_INT, CarveVoxelPayload::packedBrush,
            CarveVoxelPayload::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}