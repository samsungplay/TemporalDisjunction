package com.infiniteplay.temporaldisjunction;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public class RegistrySelectScreen extends Screen {
    private static final int ROW_HEIGHT = 20;
    private static final int VISIBLE_ROWS = 8;

    private final Screen parent;
    private final List<Identifier> allEntries;
    private final Consumer<String> onSelect;
    private final List<ButtonWidget> entryButtons = new ArrayList<>();
    private final List<Identifier> filtered = new ArrayList<>();
    private int scrollOffset = 0;
    private TextFieldWidget filterField;

    public RegistrySelectScreen(Screen parent, List<Identifier> entries, Consumer<String> onSelect) {
        super(Text.translatable("screen.temporaldisjunction.registry_select"));
        this.parent = parent;
        this.allEntries = entries;
        this.onSelect = onSelect;
        this.filtered.addAll(entries);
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
    protected void init() {
        this.addDrawableChild(
                ButtonWidget.builder(ScreenTexts.DONE, (button) -> this.done())
                        .dimensions(this.width / 2 - 4 - 150, 210, 150, 20)
                        .build()
        );
        this.addDrawableChild(
                ButtonWidget.builder(ScreenTexts.CANCEL, (button) -> this.cancel())
                        .dimensions(this.width / 2 + 4, 210, 150, 20)
                        .build()
        );

        this.filterField = new TextFieldWidget(this.textRenderer, this.width / 2 - 150, 30, 300, 20, Text.empty());
        this.filterField.setMaxLength(256);
        this.filterField.setChangedListener((text) -> updateFilter(text));
        this.addDrawableChild(this.filterField);

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            ButtonWidget button = this.addDrawableChild(
                    ButtonWidget.builder(Text.literal(""), (btn) -> {
                        Identifier selected = Identifier.tryParse(btn.getMessage().getString());
                        if (selected != null) {
                            onSelect.accept(selected.toString());
                        }
                        this.client.setScreen(parent);
                    }).dimensions(0, 0, 300, 20).build()
            );
            entryButtons.add(button);
        }

        updateButtons();
        this.setInitialFocus(filterField);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, this.title, this.width / 2, 10, -1);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double amount) {
        int maxScroll = Math.max(0, filtered.size() - VISIBLE_ROWS);
        if (amount > 0) {
            scrollOffset = Math.max(0, scrollOffset - 1);
        } else if (amount < 0) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 1);
        }
        updateButtons();
        return true;
    }


    private void updateFilter(String text) {
        filtered.clear();
        if (text == null || text.isBlank()) {
            filtered.addAll(allEntries);
        } else {
            String needle = text.toLowerCase();
            for (Identifier id : allEntries) {
                if (id.toString().toLowerCase().contains(needle)) {
                    filtered.add(id);
                }
            }
        }
        scrollOffset = MathHelper.clamp(scrollOffset, 0, Math.max(0, filtered.size() - VISIBLE_ROWS));
        updateButtons();
    }

    private void updateButtons() {
        int baseY = 60;
        for (int i = 0; i < entryButtons.size(); i++) {
            ButtonWidget button = entryButtons.get(i);
            int index = scrollOffset + i;
            if (index >= 0 && index < filtered.size()) {
                Identifier id = filtered.get(index);
                button.setMessage(Text.literal(id.toString()));
                button.setX(this.width / 2 - 150);
                button.setY(baseY + i * ROW_HEIGHT);
                button.visible = true;
                button.active = true;
            } else {
                button.visible = false;
                button.active = false;
            }
        }
    }

    private void done() {
        this.client.setScreen(parent);
    }

    private void cancel() {
        this.client.setScreen(parent);
    }
}
