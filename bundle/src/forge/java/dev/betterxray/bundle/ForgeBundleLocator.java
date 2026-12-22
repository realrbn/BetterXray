package dev.betterxray.bundle;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.moddiscovery.AbstractModProvider;
import net.minecraftforge.forgespi.locating.IModFile;
import net.minecraftforge.forgespi.locating.IModLocator;

/**
 * Forge's own jar-in-jar ignores the Minecraft version of nested mods, so this adds the matching build.
 * A mod locator (not a dependency locator), because the 1.20.1 and 1.21.1 builds nest MixinExtras,
 * which Forge's dependency locator has to find afterwards.
 */
public final class ForgeBundleLocator extends AbstractModProvider implements IModLocator {
    @Override
    public List<ModFileOrException> scanMods() {
        try {
            Path jar = BundledBuild.unpack("forge", FMLLoader.versionInfo().mcVersion(), FMLPaths.GAMEDIR.get());
            return List.of(create(jar));
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("Could not load Better X-Ray", e);
        }
    }

    /** {@code createMod(Path...)} on Forge 1.20.1, {@code createMod(Path)} since 1.21.1. */
    private ModFileOrException create(Path jar) throws ReflectiveOperationException {
        Method method;
        Object argument;
        try {
            method = AbstractModProvider.class.getDeclaredMethod("createMod", Path.class);
            argument = jar;
        } catch (NoSuchMethodException e) {
            method = AbstractModProvider.class.getDeclaredMethod("createMod", Path[].class);
            argument = new Path[] {jar};
        }
        return (ModFileOrException) method.invoke(this, argument);
    }

    /** Abstract on Forge 1.20.1 (its jar base class was removed in 1.21.1). */
    @Override
    public void scanFile(IModFile file, Consumer<Path> consumer) {
        try (Stream<Path> files = Files.walk(file.getSecureJar().getRootPath())) {
            files.filter(path -> path.toString().endsWith(".class")).forEach(consumer);
        } catch (IOException e) {
            throw new IllegalStateException("Could not scan " + file.getFileName(), e);
        }
    }

    @Override
    public String name() {
        return BundledBuild.NAME;
    }

    @Override
    public void initArguments(Map<String, ?> arguments) {}
}
