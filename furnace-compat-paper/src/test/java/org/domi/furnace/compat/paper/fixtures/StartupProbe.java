package org.domi.furnace.compat.paper.fixtures;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** load: STARTUP·POSTWORLD 켜기 순서와 기본 월드 WorldInit·WorldLoad 를 적는 플러그인(시험용). */
public final class StartupProbe extends JavaPlugin implements Listener {

    public static final List<String> LOG = new CopyOnWriteArrayList<>();

    /** null 이 아니면 onEnable 에서 이 이름으로 Bukkit.createWorld 를 부르고 결과를 적는다. */
    public static volatile String CREATE_ON_ENABLE;

    /** onLoad 에서 NMS 로 본 서버 월드(월드 이름·씨앗·폴더) — 월드 목록은 비어 있어도 이것은 이미 있다. */
    public static volatile String NMS_ON_LOAD;

    /** 참이면 onEnable 에서 스스로 끈다(켜기 실패한 플러그인 꼴 — Terra 가 명령 등록에 실패하면 이렇게 한다). */
    public static volatile boolean DISABLE_SELF;

    /** Paper 는 모든 플러그인의 onLoad 를 월드를 만들기 전에 부른다 — 0·false 여야 한다. */
    @Override
    public void onLoad() {
        LOG.add(getName() + ":onload worlds=" + Bukkit.getWorlds().size() + " byName=" + (Bukkit.getWorld("world") != null));
        var server = net.minecraft.server.MinecraftServer.getServer();
        var data = server.getWorldData();
        NMS_ON_LOAD = data.getLevelName() + " " + data.worldGenOptions().seed()
                + " " + server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
    }

    @Override
    public void onEnable() {
        LOG.add(getName() + ":enable worlds=" + Bukkit.getWorlds().size() + " byName=" + (Bukkit.getWorld("world") != null));
        if (DISABLE_SELF) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (CREATE_ON_ENABLE != null) {
            try {
                LOG.add(getName() + ":create " + Bukkit.createWorld(new org.bukkit.WorldCreator(CREATE_ON_ENABLE)).getName());
            } catch (RuntimeException e) {
                LOG.add(getName() + ":create " + e.getClass().getSimpleName() + " " + e.getMessage());
            }
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void init(WorldInitEvent e) { LOG.add(getName() + ":init " + e.getWorld().getName() + " visible=" + Bukkit.getWorlds().size()); }

    @EventHandler
    public void load(WorldLoadEvent e) { LOG.add(getName() + ":load " + e.getWorld().getName() + " visible=" + Bukkit.getWorlds().size()); }
}
