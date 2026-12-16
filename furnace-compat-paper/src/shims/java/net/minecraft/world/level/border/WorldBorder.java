package net.minecraft.world.level.border;

import net.minecraft.core.BlockPos;

/**
 * 월드 경계 shim(Mojang 이름, T-204). 서버 경계(world.WorldBorder)를 비춘다 — 멤버는 이식 다리 줄(ports-1.21.1/5-level-chunk-storage.ports, value:v2·check=any)로
 * 서버 메서드를 그대로 부른다(짝 열쇠는 이 경계를 가진 api 월드). 설정자는 서버가 Paper 처럼 경계 이벤트·듣는 이 알림을 낸다. 경계 틱은 서버가 돌리므로
 * tick·applySettings·듣는 이는 아직 없다(부르면 H7 덫). 판정은 바닐라 1.21.1 그대로(isWithinBounds(pos) = isWithinBounds(x, z)). 아무 스레드.
 */
class WorldBorder implements org.domi.furnace.compat.nms.port.PortPeer {

    private final org.domi.furnace.api.world.World world;
    /** 월드에 묶이지 않은 경계(바닐라 new WorldBorder() — Bukkit createWorldBorder)면 서버가 만든 독립 경계 객체, 월드 경계면 null. */
    private final Object standalone;

    /** 호환 모듈 전용 — 그 월드의 경계. */
    public WorldBorder(org.domi.furnace.api.world.World world) {
        this.world = world;
        this.standalone = null;
    }

    /** 바닐라 {@code new WorldBorder()}: 월드에 묶이지 않은 가상 경계(틱·이벤트 없음, Bukkit Server#createWorldBorder). */
    public WorldBorder() {
        this.world = null;
        this.standalone = org.domi.furnace.compat.nms.NmsChunks.bridge().newStandaloneBorder();
    }

    /** 이식 다리 짝 열쇠: 이 경계를 가진 월드, 독립 경계면 그 객체(서버 PortKinds.value 가 그 서버 클래스를 그대로 쓴다). */
    @Override
    public Object furnacePortKey() { return standalone != null ? standalone : world; }

    public boolean isWithinBounds(BlockPos pos) { return isWithinBounds((double) pos.getX(), (double) pos.getZ()); }

    public double getCenterX() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getCenterX(this); }

    public double getCenterZ() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getCenterZ(this); }

    public double getSize() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getSize(this); }

    public double getMinX() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getMinX(this); }

    public double getMinZ() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getMinZ(this); }

    public double getMaxX() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getMaxX(this); }

    public double getMaxZ() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getMaxZ(this); }

    public double getLerpTarget() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getLerpTarget(this); }

    public double getLerpSpeed() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getLerpSpeed(this); }

    public long getLerpRemainingTime() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getLerpRemainingTime(this); }

    public double getDamagePerBlock() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getDamagePerBlock(this); }

    public double getDamageSafeZone() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getDamageSafeZone(this); }

    public int getWarningBlocks() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getWarningBlocks(this); }

    public int getWarningTime() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getWarningTime(this); }

    public int getAbsoluteMaxSize() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getAbsoluteMaxSize(this); }

    /** 상태 색(열거)은 아직 이식 줄 반환 kind 가 없어 스냅샷의 상태 번호로(13). */
    public BorderStatus getStatus() { return BorderStatus.values()[(int) (standalone != null ? org.domi.furnace.compat.nms.NmsChunks.bridge().borderSnapshot(standalone) : org.domi.furnace.compat.nms.NmsChunks.bridge().borderSnapshot(world))[13]]; }

    public double getDistanceToBorder(double x, double z) { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$getDistanceToBorder(this, x, z); }

    public boolean isWithinBounds(double x, double z) { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$isWithinBounds(this, x, z); }

    public boolean isWithinBounds(double x, double z, double margin) { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$isWithinBounds$2(this, x, z, margin); }

    public void setCenter(double x, double z) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setCenter(this, x, z); }

    public void setSize(double size) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setSize(this, size); }

    public void lerpSizeBetween(double from, double to, long timeMs) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$lerpSizeBetween(this, from, to, timeMs); }

    public void setDamagePerBlock(double damage) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setDamagePerBlock(this, damage); }

    public void setDamageSafeZone(double distance) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setDamageSafeZone(this, distance); }

    public void setWarningBlocks(int blocks) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setWarningBlocks(this, blocks); }

    public void setWarningTime(int seconds) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setWarningTime(this, seconds); }

    public void setAbsoluteMaxSize(int size) { org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.WorldBorder$setAbsoluteMaxSize(this, size); }
}
