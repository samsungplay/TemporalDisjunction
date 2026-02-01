package com.infiniteplay.temporaldisjunction.mixin;


import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnit;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stat;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.attribute.BedRule;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerEntity.class)
public abstract class PlayerEntityMixin extends LivingEntity {

    @Shadow
    public int experiencePickUpDelay;

    @Shadow
    private int sleepTimer;

    @Shadow
    protected abstract boolean updateWaterSubmersionState();

    @Shadow
    protected abstract void closeHandledScreen();

    @Shadow
    public ScreenHandler currentScreenHandler;

    @Shadow
    @Final
    public PlayerScreenHandler playerScreenHandler;

    @Shadow
    protected HungerManager hungerManager;

    @Shadow
    public abstract void incrementStat(Stat<?> stat);

    @Shadow
    public abstract void incrementStat(Identifier stat);

    @Shadow
    private ItemStack selectedItem;

    @Shadow
    protected abstract void updateTurtleHelmet();

    @Shadow
    @Final
    private ItemCooldownManager itemCooldownManager;

    @Shadow
    protected abstract void updatePose();

    @Shadow
    public abstract void wakeUp(boolean bl, boolean updateSleepingPlayers);

    @Shadow
    @Final
    private PlayerInventory inventory;

    @Shadow public abstract PlayerInventory getInventory();

    @Shadow public abstract void sendMessage(Text message, boolean actionBar);

    @Shadow protected abstract boolean isEquipped(Item item);

    @Shadow private int currentExplosionResetGraceTime;

    protected PlayerEntityMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/BedRule;canSleep(Lnet/minecraft/world/World;)Z"
            )
    )
    private boolean modifyCanSleepDuringTick(BedRule bedRule, World world) {
        BedRule.Condition condition = bedRule.canSleep();
        if (condition == BedRule.Condition.ALWAYS) {
            return true;
        }
        if (condition == BedRule.Condition.NEVER) {
            return false;
        }

        if (!(world instanceof ServerWorld serverWorld)) {
            return world.isNight();
        }

        DisjunctionField region = TemporalDisjunctionUnit.getDisjunctionFieldOf(
                this.getEntityPos(),
                world.getRegistryKey().getValue().toString()
        );
        if (region == null) {
            return world.isNight();
        }
        if (serverWorld.getDimension().hasFixedTime()) {
            return false;
        }
        if (region.isThundering(serverWorld.getDimension())) {
            return true;
        }
        return !region.isDay(serverWorld.getDimension());
    }


}
