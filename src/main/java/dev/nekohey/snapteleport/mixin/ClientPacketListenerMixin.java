package dev.nekohey.snapteleport.mixin;

import dev.nekohey.snapteleport.SnapTeleport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Unique
    private Entity snapteleport$pendingEntity;

    @Unique
    private PositionMoveRotation snapteleport$pendingTarget;

    @Inject(method = "handleTeleportEntity", at = @At("HEAD"))
    private void snapteleport$captureTeleport(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
        this.snapteleport$clear();
        Entity entity = this.snapteleport$find(packet.id());
        if (entity == null) {
            return;
        }
        this.snapteleport$pendingEntity = entity;
        this.snapteleport$pendingTarget = PositionMoveRotation.calculateAbsolute(
                PositionMoveRotation.of(entity), packet.change(), packet.relatives());
    }

    @Inject(method = "handleTeleportEntity", at = @At("TAIL"))
    private void snapteleport$applyTeleport(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
        this.snapteleport$flush();
    }

    @Inject(method = "handleEntityPositionSync", at = @At("HEAD"))
    private void snapteleport$captureSync(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        this.snapteleport$clear();
        Entity entity = this.snapteleport$find(packet.id());
        if (entity == null) return;
        this.snapteleport$pendingEntity = entity;
        this.snapteleport$pendingTarget = packet.values();
    }

    @Inject(method = "handleEntityPositionSync", at = @At("TAIL"))
    private void snapteleport$applySync(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        this.snapteleport$flush();
    }

    @Unique
    private Entity snapteleport$find(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null) {
            return null;
        }
        Entity entity = minecraft.level.getEntity(id);
        if (entity == null) return null;
        if (entity == minecraft.player || entity.getControllingPassenger() == minecraft.player) return null;
        return entity;
    }

    @Unique
    private void snapteleport$flush() {
        Entity entity = this.snapteleport$pendingEntity;
        PositionMoveRotation target = this.snapteleport$pendingTarget;
        this.snapteleport$clear();
        if (entity != null && target != null) {
            SnapTeleport.snap(entity, target);
        }
    }

    @Unique
    private void snapteleport$clear() {
        this.snapteleport$pendingEntity = null;
        this.snapteleport$pendingTarget = null;
    }
}
