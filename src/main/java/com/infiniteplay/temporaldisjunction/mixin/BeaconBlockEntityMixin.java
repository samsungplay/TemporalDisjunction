package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BeaconPropertyDelegate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BeaconBeamOwner;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(BeaconBlockEntity.class)
public abstract class BeaconBlockEntityMixin extends BlockEntity {

    @Shadow
    @Final
    @Mutable
    private ContainerData dataAccess;

    @Shadow
    private int levels;

    @Shadow
    private Holder<MobEffect> primaryPower;

    @Shadow
    private Holder<MobEffect> secondaryPower;

    @Shadow
    private List<BeaconBeamOwner.Section> beamSections;

    @Shadow
    private static Holder<MobEffect> filterEffect(Holder<MobEffect> effect) {
        return null;
    }

    public BeaconBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(at = @At(value = "TAIL"), method = "<init>")
    private void onInit(BlockPos pos, BlockState state, CallbackInfo ci) {
        this.dataAccess = new BeaconPropertyDelegate() {


            @Override
            public BlockPos getBlockPos() {
                return BeaconBlockEntityMixin.this.worldPosition;
            }

            @Override
            public int get(int index) {
                int var10000;
                switch (index) {
                    case 0 -> var10000 = BeaconBlockEntityMixin.this.levels;
                    case 1 ->
                            var10000 = BeaconMenu.encodeEffect(BeaconBlockEntityMixin.this.primaryPower);
                    case 2 ->
                            var10000 = BeaconMenu.encodeEffect(BeaconBlockEntityMixin.this.secondaryPower);
                    default -> var10000 = 0;
                }

                return var10000;
            }

            @Override
            public void set(int index, int value) {
                switch (index) {
                    case 0:
                        BeaconBlockEntityMixin.this.levels = value;
                        break;
                    case 1:
                        if (!BeaconBlockEntityMixin.this.level.isClientSide() && !BeaconBlockEntityMixin.this.beamSections.isEmpty()) {
                            BeaconBlockEntity.playSound(BeaconBlockEntityMixin.this.level, BeaconBlockEntityMixin.this.worldPosition, SoundEvents.BEACON_POWER_SELECT);
                        }

                        BeaconBlockEntityMixin.this.primaryPower = filterEffect(BeaconMenu.decodeEffect(value));
                        break;
                    case 2:
                        BeaconBlockEntityMixin.this.secondaryPower = filterEffect(BeaconMenu.decodeEffect(value));
                }

            }

            @Override
            public int getCount() {
                return 3;
            }
        };
    }
}
