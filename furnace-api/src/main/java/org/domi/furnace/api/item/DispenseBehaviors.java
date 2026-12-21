// 아이템별 발사기 동작 등록(Furnace.server().dispenseBehaviors()). 플러그인이 꺼지면 그 플러그인이 건 동작은 서버 기본으로 돌아간다.
package org.domi.furnace.api.item;

import org.domi.furnace.api.plugin.FurnacePlugin;

/** 아이템 키는 "minecraft:arrow" 처럼(이름공간이 없으면 minecraft). 한 아이템에 하나 — 나중에 건 것이 이긴다. 아무 스레드. */
public interface DispenseBehaviors {

    void register(FurnacePlugin plugin, String item, DispenseBehavior behavior);

    /** 이 플러그인이 건 동작이면 떼고 true. */
    boolean unregister(FurnacePlugin plugin, String item);
}
