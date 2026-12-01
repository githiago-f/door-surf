package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Cliente do piloto → servidor: ângulos atuais da manobra (só para os outros jogadores verem). */
public record TrickStatePayload(int entityId, float spin, float flip, float kick, boolean grab) implements CustomPayload {
    public static final CustomPayload.Id<TrickStatePayload> ID =
            new CustomPayload.Id<>(Identifier.of(DoorSurf.MOD_ID, "trick_state"));
    public static final PacketCodec<RegistryByteBuf, TrickStatePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, TrickStatePayload::entityId,
            PacketCodecs.FLOAT, TrickStatePayload::spin,
            PacketCodecs.FLOAT, TrickStatePayload::flip,
            PacketCodecs.FLOAT, TrickStatePayload::kick,
            PacketCodecs.BOOL, TrickStatePayload::grab,
            TrickStatePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
