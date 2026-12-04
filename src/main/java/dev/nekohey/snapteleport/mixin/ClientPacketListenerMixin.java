package dev.nekohey.snapteleport.mixin;

import dev.nekohey.snapteleport.SnapTeleport;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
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

    @Inject(method = "handleRemoveEntities", at = @At("HEAD"))
    private void snapteleport$armPearlOwners(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null) {
            return;
        }
        IntList ids = SnapTeleport.removedIds(packet);
        if (ids == null) {
            return;
        }
        for (int id : ids) {
            Entity removed = minecraft.level.getEntity(id);
            if (removed != null && EntityType.getKey(removed.getType()).getPath().equals("ender_pearl")
                    && removed instanceof Projectile projectile
                    && projectile.getOwner() instanceof Player owner
                    && owner != minecraft.player) {
                SnapTeleport.arm(owner, minecraft.level.getGameTime());
            }
        }
    }

    @Inject(method = "handleEntityPositionSync", at = @At("HEAD"))
    private void snapteleport$captureSync(ClientboundEntityPositionSyncPacket packet, CallbackInfo ci) {
        this.snapteleport$clear();
        Entity entity = this.snapteleport$find(packet.id());
        if (entity == null) {
            return;
        }
        SnapTeleport.unpin(entity);
        if (!SnapTeleport.consumeArm(entity, Minecraft.getInstance().level.getGameTime())) {
            return;
        }
        PositionMoveRotation target = SnapTeleport.extract(packet);
        if (target == null) {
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
    private void snapteleport$captureMove(ClientboundMoveEntityPacket packet, CallbackInfo ci) {
        this.snapteleport$clear();
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || minecraft.level == null) {
            return;
        }
        Entity entity = packet.getEntity(minecraft.level);
        if (entity == null || entity == minecraft.player || entity.getControllingPassenger() == minecraft.player) {
            return;
        }
        SnapTeleport.unpin(entity);
        if (!packet.hasPosition() || !SnapTeleport.consumeArm(entity, minecraft.level.getGameTime())) {
            return;
        }
        long[] delta = SnapTeleport.moveDelta(packet);
        if (delta == null) {
            return;
        }
        Vec3 position = entity.getPositionCodec().decode(delta[0], delta[1], delta[2]);
        this.snapteleport$pendingEntity = entity;
        this.snapteleport$pendingTarget = new PositionMoveRotation(position, Vec3.ZERO, Float.NaN, Float.NaN);
    }

    @Inject(method = "handleMoveEntity", at = @At("TAIL"))
    private void snapteleport$applyMove(ClientboundMoveEntityPacket packet, CallbackInfo ci) {
        this.snapteleport$flush();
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
            SnapTeleport.snap(entity, target);
            SnapTeleport.pin(entity, target);
        }
    }

    @Unique
    private void snapteleport$clear() {
        this.snapteleport$pendingEntity = null;
        this.snapteleport$pendingTarget = null;
    }
}
