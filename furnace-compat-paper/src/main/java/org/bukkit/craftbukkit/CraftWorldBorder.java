package org.bukkit.craftbukkit;

import com.google.common.base.Preconditions;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;

/**
 * Paper CraftWorldBorder 를 그대로 옮긴 것(바이트코드 대조): 서버 경계(NMS WorldBorder shim)를 Bukkit 이 보는 모양으로 비춘다.
 * 크기·중심을 바꾸면 서버 설정자가 Paper 의 WorldBorder*Event 를 부른다.
 */
public class CraftWorldBorder implements WorldBorder {

    private final World world;
    private final net.minecraft.world.level.border.WorldBorder handle;

    public CraftWorldBorder(CraftWorld world) {
        this.world = world;
        this.handle = world.getHandle().getWorldBorder();   // Paper 와 같은 한 객체 — 어느 쪽으로 단 듣는 이든 같은 목록에 있다
    }

    /** Paper CraftWorldBorder(WorldBorder): 월드에 묶이지 않은 가상 경계(Server#createWorldBorder). */
    public CraftWorldBorder(net.minecraft.world.level.border.WorldBorder handle) {
        this.world = null;
        this.handle = handle;
    }

    @Override
    public World getWorld() { return world; }

    @Override
    public void reset() {
        // 바닐라 applySettings(DEFAULT_SETTINGS) 와 같은 순서: 중심·피해·안전 거리·경고·크기(보간 시간 0 이면 즉시)
        handle.setCenter(0.0, 0.0);
        handle.setDamagePerBlock(0.2);
        handle.setDamageSafeZone(5.0);
        handle.setWarningBlocks(5);
        handle.setWarningTime(15);
        handle.setSize(5.999997E7);
    }

    @Override
    public double getSize() { return handle.getSize(); }

    @Override
    public void setSize(double newSize) { setSize(newSize, 0L); }

    @Override
    public void setSize(double newSize, long seconds) {
        setSize(Math.min(getMaxSize(), Math.max(1.0D, newSize)), TimeUnit.SECONDS, Math.min(9223372036854775L, Math.max(0L, seconds)));
    }

    @Override
    public void setSize(double newSize, TimeUnit unit, long time) {
        Preconditions.checkArgument(unit != null, "TimeUnit cannot be null.");
        Preconditions.checkArgument(time >= 0L, "time cannot be lower than 0");
        Preconditions.checkArgument(newSize >= 1.0D && newSize <= getMaxSize(), "newSize must be between 1.0D and %s", getMaxSize());
        if (time > 0L) handle.lerpSizeBetween(handle.getSize(), newSize, unit.toMillis(time));
        else handle.setSize(newSize);
    }

    @Override
    public Location getCenter() { return new Location(world, handle.getCenterX(), 0.0D, handle.getCenterZ()); }

    @Override
    public void setCenter(double x, double z) {
        Preconditions.checkArgument(Math.abs(x) <= getMaxCenterCoordinate(), "x coordinate cannot be outside +- %s", getMaxCenterCoordinate());
        Preconditions.checkArgument(Math.abs(z) <= getMaxCenterCoordinate(), "z coordinate cannot be outside +- %s", getMaxCenterCoordinate());
        handle.setCenter(x, z);
    }

    @Override
    public void setCenter(Location location) { setCenter(location.getX(), location.getZ()); }

    @Override
    public double getDamageBuffer() { return handle.getDamageSafeZone(); }

    @Override
    public void setDamageBuffer(double blocks) { handle.setDamageSafeZone(blocks); }

    @Override
    public double getDamageAmount() { return handle.getDamagePerBlock(); }

    @Override
    public void setDamageAmount(double damage) { handle.setDamagePerBlock(damage); }

    @Override
    public int getWarningTime() { return handle.getWarningTime(); }

    @Override
    public void setWarningTime(int time) { handle.setWarningTime(time); }

    @Override
    public int getWarningDistance() { return handle.getWarningBlocks(); }

    @Override
    public void setWarningDistance(int distance) { handle.setWarningBlocks(distance); }

    @Override
    public boolean isInside(Location location) {
        Preconditions.checkArgument(location != null, "location cannot be null");
        return (world == null || location.getWorld().equals(world)) && handle.isWithinBounds(BlockPos.containing(location.getX(), location.getY(), location.getZ()));
    }

    @Override
    public double getMaxSize() { return 5.9999968E7D; }

    @Override
    public double getMaxCenterCoordinate() { return 2.9999984E7D; }

    public net.minecraft.world.level.border.WorldBorder getHandle() { return handle; }

    public boolean isVirtual() { return world == null; }
}
