package net.myitian.no_caves.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.UserBanListEntry;
import net.myitian.no_caves.NoCaves;
import net.myitian.no_caves.config.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.SocketAddress;
import java.util.Date;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    /**
     * Runs before the vanilla checks, so a blacklisted player is rejected on the very first attempt
     * instead of only on the second one (when the entry already sits in the ban list).
     * Returning a non-null component makes the login fail with that message, which is exactly what
     * vanilla does for a banned player.
     */
    @Inject(
        method = "canPlayerLogin(Ljava/net/SocketAddress;Lnet/minecraft/server/players/NameAndId;)Lnet/minecraft/network/chat/Component;",
        at = @At("HEAD"),
        cancellable = true)
    private void no_caves$rejectBlacklistedPlayer(SocketAddress address, NameAndId nameAndId, CallbackInfoReturnable<Component> cir) {
        if (!Config.AutoBan.isEnableAutoBan()) {
            return;
        }
        String name = nameAndId.name();
        if (name == null || !Config.AutoBan.getAutoBanPlayerPatterns().matches(name)) {
            return;
        }
        PlayerList self = (PlayerList) (Object) this;
        String reason = Config.AutoBan.getAutoBanReason();
        // Persist the ban first, so that /banlist shows the player and the entry survives a restart.
        if (!self.getBans().isBanned(nameAndId)) {
            self.getBans().add(new UserBanListEntry(nameAndId, new Date(), NoCaves.MOD_ID, null, reason));
            NoCaves.LOGGER.info("Player \"{}\" matches the auto-ban list, added to the ban list and kicked.", name);
        }
        cir.setReturnValue(Component.translatable("multiplayer.disconnect.banned.reason", Component.literal(reason)));
    }
}
