// 마법부여 효과 등록(Furnace.server().enchantmentBehaviors()). 마법부여 자체는 GameRegistrar.enchantment 로 만든다.
package org.domi.furnace.api.item;

import org.domi.furnace.api.plugin.FurnacePlugin;

/** 키는 마법부여 id(이름공간 없으면 minecraft). 한 마법부여에 여러 플러그인이 걸 수 있고 건 차례대로 불린다. 플러그인이 꺼지면 떨어진다. 아무 스레드. */
public interface EnchantmentBehaviors {

    void register(FurnacePlugin plugin, String enchantment, EnchantmentBehavior behavior);

    /** 이 플러그인이 그 마법부여에 건 것을 모두 뗀다. 뗀 것이 있으면 true. */
    boolean unregister(FurnacePlugin plugin, String enchantment);
}
