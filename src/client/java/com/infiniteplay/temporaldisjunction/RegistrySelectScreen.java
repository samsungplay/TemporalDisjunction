package com.infiniteplay.temporaldisjunction;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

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
    private final List<Button> entryButtons = new ArrayList<>();
    private final List<Identifier> filtered = new ArrayList<>();
    private int scrollOffset;
    private EditBox filterField;

    public RegistrySelectScreen(Screen parent, List<Identifier> entries, Consumer<String> onSelect) {
        super(Component.translatable("screen.temporaldisjunction.registry_select"));
        this.parent = parent;
        this.allEntries = entries;
        this.onSelect = onSelect;
        this.filtered.addAll(entries);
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
    protected void init() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.done())
                .bounds(this.width / 2 - 4 - 150, 210, 150, 20)
                .build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.cancel())
                .bounds(this.width / 2 + 4, 210, 150, 20)
                .build());

        this.filterField = new EditBox(this.font, this.width / 2 - 150, 30, 300, 20, Component.empty());
        this.filterField.setMaxLength(256);
        this.filterField.setResponder(this::updateFilter);
        this.addRenderableWidget(this.filterField);

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            Button button = this.addRenderableWidget(Button.builder(Component.empty(), btn -> {
                Identifier selected = Identifier.tryParse(btn.getMessage().getString());
                if (selected != null) {
                    this.onSelect.accept(selected.toString());
                }
                this.minecraft.setScreen(this.parent);
            }).bounds(0, 0, 300, 20).build());
            this.entryButtons.add(button);
        }

        this.updateButtons();
        this.setInitialFocus(this.filterField);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float delta) {
        extractor.centeredText(this.font, this.title, this.width / 2, 10, -1);
        super.extractRenderState(extractor, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double amount) {
        int maxScroll = Math.max(0, this.filtered.size() - VISIBLE_ROWS);
        if (amount > 0) {
            this.scrollOffset = Math.max(0, this.scrollOffset - 1);
        } else if (amount < 0) {
            this.scrollOffset = Math.min(maxScroll, this.scrollOffset + 1);
        }
        this.updateButtons();
        return true;
    }

    private void updateFilter(String text) {
        this.filtered.clear();
        if (text == null || text.isBlank()) {
            this.filtered.addAll(this.allEntries);
        } else {
            String needle = text.toLowerCase();
            for (Identifier id : this.allEntries) {
                if (id.toString().toLowerCase().contains(needle)) {
                    this.filtered.add(id);
                }
            }
        }
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, this.filtered.size() - VISIBLE_ROWS));
        this.updateButtons();
    }

    private void updateButtons() {
        int baseY = 60;
        for (int i = 0; i < this.entryButtons.size(); i++) {
            Button button = this.entryButtons.get(i);
            int index = this.scrollOffset + i;
            if (index >= 0 && index < this.filtered.size()) {
                Identifier id = this.filtered.get(index);
                button.setMessage(Component.literal(id.toString()));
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
        this.minecraft.setScreen(this.parent);
    }

    private void cancel() {
        this.minecraft.setScreen(this.parent);
    }
}
