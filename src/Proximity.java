package dev.proximity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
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

    private record Spot(ServerLevel level, double x, double y, double z) {}

    private static final Map<String, Spot> lastDeaths = new HashMap<>();
    private static final String LEFT = " left the game";

    public static void remember(ServerPlayer player) {
        lastDeaths.put(player.getDisplayName().getString(),
                new Spot(player.level(), player.getX(), player.getY(), player.getZ()));
    }

    /** True if this is a leave line about someone who is not near the viewer. */
    public static boolean tooFarForLeave(ServerPlayer viewer, Component message) {
        String text = plain(message.getString());
        if (!text.endsWith(LEFT)) return false;
        String name = text.substring(0, text.length() - LEFT.length()).trim();
        boolean hide = true; // if we can't tell where they were, hide it
        String found = "nowhere";
        for (ServerPlayer other : viewer.level().getServer().getPlayerList().getPlayers()) {
            if (matches(name, other)) {
                hide = other.level() != viewer.level() || viewer.distanceToSqr(other) > radius * radius;
                found = "online, " + (int) viewer.distanceTo(other) + " blocks";
                break;
            }
        }
        if (found.equals("nowhere")) {
            for (Map.Entry<String, Spot> death : lastDeaths.entrySet()) {
                if (!plain(death.getKey()).equals(name)) continue;
                Spot spot = death.getValue();
                double sq = viewer.distanceToSqr(spot.x(), spot.y(), spot.z());
                hide = spot.level() != viewer.level() || sq > radius * radius;
                found = "death spot, " + (int) Math.sqrt(sq) + " blocks";
                break;
            }
        }
        System.out.println("[ProximityMessages] leave check: '" + name + "' for "
                + viewer.getScoreboardName() + " (" + found + ") hidden=" + hide);
        return hide;
    }

    private static boolean matches(String name, ServerPlayer player) {
        return plain(player.getDisplayName().getString()).equals(name)
                || player.getScoreboardName().equals(name);
    }

    /** Removes color codes such as the section sign followed by a letter. */
    private static String plain(String text) {
        return text.replaceAll("\u00a7.", "").trim();
    }

    /** Blanks the name of any invisible player in a death message, and drops the weapon. */
    public static Component hideInvisible(ServerPlayer victim, Component message) {
        if (!(message.getContents() instanceof TranslatableContents contents)) return message;
        Object[] args = contents.getArgs().clone();
        boolean hidden = false;
        for (ServerPlayer other : victim.level().getServer().getPlayerList().getPlayers()) {
            if (other == victim || !other.isInvisible()) continue;
            String name = other.getDisplayName().getString();
            for (int i = 1; i < args.length; i++) {
                if (args[i] instanceof Component part && part.getString().equals(name)) {
                    args[i] = Component.empty();
                    hidden = true;
                }
            }
        }
        if (!hidden) return message;
        String key = contents.getKey();
        if (key.endsWith(".item")) key = key.substring(0, key.length() - ".item".length());
        MutableComponent result = Component.translatable(key, args);
        return result.withStyle(message.getStyle());
    }
}
