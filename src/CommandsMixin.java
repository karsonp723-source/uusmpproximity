package dev.proximity.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.proximity.Proximity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public class CommandsMixin {
    @Shadow @Final private CommandDispatcher<CommandSourceStack> dispatcher;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void proximity$register(CallbackInfo ci) {
        proximity$add("Zen'sProximity");
        proximity$add("ZensProximity"); // same thing without the apostrophe
    }

    @Unique
    private void proximity$add(String name) {
        dispatcher.register(Commands.literal(name)
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .executes(context -> proximity$reply(context))
            .then(Commands.literal("range")
                .then(Commands.argument("blocks", DoubleArgumentType.doubleArg(1, 100000))
                    .executes(context -> proximity$range(context))))
            .then(Commands.literal("enable").executes(context -> {
                Proximity.setEnabled(true);
                return proximity$reply(context);
            }))
            .then(Commands.literal("disable").executes(context -> {
                Proximity.setEnabled(false);
                return proximity$reply(context);
            }))
            .then(Commands.literal("sound")
                .then(Commands.literal("enable").executes(context -> {
                    Proximity.setSoundEnabled(true);
                    return proximity$reply(context);
                }))
                .then(Commands.literal("disable").executes(context -> {
                    Proximity.setSoundEnabled(false);
                    return proximity$reply(context);
                })))
            .then(Commands.literal("lightning")
                .then(Commands.literal("list")
                    .executes(context -> proximity$say(context, Proximity.listImportant())))
                .then(Commands.literal("add")
                    .then(Commands.argument("player", StringArgumentType.word())
                        .executes(context -> proximity$say(context,
                            Proximity.addImportant(StringArgumentType.getString(context, "player"))))))
                .then(Commands.literal("remove")
                    .then(Commands.argument("player", StringArgumentType.word())
                        .executes(context -> proximity$say(context,
                            Proximity.removeImportant(StringArgumentType.getString(context, "player"))))))));
    }

    @Unique
    private static int proximity$say(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    @Unique
    private static int proximity$range(CommandContext<CommandSourceStack> context) {
        Proximity.setRadius(DoubleArgumentType.getDouble(context, "blocks"));
        return proximity$reply(context);
    }

    @Unique
    private static int proximity$reply(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal(Proximity.status()), false);
        return 1;
    }
}
