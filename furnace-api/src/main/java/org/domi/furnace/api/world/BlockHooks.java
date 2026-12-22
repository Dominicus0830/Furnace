// 바닐라 블록 종류별 걸개 등록(Furnace.server().blockHooks()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.world;

import org.domi.furnace.api.plugin.FurnacePlugin;

/** 등록이 없으면 바닐라 길만 돈다. 플레이어 걸개의 player 는 {@link org.domi.furnace.api.entity.Player}. */
public interface BlockHooks {

    /**
     * blockKey(예 "minecraft:wheat") 블록의 모든 상태에 건다. 모르는 블록이면 IllegalArgumentException. 같은 플러그인이 같은 블록에 다시 걸면 바꾼다.
     * 여러 플러그인이 걸면 등록 순서로 불리고, 하나라도 바닐라를 막으면 막는다(use 는 첫 PASS 아닌 값).
     */
    void register(FurnacePlugin plugin, String blockKey, BlockHook hook);

    /** 내렸으면 true. */
    boolean unregister(FurnacePlugin plugin, String blockKey);
}
