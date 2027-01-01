package org.domi.furnace.compat.paper.fixtures;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.plugin.java.JavaPlugin;

/** PaperLib·FastAsyncWorldEdit 처럼 클래스 유무로 Paper 서버인지 판별하는 플러그인(시험용). */
public final class PaperDetectPlugin extends JavaPlugin {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();

    private static boolean hasClass(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @Override
    public void onLoad() {
        boolean paper = hasClass("com.destroystokyo.paper.PaperConfig") || hasClass("io.papermc.paper.configuration.Configuration");
        LOG.add("paper=" + paper);
        // 이름 하나만 보는 플러그인도 있다(ItemEdit 4 는 VersionData, 옛 플러그인은 PaperConfig)
        for (String name : List.of("com.destroystokyo.paper.PaperConfig", "com.destroystokyo.paper.VersionHistoryManager$VersionData")) {
            LOG.add(name.substring(name.lastIndexOf('.') + 1) + "=" + hasClass(name));
        }
        // 시간 측정을 잠깐 끄려는 플러그인(FAWE)이 리플렉션으로 부른다
        try {
            var recheck = Class.forName("co.aikar.timings.TimingsManager").getDeclaredMethod("recheckEnabled");
            recheck.setAccessible(true);
            recheck.invoke(null);
            // 이 픽스처는 시험 클래스로더가 올려 주인 플러그인이 없다(진짜 플러그인 클래스는 JavaPluginWiringTest)
            LOG.add("timings owner=" + co.aikar.timings.TimingsManager.getPluginByClassloader(getClass()));
        } catch (ReflectiveOperationException e) {
            LOG.add("timings=" + e);
        }
    }
}
