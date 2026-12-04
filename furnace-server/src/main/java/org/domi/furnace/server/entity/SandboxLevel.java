package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.world.ChunkColumn;

/**
 * 어느 월드에도 속하지 않은 빈 레벨(엔티티 데이터 설계 3.1·3.2): 엔티티를 만들어 칸을 읽고 버릴 때 쓴다. 청크가 없고(블록 없음) 저장·방송을 하지 않으며,
 * 엔티티 번호를 자기 안에서 센다 — 전역 엔티티 번호 발급기와 월드 난수를 건드리지 않는다. 레벨 난수도 이 레벨 것이다. 한 번 쓰고 버린다.
 */
public final class SandboxLevel extends ChunkLevel {
    private int ids;

    public SandboxLevel() { super(1); }

    @Override protected ChunkColumn chunk(int chunkX, int chunkZ) { return null; }
    @Override protected void markDirty(int chunkX, int chunkZ) {}
    @Override protected void broadcastToChunk(int chunkX, int chunkZ, Packet packet) {}
    @Override protected LevelServices services() { return LevelServices.DEFAULT; }

    private org.domi.furnace.server.plugin.GameEvents events = org.domi.furnace.server.plugin.GameEvents.NONE;

    /** 월드 밖 엔티티의 효과 변경 이벤트 처리기를 단다(없으면 이벤트 없음). */
    public void events(org.domi.furnace.server.plugin.GameEvents events) { this.events = events; }

    @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() { return events; }
    @Override public int nextEntityId() { int forced = takeForcedEntityId(1); return forced != 0 ? forced : ++ids; }
    @Override public int nextEntityIds(int count) { int forced = takeForcedEntityId(count); if (forced != 0) return forced; int first = ids + 1; ids += count; return first; }
}
