package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.LivingEntityAccessor;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LivingEntityRenderer.class)

public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends EntityRenderer<T, S> implements FeatureRendererContext<S, M> {


    @Shadow
    protected abstract float getLyingPositionRotationDegrees();

    @Shadow
    protected abstract boolean isShaking(S state);

    @Shadow
    protected static float getYaw(Direction direction) {
        return 0;
    }

    @Shadow @Final protected List<FeatureRenderer<S, M>> features;

    protected LivingEntityRendererMixin(EntityRendererFactory.Context context) {
        super(context);
    }

    private LivingEntity entityInstance = null;


    private float rewindDeathRenderTime = 0;


    @Inject(at = @At(value = "TAIL"), method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V")
    private void onUpdateRenderState(T livingEntity, S livingEntityRenderState, float f, CallbackInfo ci) {
        entityInstance = livingEntity;
        LivingEntityAccessor entityAccessor = (LivingEntityAccessor) entityInstance;
        rewindDeathRenderTime = entityAccessor.getRewindDeathTime() > 0 ? entityAccessor.getRewindDeathTime() + f : 0.0f;
        livingEntityRenderState.hurt = livingEntityRenderState.hurt || entityAccessor.getRewindDeathTime() > 0;

    }

    @Inject(at = @At(value = "TAIL"), method = "setupTransforms")
    private void onSetupTransforms(S state, MatrixStack matrices, float bodyYaw, float baseHeight, CallbackInfo ci) {


        if (rewindDeathRenderTime > 0.0F) {

            float e = 20.0F - rewindDeathRenderTime;

            float f = (e - 1.0F) / 20.0F * 1.6F;
            f = MathHelper.sqrt(f);
            f = Math.min(f, 1.0F);


            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * this.getLyingPositionRotationDegrees()));
        }


    }


}
