package com.infiniteplay.temporaldisjunction;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class MTDUItem extends Item {
    public MTDUItem(Item.Properties settings) {
        super(settings);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide() && hand == InteractionHand.OFF_HAND) {
            ItemStack stack = user.getItemInHand(hand);

            String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
            Mirror mirror = Mirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
            Rotation rotation = Rotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
            BlockPos size = ModUtils.fromString(stack.getOrDefault(ModComponents.SIZE, "3@3@3"));
            BlockPos offset = ModUtils.fromString(stack.getOrDefault(ModComponents.OFFSET, "0@0@0"));
            int fieldExtensionLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.FIELD_EXTENSION);
            float maxFieldSize = EnchantmentUtils.getMaxFieldSize(fieldExtensionLevel);
            int temporalIntensityLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
            float minTimeMultiplier = EnchantmentUtils.getMinMultiplier(temporalIntensityLevel);
            float maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(temporalIntensityLevel);
            float timeMultiplier = stack.getOrDefault(ModComponents.TIME_MULTIPLIER, 1.0f);
            boolean showBoundingBox = stack.getOrDefault(ModComponents.SHOW_BOUNDING_BOX, true);
            float effectiveTimeMultiplier = timeMultiplier;

            if (fieldId.isEmpty()) {
                if (effectiveTimeMultiplier < minTimeMultiplier || effectiveTimeMultiplier > maxTimeMultiplier) {
                    ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.blockPosition());
                    user.sendSystemMessage(Component.translatable("mtdu.invalidated_multiplier").withStyle(ChatFormatting.DARK_AQUA));
                    user.sendSystemMessage(Component.translatable("mtdu.tip_intensity").withStyle(ChatFormatting.AQUA));
                    return InteractionResult.FAIL;
                }
                Vec3[] bounds = calcBounds(user, offset, size, mirror, rotation);
                AABB box = new AABB(bounds[0], bounds[1]);
                if (box.getXsize() > maxFieldSize || box.getYsize() > maxFieldSize || box.getZsize() > maxFieldSize) {
                    ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.blockPosition());
                    user.sendSystemMessage(Component.translatable("mtdu.invalidated_size").withStyle(ChatFormatting.DARK_AQUA));
                    user.sendSystemMessage(Component.translatable("mtdu.tip_extension").withStyle(ChatFormatting.AQUA));
                    return InteractionResult.FAIL;
                }
                DisjunctionField field = TemporalDisjunctionUnit.encapsulateRegionServer(
                        bounds[0],
                        bounds[1],
                        effectiveTimeMultiplier,
                        world.dimension().identifier().toString(),
                        showBoundingBox
                );
                field.deleteOnExit = true;
                stack.set(ModComponents.FIELD_ID, field.id);
                ModUtils.playSound(world, ModSounds.REGISTER_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.initialized", effectiveTimeMultiplier).withStyle(ChatFormatting.DARK_AQUA));
            } else {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.suspended").withStyle(ChatFormatting.DARK_AQUA));
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
            }
            return InteractionResult.SUCCESS_SERVER;
        }

        return InteractionResult.PASS;
    }


    @Override
    public void inventoryTick(ItemStack stack, ServerLevel world, Entity entity, @Nullable EquipmentSlot slot) {
        if (!world.isClientSide() && entity instanceof Player) {
            Player user = (Player) entity;
            String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
            if (fieldId.isEmpty()) {
                return;
            }
            Mirror mirror = Mirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
            Rotation rotation = Rotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
            BlockPos size = ModUtils.fromString(stack.getOrDefault(ModComponents.SIZE, "3@3@3"));
            BlockPos offset = ModUtils.fromString(stack.getOrDefault(ModComponents.OFFSET, "0@0@0"));
            int fieldExtensionLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.FIELD_EXTENSION);
            float maxFieldSize = EnchantmentUtils.getMaxFieldSize(fieldExtensionLevel);
            int temporalIntensityLevel = EnchantmentUtils.getLevel(stack, ModEnchantmentEffects.TEMPORAL_INTENSITY);
            float minTimeMultiplier = EnchantmentUtils.getMinMultiplier(temporalIntensityLevel);
            float maxTimeMultiplier = EnchantmentUtils.getMaxMultiplier(temporalIntensityLevel);
            float manualTimeMultiplier = stack.getOrDefault(ModComponents.TIME_MULTIPLIER, 1.0f);
            boolean showBoundingBox = stack.getOrDefault(ModComponents.SHOW_BOUNDING_BOX, true);
            boolean prevShowBoundingBox = stack.getOrDefault(ModComponents.PREV_SHOW_BOUNDING_BOX, showBoundingBox);
            Vec3[] bounds = calcBounds(user, offset, size, mirror, rotation);
            AABB box = new AABB(bounds[0], bounds[1]);
            float effectiveTimeMultiplier = manualTimeMultiplier;
            BlockPos lowerBoundBlockPos = new BlockPos((int) bounds[0].x, (int) bounds[0].y, (int) bounds[0].z);
            BlockPos upperBoundBlockPos = new BlockPos((int) bounds[1].x, (int) bounds[1].y, (int) bounds[1].z);
            String currentBoundsData = ModUtils.toString(lowerBoundBlockPos) + "&" + ModUtils.toString(upperBoundBlockPos);
            String previousBoundsData = stack.getOrDefault(ModComponents.PREV_BOUNDS, "");
            if (previousBoundsData.isEmpty()) {
                previousBoundsData = currentBoundsData;
            }
            float previousTimeMultiplier = stack.getOrDefault(ModComponents.PREV_TIME_MULTIPLIER, effectiveTimeMultiplier);

            String[] split = previousBoundsData.split("&");
            BlockPos prevLowerBoundBlockPos = ModUtils.fromString(split[0]);
            BlockPos prevUpperBoundBlockPos = ModUtils.fromString(split[1]);
            AABB prevBox = new AABB(new Vec3(prevLowerBoundBlockPos.getX(), prevLowerBoundBlockPos.getY(), prevLowerBoundBlockPos.getZ()), new Vec3(prevUpperBoundBlockPos.getX(), prevUpperBoundBlockPos.getY(), prevUpperBoundBlockPos.getZ()));

            stack.set(ModComponents.PREV_BOUNDS, currentBoundsData);
            stack.set(ModComponents.PREV_TIME_MULTIPLIER, effectiveTimeMultiplier);
            stack.set(ModComponents.PREV_SHOW_BOUNDING_BOX, showBoundingBox);
            if ((effectiveTimeMultiplier < minTimeMultiplier || effectiveTimeMultiplier > maxTimeMultiplier) &&
                    !Mth.equal(effectiveTimeMultiplier, previousTimeMultiplier)) {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.invalidated_multiplier").withStyle(ChatFormatting.DARK_AQUA));
                user.sendSystemMessage(Component.translatable("mtdu.tip_intensity").withStyle(ChatFormatting.AQUA));
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
                return;
            }

            if (!Mth.equal(manualTimeMultiplier, previousTimeMultiplier)) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.config_updated", manualTimeMultiplier).withStyle(ChatFormatting.DARK_AQUA));
            }


            if (
                    (box.getXsize() > maxFieldSize || box.getYsize() > maxFieldSize || box.getZsize() > maxFieldSize)
                            && (prevBox.getXsize() != box.getXsize() || prevBox.getYsize() != box.getYsize() || prevBox.getZsize() != box.getZsize())
            ) {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.invalidated_size").withStyle(ChatFormatting.DARK_AQUA));
                user.sendSystemMessage(Component.translatable("mtdu.tip_extension").withStyle(ChatFormatting.AQUA));
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
                return;
            }

            if (prevBox.getXsize() != box.getXsize() || prevBox.getYsize() != box.getYsize() || prevBox.getZsize() != box.getZsize()) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.blockPosition());
                user.sendSystemMessage(Component.translatable("mtdu.realigned").withStyle(ChatFormatting.DARK_AQUA));

            }


            if (prevShowBoundingBox != showBoundingBox) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.blockPosition());
                if (showBoundingBox)
                    user.sendSystemMessage(Component.translatable("mtdu.visualization_enabled").withStyle(ChatFormatting.DARK_AQUA));
                else
                    user.sendSystemMessage(Component.translatable("mtdu.visualization_disabled").withStyle(ChatFormatting.DARK_AQUA));
            }

           if (!previousBoundsData.equals(currentBoundsData) || !Mth.equal(previousTimeMultiplier, effectiveTimeMultiplier) || prevShowBoundingBox != showBoundingBox) {
                TemporalDisjunctionUnit.updateRegionServer(
                        bounds[0],
                        bounds[1],
                        effectiveTimeMultiplier,
                        fieldId,
                        showBoundingBox,
                        world.dimension().identifier().toString()
                );
            }


        }
    }

    private Vec3[] calcBounds(Player player, BlockPos offset, BlockPos size, Mirror mirror, Rotation rotation) {
        BlockPos startPos = player.blockPosition().offset(offset).offset(-size.getX() / 2, -size.getY() / 2, -size.getZ() / 2);
        BlockPos endPos = startPos.offset(size);

        BlockPos lowerBounds = new BlockPos(Math.min(startPos.getX(), endPos.getX()), Math.min(startPos.getY(), endPos.getY()), Math.min(startPos.getZ(), endPos.getZ()));
        BlockPos upperBounds = new BlockPos(Math.max(startPos.getX(), endPos.getX()), Math.max(startPos.getY(), endPos.getY()), Math.max(startPos.getZ(), endPos.getZ()));

        lowerBounds = StructureTemplate.transform(lowerBounds, mirror, rotation, player.blockPosition());
        upperBounds = StructureTemplate.transform(upperBounds, mirror, rotation, player.blockPosition());

        return new Vec3[]{new Vec3(lowerBounds.getX(), lowerBounds.getY(), lowerBounds.getZ()), new Vec3(upperBounds.getX(), upperBounds.getY(), upperBounds.getZ())};

    }


}
