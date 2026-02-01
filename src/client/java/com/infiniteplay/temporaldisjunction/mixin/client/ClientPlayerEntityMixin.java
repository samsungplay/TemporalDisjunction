package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin extends PlayerEntity {

    @Shadow @Final protected MinecraftClient client;

    @Shadow public abstract void sendMessage(Text message, boolean overlay);

    @Shadow public abstract boolean isInSneakingPose();

    @Shadow public Input input;
    private int lastSelectedSlot = 0;

    public ClientPlayerEntityMixin(World world, GameProfile profile) {
        super(world, profile);
    }


    @Inject(at=@At(value="HEAD"), method="isSneaking", cancellable = true)
    private void onIsSneaking(CallbackInfoReturnable<Boolean> cir) {
        DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(this.getEntityPos());

        if(region != null && region.isRewind) {
            cir.setReturnValue(this.getPose() == EntityPose.CROUCHING );
        }

    }
    @Inject(at=@At(value="HEAD"),method="openStructureBlockScreen", cancellable = true)
    private void onOpenStructureBlockScreen(StructureBlockBlockEntity blockBlockEntity, CallbackInfo info) {
        if(blockBlockEntity instanceof TemporalDisjunctionUnitBlockEntity &&
        MinecraftClient.getInstance().player != null) {
            this.client.setScreen(new TemporalDisjunctionUnitScreen((TemporalDisjunctionUnitBlockEntity) blockBlockEntity,
                    MinecraftClient.getInstance().player));
            info.cancel();
        }
    }
    @Inject(at=@At(value="HEAD"),method="tick")
    private void onTick(CallbackInfo info) {


        try {
            if (lastSelectedSlot != getInventory().getSelectedSlot()) {

//        sendMessage(new LiteralText("selected slot! last selected slot = " + lastSelectedSlot + ", " + this.world.isClient),false);
                PacketByteBuf buf = PacketByteBufs.create();

                buf.writeString("slot");
                buf.writeString(this.getEntityWorld().getRegistryKey().getValue().toString());
                buf.writeInt(lastSelectedSlot);
                buf.writeUuid(this.getUuid());
                buf.writeDouble(this.getEntityPos().x);
                buf.writeDouble(this.getEntityPos().y);
                buf.writeDouble(this.getEntityPos().z);

                ClientPlayNetworking.send(new WriteMemoryC2SPacket(buf));

                lastSelectedSlot = getInventory().getSelectedSlot();

            }

        }
        catch(Exception e) {
            e.printStackTrace();
        }


    }

    @Inject(method = "sendMovementPackets", at = @At("HEAD"), cancellable = true)
    private void onSendMovementPackets(CallbackInfo ci) {
        if (TemporalDisjunctionUnitClient.isPlayerImmune(this)) {
            return;
        }
        if (!TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, this.getEntityPos())) {
            ci.cancel();
        }
    }




}
