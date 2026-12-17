// 게임 이벤트(비 시작·끝, 게임 모드 바뀜, 크레딧, 청크 로딩 시작 등). event 는 아래 상수, param 의 뜻은 이벤트마다 다르다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundGameEventPacket(int event, float param) implements ClientboundPacket, FieldBacked {

    public static final int NO_RESPAWN_BLOCK_AVAILABLE = 0, START_RAINING = 1, STOP_RAINING = 2, CHANGE_GAME_MODE = 3, WIN_GAME = 4,
            DEMO_EVENT = 5, PLAY_ARROW_HIT_SOUND = 6, RAIN_LEVEL_CHANGE = 7, THUNDER_LEVEL_CHANGE = 8, PUFFER_FISH_STING = 9,
            GUARDIAN_ELDER_EFFECT = 10, IMMEDIATE_RESPAWN = 11, LIMITED_CRAFTING = 12, LEVEL_CHUNKS_LOAD_START = 13;

    @Override
    public PacketType<ClientboundGameEventPacket> type() { return PacketTypes.Clientbound.GAME_EVENT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("event", event).with("param", param); }

    public static ClientboundGameEventPacket of(PacketStruct f) { return new ClientboundGameEventPacket((Integer) f.get("event"), (Float) f.get("param")); }
}
