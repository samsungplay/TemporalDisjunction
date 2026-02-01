package com.infiniteplay.temporaldisjunction;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class TemporalDisjunctionUnitBlockEntity extends StructureBlockBlockEntity {

    String regionID = UUID.randomUUID().toString();
    boolean hasRegion = false;
    public boolean isRedstonePowered = false;

    float maxFieldSize = 3.0f;
    int fieldExtensionLevel;
    float maxTimeMultiplier = 1.0f;
    float minTimeMultiplier = 1.0f;
    int temporalIntensityLevel;

    Box prevBox;
    boolean prevShowBoundingBox = true;
    float prevTimeMultiplier = 1.0f;

    public TemporalDisjunctionUnitBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
        this.setSize(new Vec3i(3, 3, 3));
    }

    @Override
    public boolean supports(BlockState state) {
        return ModBlockEntities.TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY.supports(state);
    }

    @Override
    public BlockEntityType<?> getType() {
        return ModBlockEntities.TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY;
    }

    @Override
    protected void writeData(WriteView view) {
        super.writeData(view);
        view.putString("regionID", regionID);
        view.putBoolean("hasRegion", hasRegion);
        view.putFloat("maxFieldSize", maxFieldSize);
        view.putInt("fieldExtensionLevel", fieldExtensionLevel);
        view.putFloat("maxTimeMultiplier", maxTimeMultiplier);
        view.putFloat("minTimeMultiplier", minTimeMultiplier);
        view.putInt("temporalIntensityLevel", temporalIntensityLevel);
        view.putBoolean("prevShowBoundingBox", prevShowBoundingBox);
        view.putFloat("prevTimeMultiplier", prevTimeMultiplier);
        if(prevBox != null) {
            view.putDouble("prevBoxMinX",prevBox.minX);
            view.putDouble("prevBoxMinY",prevBox.minY);
            view.putDouble("prevBoxMinZ",prevBox.minZ);
            view.putDouble("prevBoxMaxX",prevBox.maxX);
            view.putDouble("prevBoxMaxY",prevBox.maxY);
            view.putDouble("prevBoxMaxZ",prevBox.maxZ);
        }
    }

    @Override
    protected void readData(ReadView view) {
        super.readData(view);
        regionID = view.getString("regionID", "unknown");
        hasRegion = view.getBoolean("hasRegion", false);
        maxFieldSize = view.getFloat("maxFieldSize", 3.0f);
        fieldExtensionLevel = view.getInt("fieldExtensionLevel", 0);
        maxTimeMultiplier = view.getFloat("maxTimeMultiplier", 1.0f);
        minTimeMultiplier = view.getFloat("minTimeMultiplier", 1.0f);
        temporalIntensityLevel = view.getInt("temporalIntensityLevel", 0);
        prevShowBoundingBox = view.getBoolean("prevShowBoundingBox", false);
        prevTimeMultiplier = view.getFloat("prevTimeMultiplier", 1.0f);
        double prevBoxMinX = view.getDouble("prevBoxMinX", 0.0d);
        double prevBoxMinY = view.getDouble("prevBoxMinY", 0.0d);
        double prevBoxMinZ = view.getDouble("prevBoxMinZ", 0.0d);
        double prevBoxMaxX = view.getDouble("prevBoxMaxX", 0.0d);
        double prevBoxMaxY = view.getDouble("prevBoxMaxY", 0.0d);
        double prevBoxMaxZ = view.getDouble("prevBoxMaxZ", 0.0d);
        prevBox = new Box(new Vec3d(prevBoxMinX,prevBoxMinY, prevBoxMinZ), new Vec3d(prevBoxMaxX,prevBoxMaxY, prevBoxMaxZ));
    }

    public void tickServer(ServerWorld world) {
    }


    @Override
    public boolean openScreen(PlayerEntity player) {

        if (player.getEntityWorld().isClient()) {
            player.openStructureBlockScreen(this);
        }

        return true;


    }

    public Vec3d[] calcBounds() {
        BlockPos startPos = this.getPos().add(this.getOffset()).add(0, -1, 0);
        BlockPos endPos = startPos.add(this.getSize());
        BlockPos lowerBounds = new BlockPos(Math.min(startPos.getX(), endPos.getX()), Math.min(startPos.getY(), endPos.getY()), Math.min(startPos.getZ(), endPos.getZ()));
        BlockPos upperBounds = new BlockPos(Math.max(startPos.getX(), endPos.getX()), Math.max(startPos.getY(), endPos.getY()), Math.max(startPos.getZ(), endPos.getZ()));

        StructurePlacementData placementData = (new StructurePlacementData()).setMirror(this.getMirror()).setRotation(this.getRotation()).setIgnoreEntities(true).setPosition(this.getPos());

        lowerBounds = StructureTemplate.transform(placementData, lowerBounds);
        upperBounds = StructureTemplate.transform(placementData, upperBounds);


        return new Vec3d[]{new Vec3d(lowerBounds.getX(), lowerBounds.getY(), lowerBounds.getZ()), new Vec3d(upperBounds.getX(), upperBounds.getY(), upperBounds.getZ())};

    }

    @Override
    public void setTemplateName(@Nullable String name) {
        super.setTemplateName(name);
        if (world == null)
            return;


        if (name != null && !this.world.isClient()) {

            if (name.length() == 0) {
                name = "1.0";
            }

            float timeMultiplier = Float.parseFloat(name.substring(name.lastIndexOf(":") + 1));

            try {
                if (!validateTimeMultiplier(timeMultiplier, false)) {
                    return;
                }


                if (hasRegion && !MathHelper.approximatelyEquals(prevTimeMultiplier, timeMultiplier)) {


                    ModUtils.playSound(world, ModSounds.LINK_SOUND, pos);
                    PlayerEntity player = getPlayer();
                    if (player != null)
                        player.sendMessage(Text.translatable("tdu.config_updated",timeMultiplier).formatted(Formatting.DARK_AQUA), false);
                    TemporalDisjunctionUnit.setTimeMultiplier(regionID, timeMultiplier);
                } else if (!hasRegion && world instanceof ServerWorld && isRedstonePowered) {
                    initRegion((ServerWorld) world);
                }
            } finally {
                prevTimeMultiplier = timeMultiplier;

            }

        }

    }

    private PlayerEntity getPlayer() {
        if (this.getMetadata().isEmpty()) {
            return null;
        }
        if (world == null) {
            return null;
        }

        try {

            UUID playerUUID = UUID.fromString(this.getMetadata().split("@")[1]);
            return world.getPlayerByUuid(playerUUID);
        } catch (ArrayIndexOutOfBoundsException e) {
            return null;
        }


    }


    private boolean validateTimeMultiplier(float timeMultiplier, boolean alwaysShowMessage) {

        if ((timeMultiplier < minTimeMultiplier || timeMultiplier > maxTimeMultiplier) &&
                (alwaysShowMessage || !MathHelper.approximatelyEquals(prevTimeMultiplier, timeMultiplier))) {
            ModUtils.playSound(getWorld(), ModSounds.ERROR_SOUND, this.getPos());

            PlayerEntity player = getPlayer();
            if (player != null) {
                player.sendMessage(Text.translatable("tdu.invalidated_multiplier").formatted(Formatting.DARK_AQUA), false);
                player.sendMessage(Text.translatable("tdu.tip_intensity").formatted(Formatting.AQUA), false);
            }
            deInitRegion(false);
            return false;
        }

        return true;
    }

    private boolean validateBounds(Box box, boolean alwaysShowMessage) {
        if ((box.getLengthX() > maxFieldSize || box.getLengthY() > maxFieldSize || box.getLengthZ() > maxFieldSize) &&
                (alwaysShowMessage || prevBox.getLengthX() != box.getLengthX() || prevBox.getLengthY() != box.getLengthY() || prevBox.getLengthZ() != box.getLengthZ())) {
            ModUtils.playSound(this.getWorld(), ModSounds.ERROR_SOUND, this.getPos());
            PlayerEntity player = getPlayer();
            if (player != null) {
                player.sendMessage(Text.translatable("tdu.invalidated_size").formatted(Formatting.DARK_AQUA), false);
                player.sendMessage(Text.translatable("tdu.tip_extension").formatted(Formatting.AQUA), false);
            }
            deInitRegion(false);
            return false;
        }

        return true;
    }


    @Override
    public void setOffset(BlockPos pos) {
        super.setOffset(pos);

        if (world == null) return;

        if (!this.world.isClient()) {
            Vec3d[] bounds = calcBounds();
            Box box = new Box(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {

                if (!validateBounds(box, false)) {
                    return;
                }

                if (this.getWorld() != null && hasRegion && (prevBox.getLengthX() != box.getLengthX() || prevBox.getLengthY() != box.getLengthY() || prevBox.getLengthZ() != box.getLengthZ())) {
                    ModUtils.playSound(world, ModSounds.LINK_SOUND, pos);
                    PlayerEntity player = getPlayer();
                    if (player != null)
                        player.sendMessage(Text.translatable("tdu.realigned").formatted(Formatting.DARK_AQUA), false);
                    TemporalDisjunctionUnit.setRegionBounds(regionID, bounds[0], bounds[1], this.getWorld().getRegistryKey().getValue().toString());
                } else if (!hasRegion && world instanceof ServerWorld && isRedstonePowered) {
                    initRegion((ServerWorld) world);
                }
            } finally {
                prevBox = box;
            }


        }

    }

    @Override
    public void setSize(Vec3i size) {
        super.setSize(size);

        if (world == null) return;

        if (!this.world.isClient()) {
            Vec3d[] bounds = calcBounds();
            Box box = new Box(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {
                if (!validateBounds(box, false)) {
                    return;
                }

                if (this.getWorld() != null && hasRegion && (prevBox.getLengthX() != box.getLengthX() || prevBox.getLengthY() != box.getLengthY() || prevBox.getLengthZ() != box.getLengthZ())) {
                    ModUtils.playSound(world, ModSounds.LINK_SOUND, pos);
                    PlayerEntity player = getPlayer();
                    if (player != null)
                        player.sendMessage(Text.translatable("tdu.realigned").formatted(Formatting.DARK_AQUA), false);
                    TemporalDisjunctionUnit.setRegionBounds(regionID, bounds[0], bounds[1], this.getWorld().getRegistryKey().getValue().toString());
                } else if (!hasRegion && world instanceof ServerWorld && isRedstonePowered) {
                    initRegion((ServerWorld) world);
                }
            } finally {
                prevBox = box;
            }


        }

    }

    @Override
    public void setShowBoundingBox(boolean showBoundingBox) {
        super.setShowBoundingBox(showBoundingBox);

        if (hasRegion && !this.world.isClient() && prevShowBoundingBox != showBoundingBox) {
            ModUtils.playSound(world, ModSounds.LINK_SOUND, pos);
            PlayerEntity player = getPlayer();
            if (player != null) {
                if (showBoundingBox)
                    player.sendMessage(Text.translatable("tdu.visualization_enabled").formatted(Formatting.DARK_AQUA), false);
                else
                    player.sendMessage(Text.translatable("tdu.visualization_disabled").formatted(Formatting.DARK_AQUA), false);
            }

            TemporalDisjunctionUnit.setRegionShowBoundingBox(regionID, showBoundingBox);

            prevShowBoundingBox = showBoundingBox;
        }
    }


    public void initRegion(ServerWorld serverWorld) {
        Vec3d[] bounds = calcBounds();

        if (!hasRegion) {
            String name = this.getTemplateName();

            if (name.length() == 0) {
                name = "1.0";
            }
            float timeMultiplier = Float.parseFloat(name.substring(name.lastIndexOf(":") + 1));
            Box box = new Box(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {
                if (!validateTimeMultiplier(timeMultiplier, true)) {
                    return;
                }


                if (!validateBounds(box, true)) {
                    ModUtils.playSound(getWorld(), ModSounds.ERROR_SOUND, this.getPos());
                    return;
                }

                PlayerEntity player = getPlayer();
                if (player != null)
                    player.sendMessage(Text.translatable("tdu.initialized", timeMultiplier).formatted(Formatting.DARK_AQUA), false);
                ModUtils.playSound(world, ModSounds.REGISTER_SOUND, pos);
                TemporalDisjunctionUnit.encapsulateRegionServer(bounds[0], bounds[1], timeMultiplier, serverWorld.getRegistryKey().getValue().toString(), regionID, shouldShowBoundingBox());

                hasRegion = true;
            } finally {
                prevBox = box;
                prevTimeMultiplier = timeMultiplier;
            }
        }

    }

    public void deInitRegion(boolean sendMessage) {
        if (sendMessage && hasRegion) {
            PlayerEntity player = getPlayer();
            if (player != null) {
                player.sendMessage(Text.translatable("tdu.suspended").formatted(Formatting.DARK_AQUA), false);
            }
        }

        if (hasRegion) {
            ModUtils.playSound(world, ModSounds.ERROR_SOUND, pos);
        }
        TemporalDisjunctionUnit.deEncapsulateRegionServer(regionID);

        hasRegion = false;
    }
}
