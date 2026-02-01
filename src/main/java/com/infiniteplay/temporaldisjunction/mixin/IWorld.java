package com.infiniteplay.temporaldisjunction.mixin;

import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(World.class)
public interface IWorld {

    @Accessor
    float getRainGradient();

    @Accessor
    float getThunderGradient();

}
