package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.FieldLightingProvider;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeAccess;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SlimeEntity.class)
public class SlimeEntityMixin extends MobEntity {
    protected SlimeEntityMixin(EntityType<? extends MobEntity> entityType, World world) {
        super(entityType, world);
    }

    @Unique
    private static final ThreadLocal<WorldAccess> WORLD_ACCESS = new ThreadLocal<>();

    @Redirect(
            method = "canSpawn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeAccess;getAttributeValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;Lnet/minecraft/util/math/BlockPos;)Ljava/lang/Object;"
            )
    )
    private static Object modifyEnvironmentAttributeValue(
            EnvironmentAttributeAccess access,
            EnvironmentAttribute<?> attribute,
            BlockPos pos
    ) {
        WorldAccess worldAccess = WORLD_ACCESS.get();
        if (!(worldAccess instanceof World world) || world.isClient()) {
            return access.getAttributeValue(attribute, pos);
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                new Vec3d(pos.getX(), pos.getY(), pos.getZ()),
                world.getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return access.getAttributeValue(attribute, pos);
        }

        long regionTime = region.timeOfDay % 24000L;
        if (world instanceof ServerWorld serverWorld) {
            return FieldLightingProvider.buildEnvironmentAccess(serverWorld, regionTime, region).getAttributeValue(attribute, pos);
        }
        return access.getAttributeValue(attribute, pos);
    }

    @Inject(at = @At(value = "HEAD"), method = "canSpawn")
    private static void onCanSpawn(EntityType<SlimeEntity> type, WorldAccess world, SpawnReason spawnReason, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> info) {
        WORLD_ACCESS.set(world);

    }

    @Inject(at = @At(value = "RETURN"), method = "canSpawn")
    private static void onCanSpawnEnd(EntityType<SlimeEntity> type, WorldAccess world, SpawnReason spawnReason, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> info) {
        WORLD_ACCESS.remove();

    }

}
