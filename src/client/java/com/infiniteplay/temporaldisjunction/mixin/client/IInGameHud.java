package com.infiniteplay.temporaldisjunction.mixin.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Gui.class)
public interface IInGameHud {
    @Accessor("title")
    Component getTitle();

    @Accessor("subtitle")
    Component getSubTitle();

    @Accessor("titleFadeInTime")
    int getTitleFadeInTicks();

    @Accessor("titleFadeOutTime")
    int getTitleFadeOutTicks();

    @Accessor("titleStayTime")
    int getTitleRemainTicks();

}
