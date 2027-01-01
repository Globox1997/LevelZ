package net.levelz.mixin.player;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.levelz.access.ClientPlayerListAccess;
import net.levelz.access.PlayerLevelsAccess;
import net.minecraft.client.multiplayer.PlayerInfo;

@Mixin(PlayerInfo.class)
public abstract class ClientPlayerListEntryMixin implements ClientPlayerListAccess {

    @Shadow
    public abstract GameProfile getProfile();

    @Override
    public int getLevel() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection == null ? 0 : ((PlayerLevelsAccess) connection).getPlayerLevels().getOrDefault(this.getProfile().id(), 0);
    }
}
