package org.domi.furnace.compat.paper.fixtures;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** 지울 예정인 이벤트(CommandRegisteredEvent, @Warning value=true)에 처리기를 거는 시험용 플러그인 — 등록 때 경고가 나오는지 본다. */
public final class DeprecatedListenerPlugin extends JavaPlugin implements Listener {

    @Override
    public void onEnable() { getServer().getPluginManager().registerEvents(this, this); }

    @SuppressWarnings("deprecation")
    @EventHandler
    public void on(com.destroystokyo.paper.event.brigadier.CommandRegisteredEvent<?> e) {}
}
