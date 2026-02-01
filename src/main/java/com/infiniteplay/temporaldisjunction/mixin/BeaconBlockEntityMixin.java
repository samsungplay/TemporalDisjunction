package com.infiniteplay.temporaldisjunction.mixin;

import com.infiniteplay.temporaldisjunction.BeaconPropertyDelegate;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BeamEmitter;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.BeaconScreenHandler;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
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
    private PropertyDelegate propertyDelegate;

    @Shadow
    private int level;

    @Shadow
    @Nullable
    private RegistryEntry<StatusEffect> primary;

    @Shadow
    @Nullable
    private RegistryEntry<StatusEffect> secondary;

    @Shadow
    private List<BeamEmitter.BeamSegment> beamSegments;

    @Shadow
    @Nullable
    static RegistryEntry<StatusEffect> getEffectOrNull(@Nullable RegistryEntry<StatusEffect> effect) {
        return null;
    }

    public BeaconBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(at = @At(value = "TAIL"), method = "<init>")
    private void onInit(BlockPos pos, BlockState state, CallbackInfo ci) {
        this.propertyDelegate = new BeaconPropertyDelegate() {


            @Override
            public BlockPos getBlockPos() {

                return BeaconBlockEntityMixin.this.pos;
            }

            public int get(int index) {
                int var10000;
                switch (index) {
                    case 0 -> var10000 = BeaconBlockEntityMixin.this.level;
                    case 1 ->
                            var10000 = BeaconScreenHandler.getRawIdForStatusEffect(BeaconBlockEntityMixin.this.primary);
                    case 2 ->
                            var10000 = BeaconScreenHandler.getRawIdForStatusEffect(BeaconBlockEntityMixin.this.secondary);
                    default -> var10000 = 0;
                }

                return var10000;
            }

            public void set(int index, int value) {
                switch (index) {
                    case 0:
                        BeaconBlockEntityMixin.this.level = value;
                        break;
                    case 1:
                        if (!BeaconBlockEntityMixin.this.world.isClient() && !BeaconBlockEntityMixin.this.beamSegments.isEmpty()) {
                            BeaconBlockEntity.playSound(BeaconBlockEntityMixin.this.world, BeaconBlockEntityMixin.this.pos, SoundEvents.BLOCK_BEACON_POWER_SELECT);
                        }

                        BeaconBlockEntityMixin.this.primary = getEffectOrNull(BeaconScreenHandler.getStatusEffectForRawId(value));
                        break;
                    case 2:
                        BeaconBlockEntityMixin.this.secondary = getEffectOrNull(BeaconScreenHandler.getStatusEffectForRawId(value));
                }

            }

            public int size() {
                return 3;
            }
        };
    }
}
