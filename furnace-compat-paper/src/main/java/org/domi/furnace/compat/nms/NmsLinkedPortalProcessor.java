package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PortalProcessor;
import net.minecraft.world.level.block.Portal;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit;

/**
 * Paper {@code Entity.portalProcess}(2026-12-21): 엔티티(플레이어 포함)가 머무는 포털의 처리 상태는 서버 PortalProcessor 가 들고 있고, 이 보기는 그 처리기 하나에
 * 묶인다({@code EntityEdit.OnPortal} — 표지 token 은 서버 처리기의 정체라 서버가 처리기를 바꾸면 옛 보기의 조작은 UnsupportedNmsCall). 바뀌는 상태(머문 시간·
 * 들어온 칸·이번 틱 표시)는 공개 메서드를 덮어 서버로 넘기고, 포털과 들어온 칸은 껍데기 자기 칸에도 맞춰 두어 Paper 몸통 {@code getPortalDestination}·
 * {@code getPortalLocalTransition}(자기 칸만 읽는다)이 그대로 돈다. 포털 블록이 아닌 Portal(플러그인 구현)은 서버에 없어 쓰기가 UnsupportedNmsCall.
 */
public final class NmsLinkedPortalProcessor extends PortalProcessor {

    /** 엔티티 자신의 칸(값이 엔티티를 붙들어 전역 약한 맵에 두면 영영 안 지워진다). */
    private static final String VIEW = "view:portalProcess";
    private static final String[] PORTALS = {"minecraft:nether_portal", "minecraft:end_portal", "minecraft:end_gateway"};

    private final Entity entity;
    private final int token;

    private NmsLinkedPortalProcessor(Entity entity, EntityEdit.PortalState s) {
        super(portal(s.portal()), new BlockPos(s.x(), s.y(), s.z()));
        this.entity = entity;
        this.token = s.token();
    }

    /** 필드 읽기: 서버 처리기에 묶인 보기(없으면 null). 같은 처리기면 같은 객체이고, 읽을 때마다 자기 칸의 들어온 칸을 서버 값으로 맞춘다. */
    public static PortalProcessor read(Entity entity) {
        var s = (EntityEdit.PortalState) entity.furnacePortalEdit("Entity#portalProcess", new EntityEdit.OnPortal("state", 0));
        if (s == null) return null;
        synchronized (entity) {
            NmsLinkedPortalProcessor v = (NmsLinkedPortalProcessor) entity.furnacePaperValue(VIEW);
            if (v == null || v.token != s.token()) entity.furnaceSetPaperValue(VIEW, v = new NmsLinkedPortalProcessor(entity, s));
            else v.syncEntry(s);
            return v;
        }
    }

    /** 필드 쓰기: null 은 없앰, 이 엔티티에 묶인 보기는 그대로, 그 밖의 처리기(Paper 생성자로 만든 것)는 상태를 옮겨 서버 처리기로 삼는다. */
    public static void write(Entity entity, PortalProcessor value) {
        String what = "Entity#portalProcess";
        if (value == null) {
            entity.furnacePortalEdit(what, new EntityEdit.OnPortal("clear", 0));
            return;
        }
        if (value instanceof NmsLinkedPortalProcessor v && v.entity == entity) {
            var s = (EntityEdit.PortalState) entity.furnacePortalEdit(what, new EntityEdit.OnPortal("state", 0));
            if (s != null && s.token() == v.token) return;
        }
        String portal = null;
        for (String name : PORTALS) if (value.isSamePortal(portal(name))) portal = name;
        if (portal == null) throw new UnsupportedNmsCall(what, "only the vanilla portal blocks can be stored on a server entity");
        BlockPos at = value.getEntryPosition();
        entity.furnacePortalEdit(what, new EntityEdit.OnPortal("set", 0, portal, at.getX(), at.getY(), at.getZ(), value.getPortalTime(), value.isInsidePortalThisTick()));
    }

    private static Portal portal(String name) { return (Portal) BuiltInRegistries.BLOCK.getValue(ResourceLocation.parse(name)); }

    private Object edit(String what, String op, int x, int y, int z, boolean flag) {
        return entity.furnacePortalEdit("PortalProcessor#" + what, new EntityEdit.OnPortal(op, token, null, x, y, z, 0, flag));
    }

    private EntityEdit.PortalState state(String what) {
        var s = (EntityEdit.PortalState) entity.furnacePortalEdit("PortalProcessor#" + what, new EntityEdit.OnPortal("state", 0));
        if (s == null || s.token() != token) throw new UnsupportedNmsCall("PortalProcessor#" + what, "the entity no longer has this portal processor");
        return s;
    }

    private void syncEntry(EntityEdit.PortalState s) {
        BlockPos at = super.getEntryPosition();
        if (at.getX() != s.x() || at.getY() != s.y() || at.getZ() != s.z()) super.updateEntryPosition(new BlockPos(s.x(), s.y(), s.z()));
    }

    /** 바닐라 processPortalTeleportation: 대기 시간은 엔티티 자신의 레벨로 잰다(서버 처리기는 엔티티가 있는 레벨만 안다 — Paper 의 부르는 곳도 늘 그 레벨). */
    @Override
    public boolean processPortalTeleportation(ServerLevel world, Entity entity, boolean canChangeDimensions) {
        return (Boolean) edit("processPortalTeleportation", "process", 0, 0, 0, canChangeDimensions);
    }

    @Override
    public boolean hasExpired() { return state("hasExpired").time() <= 0; }

    @Override
    public BlockPos getEntryPosition() {
        var s = state("getEntryPosition");
        syncEntry(s);
        return new BlockPos(s.x(), s.y(), s.z());
    }

    @Override
    public void updateEntryPosition(BlockPos pos) {
        edit("updateEntryPosition", "entry", pos.getX(), pos.getY(), pos.getZ(), false);
        super.updateEntryPosition(pos);
    }

    @Override
    public int getPortalTime() { return state("getPortalTime").time(); }

    @Override
    public boolean isInsidePortalThisTick() { return state("isInsidePortalThisTick").inside(); }

    @Override
    public void setAsInsidePortalThisTick(boolean inside) { edit("setAsInsidePortalThisTick", "inside", 0, 0, 0, inside); }
}
