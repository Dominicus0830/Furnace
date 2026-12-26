package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;

/**
 * 필드 리다이렉트 대상(entity.spec): 엔티티(플레이어 포함)가 머무는 포털의 상태 — {@code isInsidePortal}·{@code portalTime}·{@code portalEntrancePos}. 서버는 셋을
 * PortalProcessor 하나로 들고 있다({@code EntityEdit.OnPortal}). 처리기가 없으면 거짓·0·null 이고, 그때 값을 쓰면 지옥문 처리기를 새로 둔다(이 세 필드를
 * 보는 것은 바닐라에서도 지옥문뿐이다 — 엔드 포털은 기다리지 않는다). 바닐라처럼 머문 시간이 0 이 되어도 들어온 칸은 다음에 포털에 들 때까지 남는다.
 */
public final class NmsPortalFields {

    private NmsPortalFields() {}

    private static final String NETHER = "minecraft:nether_portal", ENTRANCE = "portalEntrancePos";

    private static EntityEdit.PortalState state(Entity self, String field) {
        return (EntityEdit.PortalState) self.furnacePortalEdit("Entity#" + field, new EntityEdit.OnPortal("state", 0));
    }

    private static void put(Entity self, String field, EntityEdit.PortalState s, BlockPos at, int time, boolean inside) {
        self.furnacePortalEdit("Entity#" + field,
                new EntityEdit.OnPortal("set", 0, s == null ? NETHER : s.portal(), at.getX(), at.getY(), at.getZ(), time, inside));
    }

    private static BlockPos at(Entity self, EntityEdit.PortalState s) {
        if (s != null) return new BlockPos(s.x(), s.y(), s.z());
        BlockPos last = (BlockPos) self.furnacePaperValue(ENTRANCE);
        return last != null ? last : self.blockPosition();
    }

    public static boolean inside(Entity self) {
        var s = state(self, "isInsidePortal");
        return s != null && s.inside();
    }

    public static void inside(Entity self, boolean value) {
        var s = state(self, "isInsidePortal");
        if (s != null || value) put(self, "isInsidePortal", s, at(self, s), s == null ? 0 : s.time(), value);
    }

    public static int time(Entity self) {
        var s = state(self, "portalTime");
        return s == null ? 0 : s.time();
    }

    public static void time(Entity self, int value) {
        var s = state(self, "portalTime");
        if (s != null || value != 0) put(self, "portalTime", s, at(self, s), value, s != null && s.inside());
    }

    public static BlockPos entrance(Entity self) {
        var s = state(self, ENTRANCE);
        if (s == null) return (BlockPos) self.furnacePaperValue(ENTRANCE);
        BlockPos p = new BlockPos(s.x(), s.y(), s.z());
        self.furnaceSetPaperValue(ENTRANCE, p);
        return p;
    }

    /** 처리기가 있으면 들어온 칸을 바꾸고, 없으면 값만 기억한다(시간도 표시도 없으면 서버가 할 일이 없다). */
    public static void entrance(Entity self, BlockPos value) {
        var s = state(self, ENTRANCE);
        self.furnaceSetPaperValue(ENTRANCE, value);
        if (s != null && value != null) put(self, ENTRANCE, s, value, s.time(), s.inside());
    }
}
