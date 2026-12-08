package dev.betterxray.test;

import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.render.XRayRenderController;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;

/**
 * Shallow water over an uneven stone floor, surface and floor in the same chunk section (y 96-111),
 * seen from above at an angle: with X-Ray the water surface must stay in front of the faint floor.
 */
public final class WaterTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        if (TestCompat.skip(this)) return;
        if (System.getProperty("betterxray.test.persistence") != null) return;
        context.runOnClient(client -> XRayConfigManager.reset());
        try (var world = TestCompat.worldBuilder(context).create()) {
            world.getServer().runCommand("gamemode creative @a");
            world.getServer().runCommand("fill -14 96 -2 14 111 30 minecraft:stone");
            world.getServer().runCommand("fill -13 101 -1 13 111 29 minecraft:air");
            // Uneven floor: steps and mounds of a few blocks.
            for (int x = -12; x <= 12; x += 4)
                for (int z = 0; z <= 28; z += 4)
                    world.getServer().runCommand("fill " + x + " 101 " + z + " " + (x + 1) + " " + (101 + Math.floorMod(x * 7 + z * 3, 5)) + " " + (z + 1) + " minecraft:stone");
            world.getServer().runCommand("fill -13 101 -1 13 108 29 minecraft:water replace minecraft:air");
            world.getServer().runCommand("fill -1 119 -12 1 119 -10 minecraft:glass");
            world.getServer().runCommand("tp @a 0 120 -11 0 0");
            TestCompat.packets(context, world);
            context.waitTicks(40);
            TestCompat.lookAt(context, new BlockPos(0, 101, 12));
            TestCompat.chunksRender(world);
            context.waitTicks(10);
            TestCompat.screenshot(context, "water-01-vanilla");
            set(context, world, true);
            TestCompat.screenshot(context, "water-02-xray");
            set(context, world, false);
        }
    }

    private static void set(ClientGameTestContext context, TestSingleplayerContext world, boolean xray) {
        context.runOnClient(client -> {
            XRayConfigManager.get().enabled = xray;
            XRayRenderController.apply();
        });
        context.waitTicks(4);
        TestCompat.chunksRender(world);
        context.waitTicks(4);
    }
}
