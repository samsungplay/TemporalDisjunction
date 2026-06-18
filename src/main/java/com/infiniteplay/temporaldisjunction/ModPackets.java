package com.infiniteplay.temporaldisjunction;

import com.infiniteplay.temporaldisjunction.packets.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class ModPackets {

    public static void initialize() {
        PayloadTypeRegistry.serverboundPlay().register(WriteMemoryC2SPacket.ID, WriteMemoryC2SPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MTDUSyncC2SPacket.ID, MTDUSyncC2SPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerCloseScreenS2CPacket.ID, PlayerCloseScreenS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SlotS2CPacket.ID, SlotS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionUpdateS2CPacket.ID, RegionUpdateS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionClockS2CPacket.ID, RegionClockS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionUpdateQuickS2CPacket.ID, RegionUpdateQuickS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionEnqueueS2CPacket.ID, RegionEnqueueS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RewindOneShotSoundS2CPacket.ID, RewindOneShotSoundS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RewindLevelEventS2CPacket.ID, RewindLevelEventS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RewindSoundSessionStartS2CPacket.ID, RewindSoundSessionStartS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RewindSoundSessionStopS2CPacket.ID, RewindSoundSessionStopS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RewindSoundSessionSeekS2CPacket.ID, RewindSoundSessionSeekS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionDequeueS2CPacket.ID, RegionDequeueS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerOpenClientScreenS2CPacket.ID, PlayerOpenClientScreenS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RegionClearS2CPacket.ID, RegionClearS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerHandSwingS2CPacket.ID, PlayerHandSwingS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CreativeInventorySelectTabS2CPacket.ID, CreativeInventorySelectTabS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlobalTimeConfigS2CPacket.ID, GlobalTimeConfigS2CPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TDUBlockEntitySyncS2CPacket.ID, TDUBlockEntitySyncS2CPacket.CODEC);
    }
}
