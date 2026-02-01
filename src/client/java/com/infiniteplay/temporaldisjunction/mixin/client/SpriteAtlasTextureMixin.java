package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.DisjunctionField;
import com.infiniteplay.temporaldisjunction.TemporalDisjunctionUnitClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.util.Identifier;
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

@Mixin(SpriteAtlasTexture.class)
public abstract class SpriteAtlasTextureMixin {
    @Shadow
    private List<SpriteContents.Animator> animators;
    @Shadow
    private Map<Identifier, Sprite> sprites;

    Map<Integer, Boolean> frameRewindMap = new HashMap<>();


    @Unique
    private <T> List<T> rewindImmutableList(List<T> list) {

        ArrayList<T> mutable = new ArrayList<>(list);

        Collections.reverse(mutable);


        return mutable;


    }

    @Unique
    private void forwardAnimatedSprites() {

        for (Sprite sprite : sprites.values()) {

            SpriteContents spriteContents = sprite.getContents();

            SpriteContents.Animation animation = ((ISpriteContents) spriteContents).getAnimation();
            if (animation == null) {
                continue;
            }

            List<SpriteContents.AnimationFrame> frames = ((ISpriteContentsAnimation) animation).getFrames();


            if (frameRewindMap.getOrDefault(sprite.hashCode(), false)) {
                ((ISpriteContentsAnimation) animation).setFrames(rewindImmutableList(frames));
                frameRewindMap.put(sprite.hashCode(), false);
            }


        }

    }


    @Unique
    private void rewindAnimatedSprites() {


        for (Sprite sprite : sprites.values()) {

            SpriteContents spriteContents = sprite.getContents();

            SpriteContents.Animation animation = ((ISpriteContents) spriteContents).getAnimation();
            if (animation == null) {
                continue;
            }

            List<SpriteContents.AnimationFrame> frames = ((ISpriteContentsAnimation) animation).getFrames();


            if (!frameRewindMap.getOrDefault(sprite.hashCode(), false)) {

                ((ISpriteContentsAnimation) animation).setFrames(rewindImmutableList(frames));

                frameRewindMap.put(sprite.hashCode(), true);
            }


        }

    }


    @Inject(at = @At(value = "TAIL"), method = "tickAnimatedSprites")
    private void onTickAnimatedSprites(CallbackInfo info) {
//        TemporalDisjunctionMod.LOGGER.info(this.animatedSprites.size());

        if (!this.animators.isEmpty() && MinecraftClient.getInstance().player != null) {


            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(MinecraftClient.getInstance().player.getEntityPos());
            if (region != null && region.isRewind) {
                rewindAnimatedSprites();
            } else {
                forwardAnimatedSprites();
            }

        }


    }
}
