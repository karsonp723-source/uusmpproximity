package dev.proximity.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.proximity.Proximity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.damagesource.CombatTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public class DeathMixin {

    @Inject(method = "die", at = @At("HEAD"))
    private void proximity$sound(DamageSource source, CallbackInfo ci) {
        Proximity.playDeathSound((ServerPlayer) (Object) this);
    }

    // Changes the message where it is made, so chat and the death screen both match.
    @WrapOperation(method = "die", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/damagesource/CombatTracker;getDeathMessage()Lnet/minecraft/network/chat/Component;"))
    private Component proximity$hide(CombatTracker tracker, Operation<Component> original) {
        ServerPlayer victim = (ServerPlayer) (Object) this;
        Proximity.remember(victim);
        return Proximity.hideInvisible(victim, original.call(tracker));
    }

    @WrapOperation(method = "die", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void proximity$send(PlayerList list, Component message, boolean overlay, Operation<Void> original) {
        Proximity.send((ServerPlayer) (Object) this, message);
    }
}
