package dev.proximity;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class Proximity implements ModInitializer {
    private static double radius = 52; // blocks

    @Override
    public void onInitialize() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("proximitymessages.txt");
        try {
            if (Files.exists(file)) radius = Double.parseDouble(Files.readString(file).trim());
            else Files.writeString(file, "52");
        } catch (Exception e) {
            System.err.println("[ProximityMessages] Bad config, using 52: " + e);
        }
    }

    /** Sends the message only to players near the source, in the same dimension. */
    public static void send(ServerPlayer source, Component message) {
        System.out.println("[ProximityMessages] " + message.getString());
        for (ServerPlayer other : source.level().players()) {
            if (other.distanceToSqr(source) <= radius * radius) {
                other.sendSystemMessage(message);
            }
        }
    }
}
