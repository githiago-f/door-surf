package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Cliente do piloto → servidor: aterrissou torto, derruba o jogador da prancha. */
public record WipeoutPayload(int entityId) implements CustomPayload {
    public static final CustomPayload.Id<WipeoutPayload> ID =
            new CustomPayload.Id<>(Identifier.of(DoorSurf.MOD_ID, "wipeout"));
    public static final PacketCodec<RegistryByteBuf, WipeoutPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, WipeoutPayload::entityId,
            WipeoutPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
