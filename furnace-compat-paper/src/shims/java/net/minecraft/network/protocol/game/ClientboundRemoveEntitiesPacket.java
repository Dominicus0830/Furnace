package net.minecraft.network.protocol.game;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.protocol.Packet;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.compat.nms.NmsPacket;

/**
 * 엔티티 지우기(Mojang 이름, H7c). 필드는 바닐라처럼 fastutil {@code IntList} 다(2026-12-21 — 패킷 생성기가 fastutil 형을 더는 지우지 않는다). {@code IntList} 생성자·
 * {@code write}·읽기 생성자는 껍데기의 Paper 몸통이 채운다.
 */
class ClientboundRemoveEntitiesPacket implements NmsPacket {

    private final IntList entityIds;

    public ClientboundRemoveEntitiesPacket(int... entityIds) { this.entityIds = new IntArrayList(entityIds); }

    public IntList getEntityIds() { return entityIds; }

    @Override
    public ClientboundPacket toFurnace() {
        return new org.domi.furnace.api.packet.clientbound.ClientboundRemoveEntitiesPacket(entityIds.intStream().boxed().toList());
    }
}
