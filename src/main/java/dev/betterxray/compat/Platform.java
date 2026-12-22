package dev.betterxray.compat;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?} else if forge {
/*import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.LoadingModList;
*///?} else {
/*import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
*///?}
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The few mod-loader queries the shared code needs. The NeoForge side uses the loading mod list,
 * which is available from mixin configuration on, before the regular {@code ModList} exists.
 */
public final class Platform {
    //? if fabric {
    public static final String LOADER = "fabric";
    //?} else if forge {
    /*public static final String LOADER = "forge";
    *///?} else {
    /*public static final String LOADER = "neoforge";
    *///?}

    /** Answers per mod ID: the installed mods do not change while the game runs (some callers ask per tick). */
    private static final Map<String, Boolean> LOADED = new ConcurrentHashMap<>();

    public static boolean isModLoaded(String id) {
        Boolean known = LOADED.get(id);
        if (known != null) return known;
        //? if fabric {
        boolean loaded = FabricLoader.getInstance().isModLoaded(id);
        //?} else if forge && >=26.2 {
        /*// FML 65–67: the loading mod list is static. Not cached before it exists: the answer would be a guess.
        boolean loaded;
        try {
            loaded = LoadingModList.getModFileById(id) != null;
        } catch (RuntimeException notReady) {
            return false;
        }
        *///?} else {
        /*LoadingModList mods = loadingMods();
        // Not cached before the loading mod list exists: the answer would be a guess.
        if (mods == null) return false;
        boolean loaded = mods.getModFileById(id) != null;
        *///?}
        LOADED.put(id, loaded);
        return loaded;
    }

    /** Sodium's terrain renderer is installed: Sodium, or its fork Embeddium on Forge 1.20.1 (no Sodium port for Forge 1.21.1/26.x). */
    public static boolean sodiumLoaded() {
        //? if forge {
        /*return isModLoaded("embeddium");
        *///?} else
        return isModLoaded("sodium");
    }

    /**
     * Fabric 26.4: Fabric API 0.169.1+ ships Indigo again, which meshes terrain through its own block
     * renderer (IndigoMixin, IndigoTerrainMixin); 0.169.0 had none and vanilla's renderer is patched
     * instead (SectionCompilerMixin). Sodium replaces both.
     */
    public static boolean indigoTerrain() {
        return LOADER.equals("fabric") && isModLoaded("fabric-renderer-indigo") && !sodiumLoaded();
    }

    /** Installed version of a mod, or "0" when it is unknown. */
    public static String modVersion(String id) {
        //? if fabric {
        return FabricLoader.getInstance().getModContainer(id)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("0");
        //?} else if forge && >=26.2 {
        /*try {
            return LoadingModList.getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst()
                .map(mod -> mod.getVersion().toString()).orElse("0");
        } catch (RuntimeException notReady) {
            return "0";
        }
        *///?} else {
        /*LoadingModList mods = loadingMods();
        if (mods == null) return "0";
        return mods.getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst()
            .map(mod -> mod.getVersion().toString()).orElse("0");
        *///?}
    }

    /** Physical client? Fabric never loads this client-only mod elsewhere. */
    public static boolean isClient() {
        //? if fabric {
        return true;
        //?} else {
        /*//? if neoforge && >=1.21.11 {
        /^FMLLoader loader = FMLLoader.getCurrentOrNull();
        return loader == null || loader.getDist() == Dist.CLIENT;
        ^///?} else {
        return FMLLoader.getDist() == Dist.CLIENT;
        //?}
        *///?}
    }

    public static Path configDir() {
        //? if fabric {
        return FabricLoader.getInstance().getConfigDir();
        //?} else {
        /*return FMLPaths.CONFIGDIR.get();
        *///?}
    }

    //? if neoforge || (forge && <26.2) {
    /*private static LoadingModList loadingMods() {
        //? if neoforge && >=1.21.11 {
        FMLLoader loader = FMLLoader.getCurrentOrNull();
        return loader == null ? null : loader.getLoadingModList();
        //?} else {
        /^return LoadingModList.get();
        ^///?}
    }
    *///?}

    private Platform() {}
}
