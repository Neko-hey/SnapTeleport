package dev.nekohey.snapteleport.mixin;

import dev.nekohey.snapteleport.SnapTeleport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Unique
    private static final Logger snapteleport$LOGGER = LoggerFactory.getLogger("SnapTeleport");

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
        SnapTeleport.unpin(entity);
        this.snapteleport$pendingEntity = entity;
        this.snapteleport$pendingTarget = PositionMoveRotation.calculateAbsolute(
                PositionMoveRotation.of(entity), packet.change(), packet.relatives());
        snapteleport$LOGGER.info("teleport id={} from={} change={} relatives={} target={}", packet.id(),
                entity.position(), packet.change().position(), packet.relatives(), this.snapteleport$pendingTarget.position());
    }

    @Inject(method = "handleTeleportEntity", at = @At("TAIL"))
    private void snapteleport$applyTeleport(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
        this.snapteleport$flush();
    }

    @Inject(method = "handleEntityPositionSync", at = @At("HEAD"))
    private void snapteleport$captureSync(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        this.snapteleport$clear();
        Entity entity = this.snapteleport$find(packet.id());
        if (entity == null) {
            return;
        }
        SnapTeleport.unpin(entity);
        PositionMoveRotation target = SnapTeleport.extract(packet);
        snapteleport$LOGGER.info("sync id={} from={} target={} snap={}", packet.id(), entity.position(),
                target == null ? null : target.position(),
                target != null && SnapTeleport.exceedsRelativeMove(entity, target));
        if (target == null || !SnapTeleport.exceedsRelativeMove(entity, target)) {
            return;
        }
        this.snapteleport$pendingEntity = entity;
        this.snapteleport$pendingTarget = target;
    }

    @Inject(method = "handleEntityPositionSync", at = @At("TAIL"))
    private void snapteleport$applySync(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        this.snapteleport$flush();
    }

    @Inject(method = "handleMoveEntity", at = @At("HEAD"))
    private void snapteleport$unpinMove(ClientboundMoveEntityPacket packet, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null) {
            return;
        }
        Entity entity = packet.getEntity(minecraft.level);
        if (entity != null) {
            SnapTeleport.unpin(entity);
        }
    }

    @Unique
    private Entity snapteleport$find(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null) {
            return null;
        }
        Entity entity = minecraft.level.getEntity(id);
        if (entity == null || entity == minecraft.player || entity.getControllingPassenger() == minecraft.player) {
            return null;
        }
        return entity;
    }

    @Unique
    private void snapteleport$flush() {
        Entity entity = this.snapteleport$pendingEntity;
        PositionMoveRotation target = this.snapteleport$pendingTarget;
        this.snapteleport$clear();
        if (entity != null && target != null) {
            snapteleport$LOGGER.info("snap id={} before={} to={}", entity.getId(), entity.position(), target.position());
            SnapTeleport.snap(entity, target);
            SnapTeleport.pin(entity, target);
            snapteleport$LOGGER.info("snap id={} after={}", entity.getId(), entity.position());
        }
    }

    @Unique
    private void snapteleport$clear() {
        this.snapteleport$pendingEntity = null;
        this.snapteleport$pendingTarget = null;
    }
}
