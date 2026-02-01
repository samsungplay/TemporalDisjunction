package com.infiniteplay.temporaldisjunction;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class MTDUItem extends Item {
    public MTDUItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!world.isClient() && hand == Hand.OFF_HAND) {
            ItemStack stack = user.getStackInHand(hand);

            String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
            BlockMirror mirror = BlockMirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
            BlockRotation rotation = BlockRotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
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
                    ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.getBlockPos());
                    user.sendMessage(Text.translatable("mtdu.invalidated_multiplier").formatted(Formatting.DARK_AQUA), false);
                    user.sendMessage(Text.translatable("mtdu.tip_intensity").formatted(Formatting.AQUA), false);
                    return ActionResult.FAIL;
                }
                Vec3d[] bounds = calcBounds(user, offset, size, mirror, rotation);
                Box box = new Box(bounds[0], bounds[1]);
                if (box.getLengthX() > maxFieldSize || box.getLengthY() > maxFieldSize || box.getLengthZ() > maxFieldSize) {
                    ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.getBlockPos());
                    user.sendMessage(Text.translatable("mtdu.invalidated_size").formatted(Formatting.DARK_AQUA), false);
                    user.sendMessage(Text.translatable("mtdu.tip_extension").formatted(Formatting.AQUA), false);
                    return ActionResult.FAIL;
                }
                DisjunctionField field = TemporalDisjunctionUnit.encapsulateRegionServer(
                        bounds[0],
                        bounds[1],
                        effectiveTimeMultiplier,
                        world.getRegistryKey().getValue().toString(),
                        showBoundingBox
                );
                stack.set(ModComponents.FIELD_ID, field.id);
                ModUtils.playSound(world, ModSounds.REGISTER_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.initialized",effectiveTimeMultiplier).formatted(Formatting.DARK_AQUA), false);
            } else {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.suspended").formatted(Formatting.DARK_AQUA), false);
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
            }
            return ActionResult.SUCCESS_SERVER;
        }

        return ActionResult.PASS;
    }


    @Override
    public void inventoryTick(ItemStack stack, ServerWorld world, Entity entity, @Nullable EquipmentSlot slot) {
        if (!world.isClient() && entity instanceof PlayerEntity) {
            PlayerEntity user = (PlayerEntity) entity;
            String fieldId = stack.getOrDefault(ModComponents.FIELD_ID, "");
            if (fieldId.isEmpty()) {
                return;
            }
            BlockMirror mirror = BlockMirror.valueOf(stack.getOrDefault(ModComponents.MIRROR, "NONE"));
            BlockRotation rotation = BlockRotation.valueOf(stack.getOrDefault(ModComponents.ROTATION, "NONE"));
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
            Vec3d[] bounds = calcBounds(user, offset, size, mirror, rotation);
            Box box = new Box(bounds[0], bounds[1]);
            float effectiveTimeMultiplier = manualTimeMultiplier;
            BlockPos lowerBoundBlockPos = new BlockPos((int) bounds[0].getX(), (int) bounds[0].getY(), (int) bounds[0].getZ());
            BlockPos upperBoundBlockPos = new BlockPos((int) bounds[1].getX(), (int) bounds[1].getY(), (int) bounds[1].getZ());
            String currentBoundsData = ModUtils.toString(lowerBoundBlockPos) + "&" + ModUtils.toString(upperBoundBlockPos);
            String previousBoundsData = stack.getOrDefault(ModComponents.PREV_BOUNDS, "");
            if (previousBoundsData.isEmpty()) {
                previousBoundsData = currentBoundsData;
            }
            float previousTimeMultiplier = stack.getOrDefault(ModComponents.PREV_TIME_MULTIPLIER, effectiveTimeMultiplier);

            String[] split = previousBoundsData.split("&");
            BlockPos prevLowerBoundBlockPos = ModUtils.fromString(split[0]);
            BlockPos prevUpperBoundBlockPos = ModUtils.fromString(split[1]);
            Box prevBox = new Box(new Vec3d(prevLowerBoundBlockPos.getX(), prevLowerBoundBlockPos.getY(), prevLowerBoundBlockPos.getZ()), new Vec3d(prevUpperBoundBlockPos.getX(), prevUpperBoundBlockPos.getY(), prevUpperBoundBlockPos.getZ()));

            stack.set(ModComponents.PREV_BOUNDS, currentBoundsData);
            stack.set(ModComponents.PREV_TIME_MULTIPLIER, effectiveTimeMultiplier);
            stack.set(ModComponents.PREV_SHOW_BOUNDING_BOX, showBoundingBox);
            if ((effectiveTimeMultiplier < minTimeMultiplier || effectiveTimeMultiplier > maxTimeMultiplier) &&
                    !MathHelper.approximatelyEquals(effectiveTimeMultiplier, previousTimeMultiplier)) {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.invalidated_multiplier").formatted(Formatting.DARK_AQUA), false);
                user.sendMessage(Text.translatable("mtdu.tip_intensity").formatted(Formatting.AQUA), false);
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
                return;
            }

            if (!MathHelper.approximatelyEquals(manualTimeMultiplier, previousTimeMultiplier)) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.config_updated", manualTimeMultiplier).formatted(Formatting.DARK_AQUA), false);
            }


            if (
                    (box.getLengthX() > maxFieldSize || box.getLengthY() > maxFieldSize || box.getLengthZ() > maxFieldSize)
                            && (prevBox.getLengthX() != box.getLengthX() || prevBox.getLengthY() != box.getLengthY() || prevBox.getLengthZ() != box.getLengthZ())
            ) {
                ModUtils.playSound(world, ModSounds.ERROR_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.invalidated_size").formatted(Formatting.DARK_AQUA), false);
                user.sendMessage(Text.translatable("mtdu.tip_extension").formatted(Formatting.AQUA), false);
                TemporalDisjunctionUnit.deEncapsulateRegionServer(fieldId);
                stack.set(ModComponents.FIELD_ID, "");
                return;
            }

            if (prevBox.getLengthX() != box.getLengthX() || prevBox.getLengthY() != box.getLengthY() || prevBox.getLengthZ() != box.getLengthZ()) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.getBlockPos());
                user.sendMessage(Text.translatable("mtdu.realigned").formatted(Formatting.DARK_AQUA), false);

            }


            if (prevShowBoundingBox != showBoundingBox) {
                ModUtils.playSound(world, ModSounds.LINK_SOUND, user.getBlockPos());
                if (showBoundingBox)
                    user.sendMessage(Text.translatable("mtdu.visualization_enabled").formatted(Formatting.DARK_AQUA), false);
                else
                    user.sendMessage(Text.translatable("mtdu.visualization_disabled").formatted(Formatting.DARK_AQUA), false);
            }

           if (!previousBoundsData.equals(currentBoundsData) || !MathHelper.approximatelyEquals(previousTimeMultiplier, effectiveTimeMultiplier) || prevShowBoundingBox != showBoundingBox) {
                TemporalDisjunctionUnit.updateRegionServer(
                        bounds[0],
                        bounds[1],
                        effectiveTimeMultiplier,
                        fieldId,
                        showBoundingBox,
                        world.getRegistryKey().getValue().toString()
                );
            }


        }
    }

    private Vec3d[] calcBounds(PlayerEntity player, BlockPos offset, BlockPos size, BlockMirror mirror, BlockRotation rotation) {
        BlockPos startPos = player.getBlockPos().add(offset).add(-size.getX() / 2, -size.getY() / 2, -size.getZ() / 2);
        BlockPos endPos = startPos.add(size);

        BlockPos lowerBounds = new BlockPos(Math.min(startPos.getX(), endPos.getX()), Math.min(startPos.getY(), endPos.getY()), Math.min(startPos.getZ(), endPos.getZ()));
        BlockPos upperBounds = new BlockPos(Math.max(startPos.getX(), endPos.getX()), Math.max(startPos.getY(), endPos.getY()), Math.max(startPos.getZ(), endPos.getZ()));

        StructurePlacementData placementData = (new StructurePlacementData()).setMirror(mirror).setRotation(rotation).setIgnoreEntities(true).setPosition(player.getBlockPos());
        ;


        lowerBounds = StructureTemplate.transform(placementData, lowerBounds);
        upperBounds = StructureTemplate.transform(placementData, upperBounds);

        return new Vec3d[]{new Vec3d(lowerBounds.getX(), lowerBounds.getY(), lowerBounds.getZ()), new Vec3d(upperBounds.getX(), upperBounds.getY(), upperBounds.getZ())};

    }


}
