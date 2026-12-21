// 플러그인 양조 레시피 등록(Furnace.server().brewing()). 플러그인이 꺼지면 그 플러그인 몫은 저절로 지워진다.
package org.domi.furnace.api.recipe;

import org.domi.furnace.api.plugin.FurnacePlugin;

/** 이름은 플러그인마다 따로다(키는 {@code <플러그인 namespace>:<name>}). 아무 스레드. */
public interface BrewingRecipes {

    /** 레시피를 더한다. 같은 플러그인에 같은 이름이 이미 있으면 IllegalArgumentException. */
    void register(FurnacePlugin plugin, String name, BrewingMix mix);

    /** 지웠으면 true. */
    boolean unregister(FurnacePlugin plugin, String name);
}
