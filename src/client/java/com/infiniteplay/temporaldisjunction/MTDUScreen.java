package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.MTDUSyncC2SPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Environment(EnvType.CLIENT)
public class MTDUScreen extends Screen {

    BlockMirror mirror;
    BlockRotation rotation;
    boolean showBoundingBox;
    CyclingButtonWidget<BlockMirror> buttonMirror;
    CyclingButtonWidget<Boolean> buttonShowBoundingBox;
    ButtonWidget buttonRotate0,  buttonRotate90, buttonRotate180,  buttonRotate270;
    TextFieldWidget inputTimeMultiplier, inputPosX, inputPosY, inputPosZ, inputSizeX, inputSizeY, inputSizeZ, inputIntegrity;
    DecimalFormat decimalFormat;
    float minTimeMultiplier, maxTimeMultiplier, timeMultiplier, maxFieldSize;
    BlockPos offset;
    BlockPos size;
    int slot;
    ItemStack stack;

    public MTDUScreen(int slot, float minTimeMultiplier, float maxTimeMultiplier, float timeMultiplier,
                      float maxFieldSize, BlockMirror mirror, BlockRotation rotation, boolean showBoundingBox,
                      BlockPos size, BlockPos offset, ItemStack stack) {
        super(Text.translatable("screen.temporaldisjunction.mtdu"));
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
    public boolean keyPressed(KeyInput input) {
        if (super.keyPressed(input)) {
            return true;
        } else if (input.getKeycode() != 257 && input.getKeycode() != 335) {
            return false;
        } else {
            this.done();
            return true;
        }
    }


    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, this.title, this.width/2,10,-1);
        context.drawTextWithShadow(textRenderer, Text.translatable("screen.temporaldisjunction.time_multiplier_label", minTimeMultiplier, maxTimeMultiplier), this.width/2 - 153, 30, -1);
        this.inputTimeMultiplier.setEditable(true);
        this.inputTimeMultiplier.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, Text.translatable("screen.temporaldisjunction.position_label"), this.width/ 2-153, 70, -1);
        this.inputPosX.render(context, mouseX, mouseY, delta);
        this.inputPosY.render(context, mouseX, mouseY, delta);
        this.inputPosZ.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, Text.translatable("screen.temporaldisjunction.size_label", maxFieldSize), this.width / 2 - 153, 110, -1);
        this.inputSizeX.render(context, mouseX, mouseY, delta);
        this.inputSizeY.render(context, mouseX, mouseY, delta);
        this.inputSizeZ.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow( this.textRenderer, Text.translatable("screen.temporaldisjunction.bb_label"), this.width / 2 + 154 - this.textRenderer.getWidth(Text.translatable("screen.temporaldisjunction.bb_label")), 70, -1);
        super.render(context, mouseX, mouseY, delta);

    }

    @Override
    public void resize(int width, int height) {
        String string = this.inputTimeMultiplier.getText();
        String string2 = this.inputPosX.getText();
        String string3 = this.inputPosY.getText();
        String string4 = this.inputPosZ.getText();
        String string5 = this.inputSizeX.getText();
        String string6 = this.inputSizeY.getText();
        String string7 = this.inputSizeZ.getText();
        String string8 = this.inputIntegrity.getText();

        this.init(width,height);
        this.inputTimeMultiplier.setText(string);
        this.inputPosX.setText(string2);
        this.inputPosY.setText(string3);
        this.inputPosZ.setText(string4);
        this.inputSizeX.setText(string5);
        this.inputSizeY.setText(string6);
        this.inputSizeZ.setText(string7);
        this.inputIntegrity.setText(string8);

    }


    private boolean updateMTDU() {
        PacketByteBuf buf = PacketByteBufs.create();
        BlockPos offset = new BlockPos(this.parseInt(this.inputPosX.getText()), this.parseInt(this.inputPosY.getText()), this.parseInt(this.inputPosZ.getText()));
        BlockPos size = new BlockPos(this.parseInt(this.inputSizeX.getText()), this.parseInt(this.inputSizeY.getText()), this.parseInt(this.inputSizeZ.getText()));
        float timeMultiplier = parseFloat(this.inputTimeMultiplier.getText());

        stack.set(ModComponents.OFFSET, ModUtils.toString(offset));
        stack.set(ModComponents.SIZE, ModUtils.toString(size));
        stack.set(ModComponents.TIME_MULTIPLIER, timeMultiplier);
        stack.set(ModComponents.MIRROR, mirror.name());
        stack.set(ModComponents.ROTATION, rotation.name());
        stack.set(ModComponents.SHOW_BOUNDING_BOX, showBoundingBox);

        buf.writeInt(slot);
        buf.writeBlockPos(offset);
        buf.writeBlockPos(size);
        buf.writeFloat(timeMultiplier);
        buf.writeEnumConstant(mirror);
        buf.writeEnumConstant(rotation);
        buf.writeBoolean(showBoundingBox);

        ClientPlayNetworking.send(new MTDUSyncC2SPacket(buf));

        return true;
    }

    private long parseLong(String string) {
        try {
            return Long.valueOf(string);
        } catch (NumberFormatException var3) {
            return 0L;
        }
    }

    private float parseFloat(String string) {
        try {
            return Float.valueOf(string);
        } catch (NumberFormatException var3) {
            return 1.0F;
        }
    }

    private int parseInt(String string) {
        try {
            return Integer.parseInt(string);
        } catch (NumberFormatException var3) {
            return 0;
        }
    }

    private void persistInputs() {
        this.timeMultiplier = parseFloat(this.inputTimeMultiplier.getText());
        this.offset = new BlockPos(
                this.parseInt(this.inputPosX.getText()),
                this.parseInt(this.inputPosY.getText()),
                this.parseInt(this.inputPosZ.getText())
        );
        this.size = new BlockPos(
                this.parseInt(this.inputSizeX.getText()),
                this.parseInt(this.inputSizeY.getText()),
                this.parseInt(this.inputSizeZ.getText())
        );
    }


    private void done() {
        if(this.updateMTDU())
            this.client.setScreen(null);
    }

    private void cancel() {
        this.client.setScreen(null);
    }


    private void updateRotationButton() {
        this.buttonRotate0.active = true;
        this.buttonRotate90.active = true;
        this.buttonRotate180.active = true;
        this.buttonRotate270.active = true;
        switch(this.rotation) {
            case NONE:
                this.buttonRotate0.active = false;
                break;
            case CLOCKWISE_180:
                this.buttonRotate180.active = false;
                break;
            case COUNTERCLOCKWISE_90:
                this.buttonRotate270.active = false;
                break;
            case CLOCKWISE_90:
                this.buttonRotate90.active = false;
        }
    }

    private void updateTimeMultiplier() {
        this.inputTimeMultiplier.setText("" + this.timeMultiplier);
    }

    @Override
    protected void init() {


        this.addDrawableChild(
                ButtonWidget.builder(ScreenTexts.DONE, (button) -> {
                    this.done();
                }).dimensions(this.width / 2 - 4 - 150, 210, 150, 20).build()
        );

        this.addDrawableChild(
                ButtonWidget.builder(ScreenTexts.CANCEL, (button) -> {
                    this.cancel();
                }).dimensions(this.width / 2 + 4, 210, 150, 20).build()
        );



        this.buttonMirror = this.addDrawableChild(
                CyclingButtonWidget.builder(BlockMirror::getName, this.mirror)
                        .values(BlockMirror.values())
                        .omitKeyText()
                        .build(this.width / 2 - 20, 185, 40, 20,
                                Text.translatable("screen.temporaldisjunction.mirror_label"),
                                (cyclingButtonWidget, blockMirror) -> this.mirror = blockMirror)
        );

        this.buttonShowBoundingBox = (CyclingButtonWidget)this.addDrawableChild(CyclingButtonWidget.onOffBuilder(showBoundingBox).omitKeyText().build(this.width / 2 + 4 + 100, 80, 50, 20, Text.translatable("screen.temporaldisjunction.bb_label"), (cyclingButtonWidget, boolean_) -> {
            showBoundingBox = boolean_;
        }));

        buttonRotate0 = this.addDrawableChild(
                ButtonWidget.builder(Text.literal("0"), (button) -> {
                    this.rotation = BlockRotation.NONE;
                    this.updateRotationButton();
                }).dimensions(this.width / 2 - 1 - 40 - 1 - 40 - 20, 185, 40, 20).build()
        );

        buttonRotate90 = this.addDrawableChild(
                ButtonWidget.builder(Text.literal("90"), (button) -> {
                    this.rotation = BlockRotation.CLOCKWISE_90;
                    this.updateRotationButton();
                }).dimensions(this.width / 2 - 1 - 40 - 20, 185, 40, 20).build()
        );

        buttonRotate180 = this.addDrawableChild(
                ButtonWidget.builder(Text.literal("180"), (button) -> {
                    this.rotation = BlockRotation.CLOCKWISE_180;
                    this.updateRotationButton();
                }).dimensions(this.width / 2 + 1 + 20, 185, 40, 20).build()
        );

        buttonRotate270 = this.addDrawableChild(
                ButtonWidget.builder(Text.literal("270"), (button) -> {
                    this.rotation = BlockRotation.COUNTERCLOCKWISE_90;
                    this.updateRotationButton();
                }).dimensions(this.width / 2 + 1 + 40 + 1 + 20, 185, 40, 20).build()
        );

        this.inputTimeMultiplier = new TextFieldWidget(this.textRenderer, this.width / 2 - 152, 40, 300, 20, Text.translatable("screen.temporaldisjunction.time_multiplier_only_label")) {};

        this.inputTimeMultiplier.setMaxLength(50);
        this.addSelectableChild(this.inputTimeMultiplier);


        this.inputPosX = new TextFieldWidget(this.textRenderer, this.width / 2 - 152, 80, 80, 20, Text.translatable("structure_block.position.x"));
        this.inputPosX.setMaxLength(15);
        this.inputPosX.setText(Integer.toString(offset.getX()));
        this.addSelectableChild(this.inputPosX);
        this.inputPosY = new TextFieldWidget(this.textRenderer, this.width / 2 - 72, 80, 80, 20, Text.translatable("structure_block.position.y"));
        this.inputPosY.setMaxLength(15);
        this.inputPosY.setText(Integer.toString(offset.getY()));
        this.addSelectableChild(this.inputPosY);
        this.inputPosZ = new TextFieldWidget(this.textRenderer, this.width / 2 + 8, 80, 80, 20, Text.translatable("structure_block.position.z"));
        this.inputPosZ.setMaxLength(15);
        this.inputPosZ.setText(Integer.toString(offset.getZ()));
        this.addSelectableChild(this.inputPosZ);

        Vec3i vec3i = this.size;
        this.inputSizeX = new TextFieldWidget(this.textRenderer, this.width / 2 - 152, 120, 80, 20, Text.translatable("structure_block.size.x"));
        this.inputSizeX.setMaxLength(15);
        this.inputSizeX.setText(Integer.toString(vec3i.getX()));
        this.addSelectableChild(this.inputSizeX);
        this.inputSizeY = new TextFieldWidget(this.textRenderer, this.width / 2 - 72, 120, 80, 20, Text.translatable("structure_block.size.y"));
        this.inputSizeY.setMaxLength(15);
        this.inputSizeY.setText(Integer.toString(vec3i.getY()));
        this.addSelectableChild(this.inputSizeY);
        this.inputSizeZ = new TextFieldWidget(this.textRenderer, this.width / 2 + 8, 120, 80, 20, Text.translatable("structure_block.size.z"));
        this.inputSizeZ.setMaxLength(15);
        this.inputSizeZ.setText(Integer.toString(vec3i.getZ()));
        this.addSelectableChild(this.inputSizeZ);
        this.inputIntegrity = new TextFieldWidget(this.textRenderer, this.width / 2 - 152, 120, 80, 20, Text.translatable("structure_block.integrity.integrity"));
        this.inputIntegrity.setMaxLength(15);
        this.inputIntegrity.setText(this.decimalFormat.format((double)1.0D));
        this.addSelectableChild(this.inputIntegrity);
        this.updateRotationButton();
        this.updateTimeMultiplier();
        this.setInitialFocus(this.inputTimeMultiplier);

    }
}
