package net.levelz.network.packet;

import net.levelz.LevelzMain;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Overall levels of other players, shown in the player list and on name tags. */
public record PlayerLevelsPacket(Map<UUID, Integer> levels) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PlayerLevelsPacket> PACKET_ID = new CustomPacketPayload.Type<>(LevelzMain.identifierOf("player_levels_packet"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Map<UUID, Integer>> LEVELS_CODEC = ByteBufCodecs.map(HashMap::new, UUIDUtil.STREAM_CODEC, ByteBufCodecs.VAR_INT);

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerLevelsPacket> PACKET_CODEC = LEVELS_CODEC.map(PlayerLevelsPacket::new, PlayerLevelsPacket::levels);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return PACKET_ID;
    }

}
