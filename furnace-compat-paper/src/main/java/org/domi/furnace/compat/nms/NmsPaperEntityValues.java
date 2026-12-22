package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

/**
 * 서버 엔티티에 대응 값이 없는 Paper 엔티티 필드(2026-12-21). 값은 껍데기 엔티티의 자기 칸({@link Entity#furnacePaperValue})에 두고,
 * 서버가 아직 읽지 않는 값이라 서버 쪽에는 영향이 없다(서버 AbstractMinecart·Boat 의 blocksBuilding 도 아직 TODO 로 읽지 않는다).
 */
public final class NmsPaperEntityValues {
    private NmsPaperEntityValues() {}

    public static boolean entityBlocksBuilding(Entity self) {
        return Boolean.TRUE.equals(self.furnacePaperValue("blocksBuilding"));
    }

    public static void entityBlocksBuilding(Entity self, boolean value) {
        self.furnaceSetPaperValue("blocksBuilding", value);
    }

    public static Vec3 abstractMinecartTargetDeltaMovement(AbstractMinecart self) {
        return (Vec3) self.furnacePaperValue("AbstractMinecart#targetDeltaMovement");
    }

    public static void abstractMinecartTargetDeltaMovement(AbstractMinecart self, Vec3 value) {
        self.furnaceSetPaperValue("AbstractMinecart#targetDeltaMovement", value);
    }
}
