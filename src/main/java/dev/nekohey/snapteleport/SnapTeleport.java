package dev.nekohey.snapteleport;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;

public final class SnapTeleport {
    private SnapTeleport() {
    }

    public static void snap(Entity entity, PositionMoveRotation target) {
        Vec3 pos = target.position();
        float yRot = target.yRot();
        float xRot = target.xRot();

        entity.setPos(pos.x, pos.y, pos.z);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.xo = pos.x;
        entity.yo = pos.y;
        entity.zo = pos.z;
        entity.xOld = pos.x;
        entity.yOld = pos.y;
        entity.zOld = pos.z;

        entity.setYRot(yRot);
        entity.setXRot(xRot);
        entity.yRotO = yRot;
        entity.xRotO = xRot;
    }
}
