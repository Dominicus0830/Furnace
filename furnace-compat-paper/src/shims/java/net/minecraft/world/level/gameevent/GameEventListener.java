package net.minecraft.world.level.gameevent;

/** 바닐라 게임 이벤트(진동)를 듣는 이(Mojang 이름) — 플러그인이 구현해 청크 구역 목록에 넣는다({@link org.domi.furnace.compat.nms.NmsGameEventRegistry}). */
interface GameEventListener {

    /** 바닐라: 듣는 이를 부르는 차례 — 처음 값은 정하지 않음(목록 차례). */
    default DeliveryMode getDeliveryMode() { return DeliveryMode.UNSPECIFIED; }
}
