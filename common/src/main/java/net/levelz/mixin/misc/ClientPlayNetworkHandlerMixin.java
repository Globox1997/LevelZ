package net.levelz.mixin.misc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.levelz.access.PlayerLevelsAccess;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientPacketListener.class)
public class ClientPlayNetworkHandlerMixin implements PlayerLevelsAccess {

    // Keyed by uuid instead of stored on PlayerInfo, since levels can arrive before the player list entry
    @Unique
    private final Map<UUID, Integer> playerLevels = new HashMap<>();

    @Override
    public Map<UUID, Integer> getPlayerLevels() {
        return this.playerLevels;
    }

}
