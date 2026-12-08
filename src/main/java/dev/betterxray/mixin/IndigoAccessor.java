package dev.betterxray.mixin;

//? if fabric && >=26.4 {
/*import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Fabric 26.4 with Indigo: the block being meshed, for IndigoTerrainMixin (the fields live in the superclass).
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl")
public interface IndigoAccessor {
    @Accessor("blockState") BlockState xray$blockState();
    @Accessor("level") BlockAndTintGetter xray$level();
    @Accessor("pos") BlockPos xray$pos();
}
*///?}
