package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente do piloto → servidor: a prancha bateu fora da água e quebrou (dropa a porta). */
public record BreakBoardPayload(int entityId) implements CustomPacketPayload {
    public static final Type<BreakBoardPayload> TYPE = new Type<>(DoorSurf.id("break_board"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BreakBoardPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, BreakBoardPayload::entityId,
            BreakBoardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
