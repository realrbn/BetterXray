package dev.betterxray.bundle;

import java.io.IOException;
import java.util.List;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

/**
 * NeoForge's own jar-in-jar ignores the Minecraft version of nested mods, so this adds the matching build.
 * It is a dependency locator because newer FML versions only know the Minecraft version once the game
 * itself has been found; by then it is in {@code loadedMods}.
 */
public final class NeoForgeBundleLocator implements IDependencyLocator {
    @Override
    public void scanMods(List<IModFile> loadedMods, IDiscoveryPipeline pipeline) {
        String minecraft = loadedMods.stream().flatMap(file -> file.getModInfos().stream())
            .filter(mod -> mod.getModId().equals("minecraft"))
            .map(mod -> mod.getVersion().toString()).findFirst()
            .orElseThrow(() -> new IllegalStateException("Minecraft is missing from the mod list"));
        try {
            pipeline.addPath(BundledBuild.unpack("neoforge", minecraft, FMLPaths.GAMEDIR.get()),
                ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
        } catch (IOException e) {
            throw new IllegalStateException("Could not unpack Better X-Ray", e);
        }
    }

    @Override
    public String toString() {
        return BundledBuild.NAME;
    }
}
