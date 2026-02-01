package com.infiniteplay.temporaldisjunction.mixin.client;

import com.infiniteplay.temporaldisjunction.*;
import com.infiniteplay.temporaldisjunction.packets.WriteMemoryC2SPacket;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {

    private static Map<String, ParticleEffect> particleClassNameMap = new HashMap<>();


    @Inject(at = @At(value = "RETURN"), method = "createParticle")
    private <T extends ParticleEffect> void onCreateParticle(T parameters, double x, double y, double z, double velocityX, double velocityY, double velocityZ, CallbackInfoReturnable<Particle> info) {
        Particle particle = info.getReturnValue();
        if (particle != null) {
            particleClassNameMap.put(particle.getClass().getName(), parameters);
        }
    }

    @Unique
    private Vec3d[] estimateParticleEnds(Vec3d startPos, Vec3d velocity, double gravityStrength, double velocityMultiplier, int maxAge, boolean ascending) {
        Vec3d pos = startPos;
        double vx = velocity.x;
        double vy = velocity.y;
        double vz = velocity.z;
        double lastY;

        for (int i = 0; i < maxAge; i++) {
            lastY = pos.y;

            vy -= 0.04 * gravityStrength;  // gravity
            pos = pos.add(vx, vy, vz);     // move
            if (ascending && pos.y == lastY) {
                vx *= 1.1;
                vz *= 1.1;
            }
            vx *= velocityMultiplier;
            vy *= velocityMultiplier;
            vz *= velocityMultiplier;
        }

        return new Vec3d[]{pos, new Vec3d(vx, vy, vz)};
    }


    @Inject(at = @At(value = "HEAD"), method = "addParticle(Lnet/minecraft/client/particle/Particle;)V")
    private void onAddParticle(Particle particle, CallbackInfo ci) {
        ParticleEffect particleEffect = particleClassNameMap.get(particle.getClass().getName());

        if (particleEffect != null) {
            Vec3d startPos = new Vec3d(((IParticle) particle).getX(), ((IParticle) particle).getY(), ((IParticle) particle).getZ());
            Vec3d velocityPerTick = new Vec3d(((IParticle) particle).getVelocityX(), ((IParticle) particle).getVelocityY(), ((IParticle) particle).getVelocityZ());
            Vec3d[] ends = estimateParticleEnds(startPos, velocityPerTick, ((IParticle) particle).getGravityStrength(), ((IParticle) particle).getVelocityMultiplier(), particle.getMaxAge(), ((IParticle) particle).isAscending());
            Vec3d endPos = ends[0];
            Vec3d endVelocity = ends[1];
            DisjunctionField region = TemporalDisjunctionUnitClient.getDisjunctionFieldOfClient(startPos);

            if ((region == null || !region.isRewind) && MinecraftClient.getInstance().player != null) {
                TemporalDisjunctionModClient.packetExecutor.submit(() -> {

                    ClientWorld worldInstance = MinecraftClient.getInstance().world;

                    if (worldInstance == null) {
                        return;
                    }

                    PacketByteBuf packet = PacketByteBufs.create();


                    packet.writeString("particles");
                    packet.writeUuid(MinecraftClient.getInstance().player.getUuid());
                    packet.writeString(worldInstance.getRegistryKey().getValue().toString());
                    packet.writeDouble(endPos.x);
                    packet.writeDouble(endPos.y);
                    packet.writeDouble(endPos.z);

                    packet.writeDouble(endPos.x);
                    packet.writeDouble(endPos.y);
                    packet.writeDouble(endPos.z);
                    packet.writeDouble(endVelocity.x);
                    packet.writeDouble(endVelocity.y);
                    packet.writeDouble(endVelocity.z);

                    NbtCompound nbt = new NbtCompound();
                    nbt.put("data", ParticleTypes.TYPE_CODEC, particleEffect);
                    packet.writeNbt(nbt);


                    ClientPlayNetworking.send(new WriteMemoryC2SPacket(packet));
                });
            }

        }

    }

    @WrapWithCondition(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/EmitterParticle;tick()V")
    )
    private boolean modifyEmitterParticleTick(EmitterParticle emitterParticle) {
        Vec3d particlePos = ((IEmitterParticle) emitterParticle).getEntity().getEntityPos();
        return TemporalDisjunctionUnitClient.shouldTickClient(TemporalDisjunctionMod.currentRenderK, particlePos);
    }


}
