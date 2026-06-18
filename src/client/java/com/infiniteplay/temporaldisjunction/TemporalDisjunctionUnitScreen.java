package com.infiniteplay.temporaldisjunction;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Environment(EnvType.CLIENT)
public class TemporalDisjunctionUnitScreen extends Screen {
    private Mirror mirror;
    private final TemporalDisjunctionUnitBlockEntity blockEntity;
    private Rotation rotation;
    private boolean showBoundingBox;
    private CycleButton<Mirror> buttonMirror;
    private CycleButton<Boolean> buttonShowBoundingBox;
    private Button buttonRotate0;
    private Button buttonRotate90;
    private Button buttonRotate180;
    private Button buttonRotate270;
    private EditBox inputTimeMultiplier;
    private EditBox inputPosX;
    private EditBox inputPosY;
    private EditBox inputPosZ;
    private EditBox inputSizeX;
    private EditBox inputSizeY;
    private EditBox inputSizeZ;
    private EditBox inputIntegrity;
    private final DecimalFormat decimalFormat;
    private final Player user;

    public TemporalDisjunctionUnitScreen(TemporalDisjunctionUnitBlockEntity blockEntity, Player user) {
        super(Component.translatable("item.temporaldisjunction.temporal_disjunction_unit"));
        this.blockEntity = blockEntity;
        this.decimalFormat = new DecimalFormat("0.0###");
        this.decimalFormat.setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(Locale.ROOT));
        this.user = user;
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (super.keyPressed(input)) {
            return true;
        }
        if (input.key() == 257 || input.key() == 335) {
            this.done();
            return true;
        }
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float delta) {
        extractor.centeredText(this.font, this.title, this.width / 2, 10, -1);
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.time_multiplier_label", this.blockEntity.minTimeMultiplier, this.blockEntity.maxTimeMultiplier), this.width / 2 - 153, 30, -1);
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.position_label"), this.width / 2 - 153, 70, -1);
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.size_label", this.blockEntity.maxFieldSize), this.width / 2 - 153, 110, -1);
        Component boundingBoxLabel = Component.translatable("screen.temporaldisjunction.bb_label");
        extractor.text(this.font, boundingBoxLabel, this.width / 2 + 154 - this.font.width(boundingBoxLabel), 70, -1);
        super.extractRenderState(extractor, mouseX, mouseY, delta);
    }

    @Override
    public void resize(int width, int height) {
        this.persistInputs();
        super.resize(width, height);
    }

    private boolean updateStructureBlock(StructureBlockEntity.UpdateType updateType) {
        this.persistInputs();
        float integrity = this.parseFloat(this.inputIntegrity.getValue());
        if (this.minecraft.getConnection() != null) {
            this.minecraft.getConnection().send(new ServerboundSetStructureBlockPacket(
                    this.blockEntity.getBlockPos(),
                    updateType,
                    this.blockEntity.getMode(),
                    this.inputTimeMultiplier.getValue(),
                    this.blockEntity.getStructurePos(),
                    this.blockEntity.getStructureSize(),
                    this.blockEntity.getMirror(),
                    this.blockEntity.getRotation(),
                    "tdu@" + this.user.getStringUUID(),
                    false,
                    false,
                    false,
                    this.blockEntity.getShowBoundingBox(),
                    integrity,
                    12345L
            ));
        }
        return true;
    }

    private float parseFloat(String string) {
        try {
            return Float.parseFloat(string);
        } catch (NumberFormatException e) {
            return 1.0F;
        }
    }

    private int parseInt(String string) {
        try {
            return Integer.parseInt(string);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void done() {
        if (this.updateStructureBlock(StructureBlockEntity.UpdateType.UPDATE_DATA)) {
            this.minecraft.setScreen(null);
        }
    }

    private void cancel() {
        this.blockEntity.setMirror(this.mirror);
        this.blockEntity.setRotation(this.rotation);
        this.blockEntity.setShowBoundingBox(this.showBoundingBox);
        this.minecraft.setScreen(null);
    }

    private void updateRotationButton() {
        this.buttonRotate0.active = this.blockEntity.getRotation() != Rotation.NONE;
        this.buttonRotate90.active = this.blockEntity.getRotation() != Rotation.CLOCKWISE_90;
        this.buttonRotate180.active = this.blockEntity.getRotation() != Rotation.CLOCKWISE_180;
        this.buttonRotate270.active = this.blockEntity.getRotation() != Rotation.COUNTERCLOCKWISE_90;
    }

    private void updateTimeMultiplier() {
        String name = this.blockEntity.getStructureName();
        this.inputTimeMultiplier.setValue(name.substring(name.lastIndexOf(":") + 1));
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.done())
                .bounds(this.width / 2 - 4 - 150, 210, 150, 20)
                .build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.cancel())
                .bounds(this.width / 2 + 4, 210, 150, 20)
                .build());

        this.mirror = this.blockEntity.getMirror();
        this.rotation = this.blockEntity.getRotation();
        this.showBoundingBox = this.blockEntity.getShowBoundingBox();

        this.buttonMirror = this.addRenderableWidget(CycleButton.builder(Mirror::symbol, this.mirror)
                .withValues(Mirror.values())
                .displayOnlyValue()
                .create(this.width / 2 - 20, 185, 40, 20, Component.translatable("screen.temporaldisjunction.mirror_label"), (button, value) -> this.blockEntity.setMirror(value)));
        this.buttonShowBoundingBox = this.addRenderableWidget(CycleButton.onOffBuilder(this.blockEntity.getShowBoundingBox())
                .displayOnlyValue()
                .create(this.width / 2 + 104, 80, 50, 20, Component.translatable("screen.temporaldisjunction.bb_label"), (button, value) -> this.blockEntity.setShowBoundingBox(value)));

        this.buttonRotate0 = this.addRenderableWidget(Button.builder(Component.literal("0"), button -> {
            this.blockEntity.setRotation(Rotation.NONE);
            this.updateRotationButton();
        }).bounds(this.width / 2 - 102, 185, 40, 20).build());
        this.buttonRotate90 = this.addRenderableWidget(Button.builder(Component.literal("90"), button -> {
            this.blockEntity.setRotation(Rotation.CLOCKWISE_90);
            this.updateRotationButton();
        }).bounds(this.width / 2 - 61, 185, 40, 20).build());
        this.buttonRotate180 = this.addRenderableWidget(Button.builder(Component.literal("180"), button -> {
            this.blockEntity.setRotation(Rotation.CLOCKWISE_180);
            this.updateRotationButton();
        }).bounds(this.width / 2 + 21, 185, 40, 20).build());
        this.buttonRotate270 = this.addRenderableWidget(Button.builder(Component.literal("270"), button -> {
            this.blockEntity.setRotation(Rotation.COUNTERCLOCKWISE_90);
            this.updateRotationButton();
        }).bounds(this.width / 2 + 62, 185, 40, 20).build());

        BlockPos blockPos = this.blockEntity.getStructurePos();
        Vec3i size = this.blockEntity.getStructureSize();
        this.inputTimeMultiplier = this.addTextBox(this.width / 2 - 152, 40, 300, Component.translatable("screen.temporaldisjunction.time_multiplier_only_label"), "");
        this.inputPosX = this.addTextBox(this.width / 2 - 152, 80, 80, Component.translatable("structure_block.position.x"), Integer.toString(blockPos.getX()));
        this.inputPosY = this.addTextBox(this.width / 2 - 72, 80, 80, Component.translatable("structure_block.position.y"), Integer.toString(blockPos.getY()));
        this.inputPosZ = this.addTextBox(this.width / 2 + 8, 80, 80, Component.translatable("structure_block.position.z"), Integer.toString(blockPos.getZ()));
        this.inputSizeX = this.addTextBox(this.width / 2 - 152, 120, 80, Component.translatable("structure_block.size.x"), Integer.toString(size.getX()));
        this.inputSizeY = this.addTextBox(this.width / 2 - 72, 120, 80, Component.translatable("structure_block.size.y"), Integer.toString(size.getY()));
        this.inputSizeZ = this.addTextBox(this.width / 2 + 8, 120, 80, Component.translatable("structure_block.size.z"), Integer.toString(size.getZ()));
        this.inputIntegrity = this.addTextBox(this.width / 2 - 152, 150, 80, Component.translatable("structure_block.integrity.integrity"), this.decimalFormat.format(this.blockEntity.getIntegrity()));

        this.updateRotationButton();
        this.updateTimeMultiplier();
        this.setInitialFocus(this.inputTimeMultiplier);
        this.updateStructureBlock(StructureBlockEntity.UpdateType.UPDATE_DATA);
    }

    private EditBox addTextBox(int x, int y, int width, Component label, String value) {
        EditBox editBox = new EditBox(this.font, x, y, width, 20, label);
        editBox.setMaxLength(50);
        editBox.setValue(value);
        return this.addRenderableWidget(editBox);
    }

    private void persistInputs() {
        if (this.inputTimeMultiplier == null) {
            return;
        }
        this.blockEntity.setStructurePos(new BlockPos(
                this.parseInt(this.inputPosX.getValue()),
                this.parseInt(this.inputPosY.getValue()),
                this.parseInt(this.inputPosZ.getValue())
        ));
        this.blockEntity.setStructureSize(new Vec3i(
                this.parseInt(this.inputSizeX.getValue()),
                this.parseInt(this.inputSizeY.getValue()),
                this.parseInt(this.inputSizeZ.getValue())
        ));
    }
}
