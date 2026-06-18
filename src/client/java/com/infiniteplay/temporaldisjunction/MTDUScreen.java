package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.MTDUSyncC2SPacket;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Environment(EnvType.CLIENT)
public class MTDUScreen extends Screen {
    private Mirror mirror;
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
    private final DecimalFormat decimalFormat;
    private final float minTimeMultiplier;
    private final float maxTimeMultiplier;
    private float timeMultiplier;
    private final float maxFieldSize;
    private BlockPos offset;
    private BlockPos size;
    private final int slot;
    private final ItemStack stack;

    public MTDUScreen(int slot, float minTimeMultiplier, float maxTimeMultiplier, float timeMultiplier,
                      float maxFieldSize, Mirror mirror, Rotation rotation, boolean showBoundingBox,
                      BlockPos size, BlockPos offset, ItemStack stack) {
        super(Component.translatable("screen.temporaldisjunction.mtdu"));
        this.decimalFormat = new DecimalFormat("0.0###");
        this.decimalFormat.setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(Locale.ROOT));
        this.minTimeMultiplier = minTimeMultiplier;
        this.maxTimeMultiplier = maxTimeMultiplier;
        this.timeMultiplier = timeMultiplier;
        this.maxFieldSize = maxFieldSize;
        this.mirror = mirror;
        this.rotation = rotation;
        this.showBoundingBox = showBoundingBox;
        this.size = size;
        this.offset = offset;
        this.slot = slot;
        this.stack = stack;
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
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.time_multiplier_label", this.minTimeMultiplier, this.maxTimeMultiplier), this.width / 2 - 153, 30, -1);
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.position_label"), this.width / 2 - 153, 70, -1);
        extractor.text(this.font, Component.translatable("screen.temporaldisjunction.size_label", this.maxFieldSize), this.width / 2 - 153, 110, -1);
        Component boundingBoxLabel = Component.translatable("screen.temporaldisjunction.bb_label");
        extractor.text(this.font, boundingBoxLabel, this.width / 2 + 154 - this.font.width(boundingBoxLabel), 70, -1);
        super.extractRenderState(extractor, mouseX, mouseY, delta);
    }

    @Override
    public void resize(int width, int height) {
        this.persistInputs();
        super.resize(width, height);
    }

    private boolean updateMTDU() {
        this.persistInputs();

        this.stack.set(ModComponents.OFFSET, ModUtils.toString(this.offset));
        this.stack.set(ModComponents.SIZE, ModUtils.toString(this.size));
        this.stack.set(ModComponents.TIME_MULTIPLIER, this.timeMultiplier);
        this.stack.set(ModComponents.MIRROR, this.mirror.name());
        this.stack.set(ModComponents.ROTATION, this.rotation.name());
        this.stack.set(ModComponents.SHOW_BOUNDING_BOX, this.showBoundingBox);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeInt(this.slot);
        buf.writeBlockPos(this.offset);
        buf.writeBlockPos(this.size);
        buf.writeFloat(this.timeMultiplier);
        buf.writeEnum(this.mirror);
        buf.writeEnum(this.rotation);
        buf.writeBoolean(this.showBoundingBox);
        ClientPlayNetworking.send(new MTDUSyncC2SPacket(buf));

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

    private void persistInputs() {
        if (this.inputTimeMultiplier == null) {
            return;
        }
        this.timeMultiplier = this.parseFloat(this.inputTimeMultiplier.getValue());
        this.offset = new BlockPos(
                this.parseInt(this.inputPosX.getValue()),
                this.parseInt(this.inputPosY.getValue()),
                this.parseInt(this.inputPosZ.getValue())
        );
        this.size = new BlockPos(
                this.parseInt(this.inputSizeX.getValue()),
                this.parseInt(this.inputSizeY.getValue()),
                this.parseInt(this.inputSizeZ.getValue())
        );
    }

    private void done() {
        if (this.updateMTDU()) {
            this.minecraft.setScreen(null);
        }
    }

    private void cancel() {
        this.minecraft.setScreen(null);
    }

    private void updateRotationButton() {
        this.buttonRotate0.active = this.rotation != Rotation.NONE;
        this.buttonRotate90.active = this.rotation != Rotation.CLOCKWISE_90;
        this.buttonRotate180.active = this.rotation != Rotation.CLOCKWISE_180;
        this.buttonRotate270.active = this.rotation != Rotation.COUNTERCLOCKWISE_90;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.done())
                .bounds(this.width / 2 - 4 - 150, 210, 150, 20)
                .build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.cancel())
                .bounds(this.width / 2 + 4, 210, 150, 20)
                .build());

        this.buttonMirror = this.addRenderableWidget(CycleButton.builder(Mirror::symbol, this.mirror)
                .withValues(Mirror.values())
                .displayOnlyValue()
                .create(this.width / 2 - 20, 185, 40, 20, Component.translatable("screen.temporaldisjunction.mirror_label"), (button, value) -> this.mirror = value));
        this.buttonShowBoundingBox = this.addRenderableWidget(CycleButton.onOffBuilder(this.showBoundingBox)
                .displayOnlyValue()
                .create(this.width / 2 + 104, 80, 50, 20, Component.translatable("screen.temporaldisjunction.bb_label"), (button, value) -> this.showBoundingBox = value));

        this.buttonRotate0 = this.addRenderableWidget(Button.builder(Component.literal("0"), button -> {
            this.rotation = Rotation.NONE;
            this.updateRotationButton();
        }).bounds(this.width / 2 - 102, 185, 40, 20).build());
        this.buttonRotate90 = this.addRenderableWidget(Button.builder(Component.literal("90"), button -> {
            this.rotation = Rotation.CLOCKWISE_90;
            this.updateRotationButton();
        }).bounds(this.width / 2 - 61, 185, 40, 20).build());
        this.buttonRotate180 = this.addRenderableWidget(Button.builder(Component.literal("180"), button -> {
            this.rotation = Rotation.CLOCKWISE_180;
            this.updateRotationButton();
        }).bounds(this.width / 2 + 21, 185, 40, 20).build());
        this.buttonRotate270 = this.addRenderableWidget(Button.builder(Component.literal("270"), button -> {
            this.rotation = Rotation.COUNTERCLOCKWISE_90;
            this.updateRotationButton();
        }).bounds(this.width / 2 + 62, 185, 40, 20).build());

        this.inputTimeMultiplier = this.addTextBox(this.width / 2 - 152, 40, 300, Component.translatable("screen.temporaldisjunction.time_multiplier_only_label"), this.decimalFormat.format(this.timeMultiplier));
        this.inputPosX = this.addTextBox(this.width / 2 - 152, 80, 80, Component.translatable("structure_block.position.x"), Integer.toString(this.offset.getX()));
        this.inputPosY = this.addTextBox(this.width / 2 - 72, 80, 80, Component.translatable("structure_block.position.y"), Integer.toString(this.offset.getY()));
        this.inputPosZ = this.addTextBox(this.width / 2 + 8, 80, 80, Component.translatable("structure_block.position.z"), Integer.toString(this.offset.getZ()));
        this.inputSizeX = this.addTextBox(this.width / 2 - 152, 120, 80, Component.translatable("structure_block.size.x"), Integer.toString(this.size.getX()));
        this.inputSizeY = this.addTextBox(this.width / 2 - 72, 120, 80, Component.translatable("structure_block.size.y"), Integer.toString(this.size.getY()));
        this.inputSizeZ = this.addTextBox(this.width / 2 + 8, 120, 80, Component.translatable("structure_block.size.z"), Integer.toString(this.size.getZ()));

        this.updateRotationButton();
        this.setInitialFocus(this.inputTimeMultiplier);
    }

    private EditBox addTextBox(int x, int y, int width, Component label, String value) {
        EditBox editBox = new EditBox(this.font, x, y, width, 20, label);
        editBox.setMaxLength(50);
        editBox.setValue(value);
        return this.addRenderableWidget(editBox);
    }
}
