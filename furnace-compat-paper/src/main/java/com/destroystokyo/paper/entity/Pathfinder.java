package com.destroystokyo.paper.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

/** Paper 1.21.1 Pathfinder: 몹의 길찾기(바닐라 PathNavigation). */
public interface Pathfinder {

    Mob getEntity();

    void stopPathfinding();

    boolean hasPath();

    PathResult getCurrentPath();

    PathResult findPath(Location loc);

    PathResult findPath(LivingEntity target);

    default boolean moveTo(Location loc) { return moveTo(loc, 1); }

    default boolean moveTo(Location loc, double speed) {
        PathResult path = findPath(loc);
        return path != null && moveTo(path, speed);
    }

    default boolean moveTo(LivingEntity target) { return moveTo(target, 1); }

    default boolean moveTo(LivingEntity target, double speed) {
        PathResult path = findPath(target);
        return path != null && moveTo(path, speed);
    }

    default boolean moveTo(PathResult path) { return moveTo(path, 1); }

    boolean moveTo(PathResult path, double speed);

    boolean canOpenDoors();

    void setCanOpenDoors(boolean canOpenDoors);

    boolean canPassDoors();

    void setCanPassDoors(boolean canPassDoors);

    boolean canFloat();

    void setCanFloat(boolean canFloat);

    /** 만든 길(몹이 따라가면 다음 칸이 바뀐다). */
    interface PathResult {

        List<Location> getPoints();

        int getNextPointIndex();

        Location getNextPoint();

        Location getFinalPoint();


    }
}
