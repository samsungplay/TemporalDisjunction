package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
public abstract class CreeperEntityMixin extends Monster {

    protected CreeperEntityMixin(EntityType<? extends Monster> entityType, Level world) {
        super(entityType, world);
    }

    @Inject(at = @At(value = "HEAD"), method = "explodeCreeper", cancellable = true)
    private void onExplode(CallbackInfo info) {


        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.position(),
                this.level().dimension().identifier().toString()
        );

        if(region != null && region.isRewind) {
            info.cancel();
        }

    }
}
