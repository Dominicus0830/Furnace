package org.bukkit.boss;

import org.bukkit.Keyed;

/** 키로 찾는(저장되는, /bossbar 와 같은) 보스바. Server#createBossBar(NamespacedKey, …)·getBossBar 가 준다. */
public interface KeyedBossBar extends BossBar, Keyed {
}
