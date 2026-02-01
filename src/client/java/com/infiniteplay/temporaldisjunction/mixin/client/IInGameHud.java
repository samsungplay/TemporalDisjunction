package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(InGameHud.class)
public interface IInGameHud {
    @Accessor("title")
    Text getTitle();

    @Accessor("subtitle")
    Text getSubTitle();

    @Accessor
    int getTitleFadeInTicks();
    @Accessor
    int getTitleFadeOutTicks();
    @Accessor
    int getTitleRemainTicks();

}
