package net.doorsurf.network;

import net.doorsurf.DoorSurf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente do piloto → servidor: ângulos atuais da manobra (só para os outros jogadores verem). */
public record TrickStatePayload(int entityId, float spin, float flip, float kick, boolean grab) implements CustomPacketPayload {
    public static final Type<TrickStatePayload> TYPE = new Type<>(DoorSurf.id("trick_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TrickStatePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TrickStatePayload::entityId,
            ByteBufCodecs.FLOAT, TrickStatePayload::spin,
            ByteBufCodecs.FLOAT, TrickStatePayload::flip,
            ByteBufCodecs.FLOAT, TrickStatePayload::kick,
            ByteBufCodecs.BOOL, TrickStatePayload::grab,
            TrickStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
