package io.papermc.paper.raytracing;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.function.Predicate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/** Paper PositionedRayTraceConfigurationBuilderImpl: 모은 설정으로 블록·엔티티 광선 추적을 부른다. */
public final class PositionedRayTraceConfigurationBuilderImpl implements PositionedRayTraceConfigurationBuilder {

    private Location start;
    private Vector direction;
    private Double maxDistance;
    private FluidCollisionMode fluidCollisionMode = FluidCollisionMode.NEVER;
    private boolean ignorePassableBlocks;
    private double raySize;
    private Predicate<? super Entity> entityFilter;
    private Predicate<? super Block> blockFilter;
    private final EnumSet<RayTraceTarget> targets = EnumSet.noneOf(RayTraceTarget.class);

    @Override
    public PositionedRayTraceConfigurationBuilder start(Location start) {
        Preconditions.checkArgument(start != null, "start must not be null");
        this.start = start.clone();
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder direction(Vector direction) {
        Preconditions.checkArgument(direction != null, "direction must not be null");
        this.direction = direction.clone();
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder maxDistance(double maxDistance) {
        Preconditions.checkArgument(maxDistance >= 0, "maxDistance must be non-negative");
        this.maxDistance = maxDistance;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder fluidCollisionMode(FluidCollisionMode mode) {
        Preconditions.checkArgument(mode != null, "fluidCollisionMode must not be null");
        this.fluidCollisionMode = mode;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder ignorePassableBlocks(boolean ignore) {
        this.ignorePassableBlocks = ignore;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder raySize(double raySize) {
        Preconditions.checkArgument(raySize >= 0, "raySize must be non-negative");
        this.raySize = raySize;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder entityFilter(Predicate<? super Entity> entityFilter) {
        Preconditions.checkArgument(entityFilter != null, "entityFilter must not be null");
        this.entityFilter = entityFilter;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder blockFilter(Predicate<? super Block> blockFilter) {
        Preconditions.checkArgument(blockFilter != null, "blockFilter must not be null");
        this.blockFilter = blockFilter;
        return this;
    }

    @Override
    public PositionedRayTraceConfigurationBuilder targets(RayTraceTarget first, RayTraceTarget... others) {
        Preconditions.checkArgument(first != null, "first must not be null");
        Preconditions.checkArgument(others != null, "others must not be null");
        this.targets.clear();
        this.targets.addAll(EnumSet.of(first, others));
        return this;
    }

    /** World#rayTrace(Consumer) 의 몸: 고른 대상만 쏜다. */
    public RayTraceResult run(World world) {
        Preconditions.checkArgument(this.start != null, "Start location cannot be null");
        Preconditions.checkArgument(this.direction != null, "Direction vector cannot be null");
        Preconditions.checkArgument(this.maxDistance != null, "Max distance must be set");
        Preconditions.checkArgument(!this.targets.isEmpty(), "At least one target");
        double max = this.maxDistance;
        if (this.targets.contains(RayTraceTarget.ENTITY)) {
            if (this.targets.contains(RayTraceTarget.BLOCK)) {
                return world.rayTrace(this.start, this.direction, max, this.fluidCollisionMode, this.ignorePassableBlocks, this.raySize, this.entityFilter, this.blockFilter);
            }
            return world.rayTraceEntities(this.start, this.direction, max, this.raySize, this.entityFilter);
        }
        return world.rayTraceBlocks(this.start, this.direction, max, this.fluidCollisionMode, this.ignorePassableBlocks, this.blockFilter);
    }
}
