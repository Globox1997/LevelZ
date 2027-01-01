package net.levelz.mixin.misc;

import net.levelz.access.PlayerLevelsAccess;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mixin(ClientPacketListener.class)
public class ClientPlayNetworkHandlerMixin implements PlayerLevelsAccess {

    @Unique
    private final Map<UUID, Integer> playerLevels = new HashMap<>();

    @Override
    public Map<UUID, Integer> getPlayerLevels() {
        return this.playerLevels;
    }

}
