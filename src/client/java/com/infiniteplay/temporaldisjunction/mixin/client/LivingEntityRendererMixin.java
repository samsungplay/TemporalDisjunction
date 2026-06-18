package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LivingEntityRenderer.class)

public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends EntityRenderer<T, S> implements RenderLayerParent<S, M> {


    @Shadow
    protected abstract float getFlipDegrees();

    @Shadow
    protected abstract boolean isShaking(S state);

    @Shadow @Final protected List<RenderLayer<S, M>> layers;

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    private LivingEntity entityInstance = null;


    @Inject(at = @At(value = "TAIL"), method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V")
    private void onUpdateRenderState(T livingEntity, S livingEntityRenderState, float f, CallbackInfo ci) {
        entityInstance = livingEntity;
        LivingEntityAccessor entityAccessor = (LivingEntityAccessor) entityInstance;
        int rewindDeathTime = entityAccessor.getRewindDeathTime();
        if (rewindDeathTime > 0) {
            float rewindProgress = rewindDeathTime + f;
            livingEntityRenderState.deathTime = Math.max(0.0F, 21.0F - rewindProgress);
            livingEntityRenderState.hasRedOverlay = true;
        }

    }

}
