package dev.betterxray.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Version-neutral access to client APIs that moved between Minecraft generations. */
public final class Mc {
    /** Packed lightmap coordinates for full block and sky light. */
    public static final int FULL_BRIGHT = 0xF000F0;

    private Mc() {}

    public static Screen screen(Minecraft client) {
        //? if >=26.1 {
        return client.gui.screen();
        //?} else {
        /*return client.screen;
        *///?}
    }

    public static Screen screen() { return screen(Minecraft.getInstance()); }

    public static void setScreen(Minecraft client, Screen screen) {
        //? if >=26.1 {
        client.gui.setScreen(screen);
        //?} else {
        /*client.setScreen(screen);
        *///?}
    }

    public static void setScreen(Screen screen) { setScreen(Minecraft.getInstance(), screen); }

    /** Action-bar message above the hotbar. */
    public static void overlay(Minecraft client, Component message) {
        //? if >=26.1 {
        client.gui.hud.setOverlayMessage(message, false);
        //?} else {
        /*client.gui.setOverlayMessage(message, false);
        *///?}
    }

    /** Adds a line to the local chat only; nothing is sent to a server. */
    public static void localChat(Minecraft client, Component message) {
        //? if >=26.1 {
        client.gui.hud.getChat().addClientSystemMessage(message);
        //?} else {
        /*client.gui.getChat().addMessage(message);
        *///?}
    }

    /** Registered block for an ID such as {@code minecraft:diamond_ore}, or null if unknown/invalid. */
    public static Block block(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) return null;
        //? if >=1.21.2 {
        return BuiltInRegistries.BLOCK.getValue(key);
        //?} else {
        /*return BuiltInRegistries.BLOCK.get(key);
        *///?}
    }

    /** Registered entity type for an ID, or null if unknown/invalid. */
    public static EntityType<?> entityType(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key)) return null;
        //? if >=1.21.2 {
        return BuiltInRegistries.ENTITY_TYPE.getValue(key);
        //?} else {
        /*return BuiltInRegistries.ENTITY_TYPE.get(key);
        *///?}
    }

    public static Identifier id(String namespace, String path) {
        //? if >=1.21 {
        return Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new Identifier(namespace, path);
        *///?}
    }

    /** Lowest block Y of a level. */
    public static int minY(Level level) {
        //? if >=1.21.2 {
        return level.getMinY();
        //?} else {
        /*return level.getMinBuildHeight();
        *///?}
    }

    /** Highest block Y of a level (inclusive). */
    public static int maxY(Level level) {
        //? if >=1.21.2 {
        return level.getMaxY();
        //?} else {
        /*return level.getMaxBuildHeight() - 1;
        *///?}
    }

    // ChunkPos became a record with x()/z()/pack() in 26.1.
    public static int chunkX(ChunkPos pos) {
        //? if >=26.1 {
        return pos.x();
        //?} else {
        /*return pos.x;
        *///?}
    }

    public static int chunkZ(ChunkPos pos) {
        //? if >=26.1 {
        return pos.z();
        //?} else {
        /*return pos.z;
        *///?}
    }

    public static long pack(ChunkPos pos) {
        //? if >=26.1 {
        return pos.pack();
        //?} else {
        /*return pos.toLong();
        *///?}
    }

    /** Mth.clamp, which 26.4 removed: min wins when min > max (unlike Math.clamp, which throws). */
    public static int clamp(int value, int min, int max) { return value < min ? min : Math.min(value, max); }

    public static float clamp(float value, float min, float max) { return value < min ? min : Math.min(value, max); }

    public static double clamp(double value, double min, double max) { return value < min ? min : Math.min(value, max); }
}
