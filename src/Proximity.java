package dev.proximity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class Proximity implements ModInitializer {
    private static double radius = 52; // blocks
    private static boolean enabled = true;
    private static boolean soundEnabled = true;

    // players who get a lightning bolt when they die
    private static final Set<String> important = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    private static Path lightningFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("proximitylightning.txt");
    }

    private static void saveImportant() {
        try {
            Files.write(lightningFile(), important);
        } catch (Exception e) {
            System.err.println("[ProximityMessages] Could not save lightning list: " + e);
        }
    }

    public static String addImportant(String name) {
        important.add(name);
        saveImportant();
        return "Lightning will strike when " + name + " dies";
    }

    public static String removeImportant(String name) {
        boolean removed = important.remove(name);
        saveImportant();
        return removed ? "Removed " + name : name + " was not on the list";
    }

    public static String listImportant() {
        return important.isEmpty() ? "Nobody is on the lightning list"
                : "Lightning list: " + String.join(", ", important);
    }

    /** A harmless bolt: no fire, no damage, dropped items are safe. */
    private static void strikeIfImportant(ServerPlayer victim) {
        if (!important.contains(victim.getScoreboardName())) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(victim.level(), EntitySpawnReason.TRIGGERED);
        if (bolt == null) return;
        bolt.setVisualOnly(true);
        bolt.setPos(victim.getX(), victim.getY(), victim.getZ());
        victim.level().addFreshEntity(bolt);
    }

    @Override
    public void onInitialize() {
        try {
            if (Files.exists(lightningFile())) important.addAll(Files.readAllLines(lightningFile()));
        } catch (Exception e) {
            System.err.println("[ProximityMessages] Could not read lightning list: " + e);
        }
        try {
            if (Files.exists(configFile())) {
                String[] parts = Files.readString(configFile()).trim().split("\\s+");
                radius = Double.parseDouble(parts[0]);
                if (parts.length > 1) enabled = Boolean.parseBoolean(parts[1]);
                if (parts.length > 2) soundEnabled = Boolean.parseBoolean(parts[2]);
            } else {
                save();
            }
        } catch (Exception e) {
            System.err.println("[ProximityMessages] Bad config, using defaults: " + e);
        }
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("proximitymessages.txt");
    }

    private static void save() {
        try {
            Files.writeString(configFile(), radius + " " + enabled + " " + soundEnabled);
        } catch (Exception e) {
            System.err.println("[ProximityMessages] Could not save config: " + e);
        }
    }

    public static void setRadius(double blocks) {
        radius = blocks;
        save();
    }

    public static void setEnabled(boolean on) {
        enabled = on;
        save();
    }

    public static void setSoundEnabled(boolean on) {
        soundEnabled = on;
        save();
    }

    public static String status() {
        return "ZenProximity is " + (enabled ? "enabled" : "disabled") + ", range " + (int) radius + " blocks, death sound " + (soundEnabled ? "on" : "off");
    }

    /** Sends to players near the source in the same dimension, or to everyone if disabled. */
    public static void send(ServerPlayer source, Component message) {
        if (!enabled) {
            source.level().getServer().getPlayerList().broadcastSystemMessage(message, false);
            return;
        }
        System.out.println("[ProximityMessages] " + message.getString());
        for (ServerPlayer other : source.level().players()) {
            if (other.distanceToSqr(source) <= radius * radius) {
                other.sendSystemMessage(message);
            }
        }
    }

    /** Plays the wither spawn sound to everyone in range of a death. */
    public static void playDeathSound(ServerPlayer victim) {
        strikeIfImportant(victim);
        if (!soundEnabled) return;
        Holder<SoundEvent> sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WITHER_SPAWN);
        long seed = victim.getRandom().nextLong();
        for (ServerPlayer other : victim.level().players()) {
            if (other.distanceToSqr(victim) <= radius * radius) {
                // played at the listener, so it is equally loud anywhere in range
                other.connection.send(new ClientboundSoundPacket(sound, SoundSource.HOSTILE,
                        other.getX(), other.getY(), other.getZ(), 1.0f, 1.0f, seed));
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
        if (!enabled) return false;
        String text = plain(message.getString());
        if (!text.endsWith(LEFT)) return false;
        String name = text.substring(0, text.length() - LEFT.length()).trim();
        boolean hide = true; // if we can't tell where they were, hide it
        boolean online = false;
        for (ServerPlayer other : viewer.level().getServer().getPlayerList().getPlayers()) {
            if (matches(name, other)) {
                hide = other.level() != viewer.level() || viewer.distanceToSqr(other) > radius * radius;
                online = true;
                break;
            }
        }
        if (!online) {
            for (Map.Entry<String, Spot> death : lastDeaths.entrySet()) {
                if (!plain(death.getKey()).equals(name)) continue;
                Spot spot = death.getValue();
                double sq = viewer.distanceToSqr(spot.x(), spot.y(), spot.z());
                hide = spot.level() != viewer.level() || sq > radius * radius;
                break;
            }
        }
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
