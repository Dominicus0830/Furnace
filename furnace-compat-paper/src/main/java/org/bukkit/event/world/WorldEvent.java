package org.bukkit.event.world;

import org.jetbrains.annotations.NotNull;
import org.bukkit.World;
import org.bukkit.event.Event;

public abstract class WorldEvent extends Event {

    private final World world;

    public WorldEvent(World world) { this.world = world; }

    public World getWorld() { return world; }

    public WorldEvent(@NotNull World world, boolean isAsync) {
        super(isAsync);
        this.world = world;
    }
}
