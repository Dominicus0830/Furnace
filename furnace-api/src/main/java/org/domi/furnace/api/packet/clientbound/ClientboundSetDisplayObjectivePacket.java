// 목표를 보일 자리 정하기(목록·사이드바·이름 아래·팀 색별 사이드바). objectiveName 이 "" 면 그 자리를 비운다(바닐라와 같다).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetDisplayObjectivePacket(Slot slot, String objectiveName) implements ClientboundPacket, FieldBacked {

    /** 보일 자리(와이어 번호 = 서수, 바닐라 Scoreboard.getDisplaySlotByName 순서). TEAM_* 는 그 색 팀 선수에게만 보이는 사이드바. */
    public enum Slot {
        LIST, SIDEBAR, BELOW_NAME, TEAM_BLACK, TEAM_DARK_BLUE, TEAM_DARK_GREEN, TEAM_DARK_AQUA, TEAM_DARK_RED, TEAM_DARK_PURPLE, TEAM_GOLD,
        TEAM_GRAY, TEAM_DARK_GRAY, TEAM_BLUE, TEAM_GREEN, TEAM_AQUA, TEAM_RED, TEAM_LIGHT_PURPLE, TEAM_YELLOW, TEAM_WHITE
    }

    @Override
    public PacketType<ClientboundSetDisplayObjectivePacket> type() { return PacketTypes.Clientbound.SET_DISPLAY_OBJECTIVE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("slot", slot.ordinal()).with("objective_name", objectiveName); }

    public static ClientboundSetDisplayObjectivePacket of(PacketStruct f) {
        return new ClientboundSetDisplayObjectivePacket(ScoreFormats.method(Slot.values(), (Integer) f.get("slot")), (String) f.get("objective_name"));
    }
}
