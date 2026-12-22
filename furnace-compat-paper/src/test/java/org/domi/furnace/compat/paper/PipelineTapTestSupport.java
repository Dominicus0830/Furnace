package org.domi.furnace.compat.paper;

import org.bukkit.Bukkit;

/** 다른 패키지의 시험이 Bukkit 플러그인의 Furnace 쪽 주인을 얻는 통로. */
public final class PipelineTapTestSupport {

    private PipelineTapTestSupport() {}

    public static BukkitPluginAdapter owner(String name) { return CompatPluginManager.adapterOrNull(Bukkit.getPluginManager().getPlugin(name)); }
}
