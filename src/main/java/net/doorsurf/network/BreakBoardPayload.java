package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Cliente do piloto → servidor: a prancha bateu fora da água e quebrou (dropa a porta). */
public record BreakBoardPayload(int entityId) implements CustomPayload {
    public static final CustomPayload.Id<BreakBoardPayload> ID =
            new CustomPayload.Id<>(Identifier.of(DoorSurf.MOD_ID, "break_board"));
    public static final PacketCodec<RegistryByteBuf, BreakBoardPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, BreakBoardPayload::entityId,
            BreakBoardPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
