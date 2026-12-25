package dev.proximity.mixin;

import dev.proximity.Proximity;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Checks every chat packet, so it catches leave lines no matter which mod sends them.
@Mixin(ServerCommonPacketListenerImpl.class)
public class LeaveFilterMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void proximity$filter(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClientboundSystemChatPacket chat
                && (Object) this instanceof ServerGamePacketListenerImpl game
                && Proximity.tooFarForLeave(game.player, chat.content())) {
            ci.cancel();
        }
    }
}
