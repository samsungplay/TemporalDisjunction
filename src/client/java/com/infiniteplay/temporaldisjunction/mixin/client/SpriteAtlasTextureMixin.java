package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(TextureAtlas.class)
public abstract class SpriteAtlasTextureMixin {
    @Shadow
    private List<TextureAtlasSprite> sprites;

    Map<Integer, Boolean> frameRewindMap = new HashMap<>();


    @Unique
    private <T> List<T> rewindImmutableList(List<T> list) {

        ArrayList<T> mutable = new ArrayList<>(list);

        Collections.reverse(mutable);


        return mutable;


    }

    @Unique
    private void forwardAnimatedSprites() {

        for (TextureAtlasSprite sprite : sprites) {

            SpriteContents spriteContents = sprite.contents();

            Object animation = ((ISpriteContents) spriteContents).getAnimation();
            if (animation == null) {
                continue;
            }

            List<?> frames = ((ISpriteContentsAnimation) animation).getFrames();


            if (frameRewindMap.getOrDefault(sprite.hashCode(), false)) {
                ((ISpriteContentsAnimation) animation).setFrames(rewindImmutableList(frames));
                frameRewindMap.put(sprite.hashCode(), false);
            }


        }

    }


    @Unique
    private void rewindAnimatedSprites() {


        for (TextureAtlasSprite sprite : sprites) {

            SpriteContents spriteContents = sprite.contents();

            Object animation = ((ISpriteContents) spriteContents).getAnimation();
            if (animation == null) {
                continue;
            }

            List<?> frames = ((ISpriteContentsAnimation) animation).getFrames();


            if (!frameRewindMap.getOrDefault(sprite.hashCode(), false)) {

                ((ISpriteContentsAnimation) animation).setFrames(rewindImmutableList(frames));

                frameRewindMap.put(sprite.hashCode(), true);
            }


        }

    }


    @Inject(at = @At(value = "TAIL"), method = "cycleAnimationFrames")
    private void onTickAnimatedSprites(CallbackInfo info) {
//        TemporalDisjunctionMod.LOGGER.info(this.animatedSprites.size());

        if (!this.sprites.isEmpty() && Minecraft.getInstance().player != null) {


            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(Minecraft.getInstance().player.position());
            if (region != null && region.isRewind) {
                rewindAnimatedSprites();
            } else {
                forwardAnimatedSprites();
            }

        }


    }
}
