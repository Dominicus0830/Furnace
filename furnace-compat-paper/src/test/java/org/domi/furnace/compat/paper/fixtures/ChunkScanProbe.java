package org.domi.furnace.compat.paper.fixtures;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** 흔한 플러그인처럼 켜질 때 이미 올라온 청크를 훑고, 그 뒤로 ChunkLoadEvent 를 듣는다(시험용). */
public final class ChunkScanProbe extends JavaPlugin implements Listener {

    public static final Set<String> SCANNED = ConcurrentHashMap.newKeySet();
    public static final Set<String> HEARD = ConcurrentHashMap.newKeySet();

    public static String key(Chunk c) { return c.getX() + "," + c.getZ(); }

    @Override
    public void onEnable() {
        for (World w : Bukkit.getWorlds()) for (Chunk c : w.getLoadedChunks()) SCANNED.add(key(c));
        try {
            Thread.sleep(300);   // 켜지는 데 시간이 걸리는 플러그인 — 이 사이에 올라오는 청크가 있으면 놓친다
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void on(ChunkLoadEvent e) { HEARD.add(key(e.getChunk())); }
}
