// 바닐라 PortalProcessor: 엔티티가 머무는 포털과 머문 시간.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.PortalProcessor")
public final class PortalProcessor {
    private final Portal portal;
    private Pos entryPosition;
    private int portalTime;
    private boolean insidePortalThisTick;

    public PortalProcessor(Portal portal, Pos entryPosition) {
        this.portal = portal;
        this.entryPosition = entryPosition;
        this.insidePortalThisTick = true;
    }

    /** Entity.handleNetherPortal 의 시간 세기: 이번 틱에 안 들었으면 4씩 줄고 false. 들었으면 이동 허용일 때 시간을 채웠는가(후위 증가, 채우면 그 값에 머문다). */
    public boolean processPortalTeleportation(ChunkLevel level, Entity entity, boolean canChangeDimensions) {
        if (!insidePortalThisTick) {
            portalTime = Math.max(portalTime - 4, 0);
            return false;
        }
        insidePortalThisTick = false;
        return canChangeDimensions && waited(portal.getPortalTransitionTime(level, entity));
    }

    /** 플레이어판(대기 시간은 Portal.getPlayerTransitionTime). */
    public boolean processPlayerPortalTeleportation(ChunkLevel level, boolean invulnerable, boolean canChangeDimensions) {
        if (!insidePortalThisTick) {
            portalTime = Math.max(portalTime - 4, 0);
            return false;
        }
        insidePortalThisTick = false;
        return canChangeDimensions && waited(portal.getPlayerTransitionTime(level, invulnerable));
    }

    private boolean waited(int time) {
        if (portalTime++ < time) return false;
        portalTime = time;
        return true;
    }

    public DimensionTransition getPortalDestination(ChunkLevel level, Entity entity) { return portal.getPortalDestination(level, entity, entryPosition); }

    /** 원천 쪽 계획(다른 스레드의 목적 레벨로 넘길 때). */
    public PortalTravel prepareTravel(ChunkLevel level, Traveler traveler) { return portal.prepareTravel(level, traveler, entryPosition); }

    /**
     * 원천 쪽 계획을 차원문 준비 이벤트(Paper EntityPortalReadyEvent — 지옥문만)와 함께 만든다. 취소면 null 이고 cancelled[0] 이 참
     * (부르는 쪽이 이 처리기를 지운다), 갈 월드를 비웠으면 null.
     */
    public PortalTravel prepareTravel(ChunkLevel level, Traveler traveler, Rider who, boolean[] cancelled) {
        if (!(portal instanceof org.domi.furnace.server.block.types.NetherPortalBlock nether)) return prepareTravel(level, traveler);
        String target = org.domi.furnace.server.block.types.NetherPortalBlock.targetDimension(level);
        var travel = level.dimensionTravel();
        String asked = level.gameEvents().entityPortalReady(who, travel != null && travel.isLevelEnabled(target) ? target : "");
        if (asked == null) {
            cancelled[0] = true;
            return null;
        }
        return asked.isEmpty() ? null : nether.prepareTravel(level, traveler, entryPosition, asked);
    }

    public Portal portal() { return portal; }

    /** 호환 모듈(Entity.portalProcess 쓰기)이 넘긴 처리기의 상태를 그대로 옮긴다(머문 시간·이번 틱 표시). */
    public void restore(int portalTime, boolean insidePortalThisTick) {
        this.portalTime = portalTime;
        this.insidePortalThisTick = insidePortalThisTick;
    }

    public boolean hasExpired() { return portalTime <= 0; }

    public Pos getEntryPosition() { return entryPosition; }

    public void updateEntryPosition(Pos pos) { entryPosition = pos; }

    public int getPortalTime() { return portalTime; }

    public boolean isInsidePortalThisTick() { return insidePortalThisTick; }

    public void setAsInsidePortalThisTick(boolean v) { insidePortalThisTick = v; }

    public boolean isSamePortal(Portal p) { return portal == p; }
}
