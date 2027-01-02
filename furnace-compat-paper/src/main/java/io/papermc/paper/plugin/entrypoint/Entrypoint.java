package io.papermc.paper.plugin.entrypoint;

import org.bukkit.plugin.java.JavaPlugin;

/** Paper Entrypoint: 플러그인 제공자가 등록되는 자리의 이름표. */
public record Entrypoint<T>(String debugName) {
    public static final Entrypoint<JavaPlugin> PLUGIN = new Entrypoint<>("plugin");
}
