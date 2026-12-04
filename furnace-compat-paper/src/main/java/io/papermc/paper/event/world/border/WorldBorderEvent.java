// Paper WorldBorderEvent: 월드 경계에 관한 이벤트의 부모(그 월드와 그 경계를 든다).
package io.papermc.paper.event.world.border;

import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.world.WorldEvent;

public abstract class WorldBorderEvent extends WorldEvent {

    protected final WorldBorder worldBorder;

    protected WorldBorderEvent(World world, WorldBorder worldBorder) {
        super(world);
        this.worldBorder = worldBorder;
    }

    public WorldBorder getWorldBorder() { return worldBorder; }
}
