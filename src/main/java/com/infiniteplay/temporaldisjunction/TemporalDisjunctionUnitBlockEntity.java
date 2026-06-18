package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class TemporalDisjunctionUnitBlockEntity extends StructureBlockEntity {

    String regionID = UUID.randomUUID().toString();
    boolean hasRegion = false;
    public boolean isRedstonePowered = false;

    float maxFieldSize = 3.0f;
    int fieldExtensionLevel;
    float maxTimeMultiplier = 1.0f;
    float minTimeMultiplier = 1.0f;
    int temporalIntensityLevel;

    AABB prevBox;
    boolean prevShowBoundingBox = true;
    float prevTimeMultiplier = 1.0f;

    public TemporalDisjunctionUnitBlockEntity(BlockPos worldPosition, BlockState state) {
        super(worldPosition, state);
        this.setStructureSize(new Vec3i(3, 3, 3));
    }

    @Override
    public BlockEntityType<?> getType() {
        return ModBlockEntities.TEMPORAL_DISJUNCTION_UNIT_BLOCK_ENTITY;
    }

    @Override
    protected void saveAdditional(ValueOutput view) {
        super.saveAdditional(view);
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
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        regionID = view.getStringOr("regionID", "unknown");
        hasRegion = view.getBooleanOr("hasRegion", false);
        maxFieldSize = view.getFloatOr("maxFieldSize", 3.0f);
        fieldExtensionLevel = view.getIntOr("fieldExtensionLevel", 0);
        maxTimeMultiplier = view.getFloatOr("maxTimeMultiplier", 1.0f);
        minTimeMultiplier = view.getFloatOr("minTimeMultiplier", 1.0f);
        temporalIntensityLevel = view.getIntOr("temporalIntensityLevel", 0);
        prevShowBoundingBox = view.getBooleanOr("prevShowBoundingBox", false);
        prevTimeMultiplier = view.getFloatOr("prevTimeMultiplier", 1.0f);
        double prevBoxMinX = view.getDoubleOr("prevBoxMinX", 0.0d);
        double prevBoxMinY = view.getDoubleOr("prevBoxMinY", 0.0d);
        double prevBoxMinZ = view.getDoubleOr("prevBoxMinZ", 0.0d);
        double prevBoxMaxX = view.getDoubleOr("prevBoxMaxX", 0.0d);
        double prevBoxMaxY = view.getDoubleOr("prevBoxMaxY", 0.0d);
        double prevBoxMaxZ = view.getDoubleOr("prevBoxMaxZ", 0.0d);
        prevBox = new AABB(new Vec3(prevBoxMinX,prevBoxMinY, prevBoxMinZ), new Vec3(prevBoxMaxX,prevBoxMaxY, prevBoxMaxZ));
    }

    public void tickServer(ServerLevel level) {
    }


    @Override
    public boolean usedBy(Player player) {

        if (player.level().isClientSide()) {
            player.openStructureBlock(this);
        }

        return true;


    }

    public Vec3[] calcBounds() {
        BlockPos startPos = this.getBlockPos().offset(this.getStructurePos()).offset(0, -1, 0);
        BlockPos endPos = startPos.offset(this.getStructureSize());
        BlockPos lowerBounds = new BlockPos(Math.min(startPos.getX(), endPos.getX()), Math.min(startPos.getY(), endPos.getY()), Math.min(startPos.getZ(), endPos.getZ()));
        BlockPos upperBounds = new BlockPos(Math.max(startPos.getX(), endPos.getX()), Math.max(startPos.getY(), endPos.getY()), Math.max(startPos.getZ(), endPos.getZ()));

        lowerBounds = StructureTemplate.transform(lowerBounds, this.getMirror(), this.getRotation(), this.getBlockPos());
        upperBounds = StructureTemplate.transform(upperBounds, this.getMirror(), this.getRotation(), this.getBlockPos());


        return new Vec3[]{new Vec3(lowerBounds.getX(), lowerBounds.getY(), lowerBounds.getZ()), new Vec3(upperBounds.getX(), upperBounds.getY(), upperBounds.getZ())};

    }

    @Override
    public void setStructureName(@Nullable String name) {
        super.setStructureName(name);
        if (level == null)
            return;


        if (name != null && !this.level.isClientSide()) {

            if (name.length() == 0) {
                name = "1.0";
            }

            float timeMultiplier = Float.parseFloat(name.substring(name.lastIndexOf(":") + 1));

            try {
                if (!validateTimeMultiplier(timeMultiplier, false)) {
                    return;
                }


                if (hasRegion && !Mth.equal(prevTimeMultiplier, timeMultiplier)) {


                    ModUtils.playSound(level, ModSounds.LINK_SOUND, worldPosition);
                    Player player = getPlayer();
                    if (player != null)
                        player.sendSystemMessage(Component.translatable("tdu.config_updated",timeMultiplier).withStyle(ChatFormatting.DARK_AQUA));
                    TemporalDisjunctionUnit.setTimeMultiplier(regionID, timeMultiplier);
                } else if (!hasRegion && level instanceof ServerLevel && isRedstonePowered) {
                    initRegion((ServerLevel) level);
                }
            } finally {
                prevTimeMultiplier = timeMultiplier;

            }

        }

    }

    private Player getPlayer() {
        if (this.getMetaData().isEmpty()) {
            return null;
        }
        if (level == null) {
            return null;
        }

        try {

            UUID playerUUID = UUID.fromString(this.getMetaData().split("@")[1]);
            return level.getPlayerByUUID(playerUUID);
        } catch (ArrayIndexOutOfBoundsException e) {
            return null;
        }


    }


    private boolean validateTimeMultiplier(float timeMultiplier, boolean alwaysShowMessage) {

        if ((timeMultiplier < minTimeMultiplier || timeMultiplier > maxTimeMultiplier) &&
                (alwaysShowMessage || !Mth.equal(prevTimeMultiplier, timeMultiplier))) {
            ModUtils.playSound(getLevel(), ModSounds.ERROR_SOUND, this.getBlockPos());

            Player player = getPlayer();
            if (player != null) {
                player.sendSystemMessage(Component.translatable("tdu.invalidated_multiplier").withStyle(ChatFormatting.DARK_AQUA));
                player.sendSystemMessage(Component.translatable("tdu.tip_intensity").withStyle(ChatFormatting.AQUA));
            }
            deInitRegion(false);
            return false;
        }

        return true;
    }

    private boolean validateBounds(AABB box, boolean alwaysShowMessage) {
        if ((box.getXsize() > maxFieldSize || box.getYsize() > maxFieldSize || box.getZsize() > maxFieldSize) &&
                (alwaysShowMessage || prevBox.getXsize() != box.getXsize() || prevBox.getYsize() != box.getYsize() || prevBox.getZsize() != box.getZsize())) {
            ModUtils.playSound(this.getLevel(), ModSounds.ERROR_SOUND, this.getBlockPos());
            Player player = getPlayer();
            if (player != null) {
                player.sendSystemMessage(Component.translatable("tdu.invalidated_size").withStyle(ChatFormatting.DARK_AQUA));
                player.sendSystemMessage(Component.translatable("tdu.tip_extension").withStyle(ChatFormatting.AQUA));
            }
            deInitRegion(false);
            return false;
        }

        return true;
    }


    @Override
    public void setStructurePos(BlockPos worldPosition) {
        super.setStructurePos(worldPosition);

        if (level == null) return;

        if (!this.level.isClientSide()) {
            Vec3[] bounds = calcBounds();
            AABB box = new AABB(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {

                if (!validateBounds(box, false)) {
                    return;
                }

                if (this.getLevel() != null && hasRegion && (prevBox.getXsize() != box.getXsize() || prevBox.getYsize() != box.getYsize() || prevBox.getZsize() != box.getZsize())) {
                    ModUtils.playSound(level, ModSounds.LINK_SOUND, worldPosition);
                    Player player = getPlayer();
                    if (player != null)
                        player.sendSystemMessage(Component.translatable("tdu.realigned").withStyle(ChatFormatting.DARK_AQUA));
                    TemporalDisjunctionUnit.setRegionBounds(regionID, bounds[0], bounds[1], this.getLevel().dimension().identifier().toString());
                } else if (!hasRegion && level instanceof ServerLevel && isRedstonePowered) {
                    initRegion((ServerLevel) level);
                }
            } finally {
                prevBox = box;
            }


        }

    }

    @Override
    public void setStructureSize(Vec3i size) {
        super.setStructureSize(size);

        if (level == null) return;

        if (!this.level.isClientSide()) {
            Vec3[] bounds = calcBounds();
            AABB box = new AABB(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {
                if (!validateBounds(box, false)) {
                    return;
                }

                if (this.getLevel() != null && hasRegion && (prevBox.getXsize() != box.getXsize() || prevBox.getYsize() != box.getYsize() || prevBox.getZsize() != box.getZsize())) {
                    ModUtils.playSound(level, ModSounds.LINK_SOUND, worldPosition);
                    Player player = getPlayer();
                    if (player != null)
                        player.sendSystemMessage(Component.translatable("tdu.realigned").withStyle(ChatFormatting.DARK_AQUA));
                    TemporalDisjunctionUnit.setRegionBounds(regionID, bounds[0], bounds[1], this.getLevel().dimension().identifier().toString());
                } else if (!hasRegion && level instanceof ServerLevel && isRedstonePowered) {
                    initRegion((ServerLevel) level);
                }
            } finally {
                prevBox = box;
            }


        }

    }

    @Override
    public void setShowBoundingBox(boolean showBoundingBox) {
        super.setShowBoundingBox(showBoundingBox);

        if (hasRegion && !this.level.isClientSide() && prevShowBoundingBox != showBoundingBox) {
            ModUtils.playSound(level, ModSounds.LINK_SOUND, worldPosition);
            Player player = getPlayer();
            if (player != null) {
                if (showBoundingBox)
                    player.sendSystemMessage(Component.translatable("tdu.visualization_enabled").withStyle(ChatFormatting.DARK_AQUA));
                else
                    player.sendSystemMessage(Component.translatable("tdu.visualization_disabled").withStyle(ChatFormatting.DARK_AQUA));
            }

            TemporalDisjunctionUnit.setRegionShowBoundingBox(regionID, showBoundingBox);

            prevShowBoundingBox = showBoundingBox;
        }
    }


    public void initRegion(ServerLevel serverWorld) {
        Vec3[] bounds = calcBounds();

        if (!hasRegion) {
            String name = this.getStructureName();

            if (name.length() == 0) {
                name = "1.0";
            }
            float timeMultiplier = Float.parseFloat(name.substring(name.lastIndexOf(":") + 1));
            AABB box = new AABB(bounds[0], bounds[1]);

            if (prevBox == null) {
                prevBox = box;
            }

            try {
                if (!validateTimeMultiplier(timeMultiplier, true)) {
                    return;
                }


                if (!validateBounds(box, true)) {
                    ModUtils.playSound(getLevel(), ModSounds.ERROR_SOUND, this.getBlockPos());
                    return;
                }

                Player player = getPlayer();
                if (player != null)
                    player.sendSystemMessage(Component.translatable("tdu.initialized", timeMultiplier).withStyle(ChatFormatting.DARK_AQUA));
                ModUtils.playSound(level, ModSounds.REGISTER_SOUND, worldPosition);
                TemporalDisjunctionUnit.encapsulateRegionServer(bounds[0], bounds[1], timeMultiplier, serverWorld.dimension().identifier().toString(), regionID, getShowBoundingBox());

                hasRegion = true;
            } finally {
                prevBox = box;
                prevTimeMultiplier = timeMultiplier;
            }
        }

    }

    public void deInitRegion(boolean sendMessage) {
        if (sendMessage && hasRegion) {
            Player player = getPlayer();
            if (player != null) {
                player.sendSystemMessage(Component.translatable("tdu.suspended").withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        if (hasRegion) {
            ModUtils.playSound(level, ModSounds.ERROR_SOUND, worldPosition);
        }
        TemporalDisjunctionUnit.deEncapsulateRegionServer(regionID);

        hasRegion = false;
    }
}
