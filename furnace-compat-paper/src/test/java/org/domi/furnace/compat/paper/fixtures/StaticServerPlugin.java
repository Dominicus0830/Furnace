package org.domi.furnace.compat.paper.fixtures;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/** 메인 클래스의 정적 초기화에서 서버를 읽는다(WorldEdit 의 PaperLib 가 이렇게 한다). */
public final class StaticServerPlugin extends JavaPlugin {
    private static final String VERSION = Bukkit.getVersion();

    @Override
    public void onEnable() {
        getLogger().info("static version " + VERSION);
    }
}
