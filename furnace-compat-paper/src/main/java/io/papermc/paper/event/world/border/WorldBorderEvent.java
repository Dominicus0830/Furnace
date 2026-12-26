// Paper WorldBorderEvent: 월드 경계에 관한 이벤트의 부모(그 월드와 그 경계를 든다).
package io.papermc.paper.event.world.border;

import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.NotNull;

import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.world.WorldEvent;

public abstract class WorldBorderEvent extends WorldEvent {

    private final WorldBorder worldBorder;

    public WorldBorderEvent(@NotNull World world, @NotNull WorldBorder worldBorder) {
        super(world);
        this.worldBorder = worldBorder;
    }

    public WorldBorder getWorldBorder() { return worldBorder; }
}
