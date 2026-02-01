package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HostileEntity.class)
public class HostileEntityMixin extends PathAwareEntity implements Monster {

    protected HostileEntityMixin(EntityType<? extends PathAwareEntity> entityType, World world) {
        super(entityType, world);
    }

    @Unique
    private static ThreadLocal<BlockPos> blockPos = new ThreadLocal<>();
    @Unique
    private static ThreadLocal<ServerWorldAccess> world = new ThreadLocal<>();

    @ModifyExpressionValue(
            method="isSpawnDark",
            at=@At(value="INVOKE", target="Lnet/minecraft/server/world/ServerWorld;isThundering()Z")
    )
    private static boolean modifyIsThundering(boolean original) {
        ServerWorld world = HostileEntityMixin.world.get().toServerWorld();
        DimensionType dimensionType = world.getDimension();
        BlockPos pos = blockPos.get();
        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(new Vec3d(pos.getX(),pos.getY(),pos.getZ()),world.getRegistryKey().getValue().toString());
        return region != null ? region.isThundering(dimensionType) : original;
    }

    @Inject(at=@At(value="HEAD"),method="isSpawnDark")
    private static void onIsSpawnInDark(ServerWorldAccess world, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> info) {
        blockPos.set(pos);
        HostileEntityMixin.world.set(world);
    }

    @Inject(at=@At(value= "RETURN"),method="isSpawnDark")
    private static void onIsSpawnInDarkEnd(ServerWorldAccess world, BlockPos pos, Random random, CallbackInfoReturnable<Boolean> info) {
        blockPos.remove();
        HostileEntityMixin.world.remove();
    }
}
