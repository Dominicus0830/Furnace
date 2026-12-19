// 월드를 저장하기 시작할 때(저장 명령·플러그인의 World#save·자동 저장 주기) 불린다(Bukkit WorldSaveEvent).
// Paper 는 ServerLevel.save 맨 앞에서 부른다. 취소할 수 없다. 서버 종료 저장에서는 아직 부르지 않는다.
package org.domi.furnace.api.event.world;

public final class WorldSaveEvent extends WorldEvent {

    public WorldSaveEvent(String world) { super(world); }
}
