package dev.nekohey.snapteleport;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.lang.reflect.RecordComponent;

public final class SnapTeleport {
    private static final double RELATIVE_MOVE_LIMIT = 8.0;

    private static final int PIN_TICKS = 4;
    private static final List<Pin> PINS = new ArrayList<>();

    private static Method syncAccessor;
    private static boolean syncResolved;

    private SnapTeleport() {
    }

    private static final class Pin {
        private final Entity entity;
        private final PositionMoveRotation target;
        private int remaining = PIN_TICKS;

        private Pin(Entity entity, PositionMoveRotation target) {
            this.entity = entity;
            this.target = target;
        }
    }

    public static void pin(Entity entity, PositionMoveRotation target) {
        unpin(entity);
        PINS.add(new Pin(entity, target));
    }

    public static void unpin(Entity entity) {
        PINS.removeIf(pin -> pin.entity == entity);
    }

    public static void tickPins() {
        if (PINS.isEmpty()) {
            return;
        }
        Iterator<Pin> iterator = PINS.iterator();
        while (iterator.hasNext()) {
            Pin pin = iterator.next();
            if (pin.entity.isRemoved() || pin.remaining <= 0) {
                iterator.remove();
                continue;
            }
            snap(pin.entity, pin.target);
            pin.remaining--;
        }
    }

    public static boolean exceedsRelativeMove(Entity entity, PositionMoveRotation target) {
        return entity.position().distanceToSqr(target.position()) >= RELATIVE_MOVE_LIMIT * RELATIVE_MOVE_LIMIT;
    }

    public static PositionMoveRotation extract(Object packet) {
        if (!packet.getClass().isRecord()) {
            return null;
        }
        if (!syncResolved) {
            syncResolved = true;
            for (RecordComponent component : packet.getClass().getRecordComponents()) {
                if (component.getType() == PositionMoveRotation.class) {
                    syncAccessor = component.getAccessor();
                    break;
                }
            }
        }
        if (syncAccessor == null) {
            return null;
        }
        try {
            return (PositionMoveRotation) syncAccessor.invoke(packet);
        } catch (ReflectiveOperationException e) {
            return null;
        }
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
