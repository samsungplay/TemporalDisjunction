package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.lwjgl.opengl.GL;

public class ModPackets {

    public static void initialize() {
        PayloadTypeRegistry.playC2S().register(WriteMemoryC2SPacket.ID, WriteMemoryC2SPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(MTDUSyncC2SPacket.ID, MTDUSyncC2SPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayerCloseScreenS2CPacket.ID, PlayerCloseScreenS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SlotS2CPacket.ID, SlotS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionUpdateS2CPacket.ID, RegionUpdateS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionUpdateQuickS2CPacket.ID, RegionUpdateQuickS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionEnqueueS2CPacket.ID, RegionEnqueueS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SoundS2CPacket.ID, SoundS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionDequeueS2CPacket.ID, RegionDequeueS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(ParticleS2CPacket.ID, ParticleS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayerOpenClientScreenS2CPacket.ID, PlayerOpenClientScreenS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionClearS2CPacket.ID, RegionClearS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayerHandSwingS2CPacket.ID, PlayerHandSwingS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(CreativeInventorySelectTabS2CPacket.ID, CreativeInventorySelectTabS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(GlobalTimeConfigS2CPacket.ID, GlobalTimeConfigS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(TDUBlockEntitySyncS2CPacket.ID, TDUBlockEntitySyncS2CPacket.CODEC);
    }
}
