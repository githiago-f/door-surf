package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente do piloto → servidor: aterrissou torto, derruba o jogador da prancha. */
public record WipeoutPayload(int entityId) implements CustomPacketPayload {
    public static final Type<WipeoutPayload> TYPE = new Type<>(DoorSurf.id("wipeout"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WipeoutPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WipeoutPayload::entityId,
            WipeoutPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
