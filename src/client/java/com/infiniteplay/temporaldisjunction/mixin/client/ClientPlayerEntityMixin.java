package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class ClientPlayerEntityMixin extends Player {

    @Shadow @Final protected Minecraft minecraft;

    private int lastSelectedSlot = 0;

    public ClientPlayerEntityMixin(Level world, GameProfile profile) {
        super(world, profile);
    }


    @Inject(at=@At(value="HEAD"), method="isShiftKeyDown", cancellable = true)
    private void onIsSneaking(CallbackInfoReturnable<Boolean> cir) {
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.position());

        if(region != null && region.isRewind) {
            cir.setReturnValue(this.getPose() == Pose.CROUCHING );
        }

    }
    @Inject(at=@At(value="HEAD"),method="openStructureBlock", cancellable = true)
    private void onOpenStructureBlockScreen(StructureBlockEntity blockBlockEntity, CallbackInfo info) {
        if(blockBlockEntity instanceof TemporalDisjunctionUnitBlockEntity &&
        Minecraft.getInstance().player != null) {
            this.minecraft.setScreen(new TemporalDisjunctionUnitScreen((TemporalDisjunctionUnitBlockEntity) blockBlockEntity,
                    Minecraft.getInstance().player));
            info.cancel();
        }
    }
    @Inject(at=@At(value="HEAD"),method="tick")
    private void onTick(CallbackInfo info) {


        try {
            if (lastSelectedSlot != getInventory().getSelectedSlot()) {

//        sendMessage(new LiteralText("selected slot! last selected slot = " + lastSelectedSlot + ", " + this.world.isClient),false);
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                Vec3 position = this.position();

                buf.writeUtf("slot");
                buf.writeUtf(this.level().dimension().identifier().toString());
                buf.writeInt(lastSelectedSlot);
                buf.writeUUID(this.getUUID());
                buf.writeDouble(position.x);
                buf.writeDouble(position.y);
                buf.writeDouble(position.z);

                ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));

                lastSelectedSlot = getInventory().getSelectedSlot();

            }

        }
        catch(Exception e) {
            e.printStackTrace();
        }


    }

    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
    private void onSendMovementPackets(CallbackInfo ci) {
        if (TemporalDisjunctionUnitClient.isPlayerImmune(this)) {
            return;
        }
        if (!TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, this.position())) {
            ci.cancel();
        }
    }




}
