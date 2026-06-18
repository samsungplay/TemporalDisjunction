package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slime.class)
public abstract class SlimeEntityMixin extends Mob {

    @Unique
    private static final ThreadLocal<LevelAccessor> WORLD_ACCESS = new ThreadLocal<>();

    protected SlimeEntityMixin(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(at = @At("HEAD"), method = "checkSlimeSpawnRules")
    private static void onCanSpawn(
            EntityType<Slime> type,
            LevelAccessor level,
            EntitySpawnReason spawnReason,
            BlockPos pos,
            RandomSource random,
            CallbackInfoReturnable<Boolean> info
    ) {
        WORLD_ACCESS.set(level);
    }

    @Inject(at = @At("RETURN"), method = "checkSlimeSpawnRules")
    private static void onCanSpawnEnd(
            EntityType<Slime> type,
            LevelAccessor level,
            EntitySpawnReason spawnReason,
            BlockPos pos,
            RandomSource random,
            CallbackInfoReturnable<Boolean> info
    ) {
        WORLD_ACCESS.remove();
    }

    @Redirect(
            method = "checkSlimeSpawnRules",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeReader;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/core/BlockPos;)Ljava/lang/Object;"
            )
    )
    private static Object modifyEnvironmentAttributeValue(
            EnvironmentAttributeReader access,
            EnvironmentAttribute<?> attribute,
            BlockPos pos
    ) {
        LevelAccessor levelAccess = WORLD_ACCESS.get();
        if (!(levelAccess instanceof Level level) || level.isClientSide()) {
            return access.getValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                Vec3.atLowerCornerOf(pos),
                level.dimension().identifier().toString()
        );
        if (region == null) {
            return access.getValue(attribute, pos);
        }

        if (level instanceof ServerLevel serverLevel) {
            long regionTime = region.timeOfDay % 24000L;
            EnvironmentAttributeSystem.Builder builder = EnvironmentAttributeSystem.builder().addDefaultLayers(serverLevel);
            serverLevel.dimensionType().timelines().forEach(timeline -> builder.addTimelineLayer(timeline, clock -> regionTime));
            return builder.build().getValue(attribute, pos);
        }

        return access.getValue(attribute, pos);
    }
}
