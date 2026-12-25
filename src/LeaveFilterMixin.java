package dev.proximity.mixin;

import dev.proximity.Proximity;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every packet to a player ends up here, whichever mod or layer sent it.
@Mixin(Connection.class)
public class LeaveFilterMixin {
    @Unique private static boolean proximity$announced;
    @Unique private static boolean proximity$traced;

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void proximity$filter(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        if (!proximity$announced) {
            proximity$announced = true;
            System.out.println("[ProximityMessages] filter v3 is active");
        }
        if (!(packet instanceof ClientboundSystemChatPacket chat)) return;
        if (!(((Connection) (Object) this).getPacketListener() instanceof ServerGamePacketListenerImpl game)) return;
        if (!chat.content().getString().contains("left the game")) return;
        if (!proximity$traced) {
            proximity$traced = true;
            new Throwable("[ProximityMessages] who sent this leave line").printStackTrace();
        }
        if (Proximity.tooFarForLeave(game.player, chat.content())) {
            ci.cancel();
        }
    }
}
