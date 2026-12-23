package net.minecraft.world.level.border;

import net.minecraft.core.BlockPos;

/**
 * 월드 경계 shim(Mojang 이름, T-204). 서버 경계(world.WorldBorder)를 비춘다 — 멤버는 이식 다리 줄(ports-1.21.1/5-level-chunk-storage.ports, value:v2·check=any)로
 * 서버 메서드를 그대로 부른다(짝 열쇠는 이 경계를 가진 api 월드). 설정자는 서버가 Paper 처럼 경계 이벤트·듣는 이 알림을 낸다. 경계 틱은 서버가 돌리므로
 * tick 은 없다(부르면 H7 덫). 판정은 바닐라 1.21.1 그대로(isWithinBounds(pos) = isWithinBounds(x, z)). 아무 스레드.
 */
class WorldBorder implements org.domi.furnace.compat.nms.port.PortPeer {

    private final org.domi.furnace.api.world.World furnaceWorld;
    /**
     * CraftBukkit 필드: 이 경계의 레벨(월드 경계면 그 ServerLevel, 독립 경계면 null — Paper 는 플레이어에게 보낼 때 채운다). Paper 경계 꾸러미
     * 생성자가 중심 좌표에 이 레벨의 {@code coordinateScale} 을 곱한다.
     */
    public net.minecraft.server.level.ServerLevel world;
    /** 월드에 묶이지 않은 경계(바닐라 new WorldBorder() — Bukkit createWorldBorder)면 서버가 만든 독립 경계 객체, 월드 경계면 null. */
    private final Object standalone;

    /** 호환 모듈 전용 — 그 월드의 경계. */
    public WorldBorder(org.domi.furnace.api.world.World world) {
        this.furnaceWorld = world;
        this.standalone = null;
    }

    /** 바닐라 {@code new WorldBorder()}: 월드에 묶이지 않은 가상 경계(틱·이벤트 없음, Bukkit Server#createWorldBorder). */
    public WorldBorder() {
        this.furnaceWorld = null;
        this.standalone = org.domi.furnace.compat.nms.NmsChunks.bridge().newStandaloneBorder();
    }

    /** 이식 다리 짝 열쇠: 이 경계를 가진 월드, 독립 경계면 그 객체(서버 PortKinds.value 가 그 서버 클래스를 그대로 쓴다). */
    @Override
    public Object furnacePortKey() { return standalone != null ? standalone : furnaceWorld; }

    /** 플러그인이 단 듣는 이(바닐라 이름 — removeListener·getListeners 의 Paper 몸통이 쓴다). 서버가 단 것(접속자 알림·차원 따라가기)은 서버 경계에 따로 있다. */
    private final java.util.List<BorderChangeListener> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();
    private boolean furnaceListening;

    /** Paper: 이미 있으면 다시 넣지 않는다. 처음 달릴 때 서버 경계에 다리를 하나 놓고, 서버 설정자가 부른 것을 지금 목록에 차례로 알린다. */
    public void addListener(BorderChangeListener listener) {
        synchronized (listeners) {
            if (listeners.contains(listener)) return;
            listeners.add(listener);
            if (furnaceListening) return;
            org.domi.furnace.compat.nms.NmsChunks.bridge().addBorderListener(furnacePortKey(), this::furnaceChanged);
            furnaceListening = true;
        }
    }

    private void furnaceChanged(int kind, double a, double b, long time) {
        for (BorderChangeListener l : listeners) {
            switch (kind) {
                case 0 -> l.onBorderSizeSet(this, a);
                case 1 -> l.onBorderSizeLerping(this, a, b, time);
                case 2 -> l.onBorderCenterSet(this, a, b);
                case 3 -> l.onBorderSetWarningTime(this, (int) time);
                case 4 -> l.onBorderSetWarningBlocks(this, (int) time);
                case 5 -> l.onBorderSetDamagePerBlock(this, a);
                case 6 -> l.onBorderSetDamageSafeZOne(this, a);
                default -> { }
            }
        }
    }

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
    public BorderStatus getStatus() { return BorderStatus.values()[(int) (standalone != null ? org.domi.furnace.compat.nms.NmsChunks.bridge().borderSnapshot(standalone) : org.domi.furnace.compat.nms.NmsChunks.bridge().borderSnapshot(furnaceWorld))[13]]; }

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

    /**
     * 바닐라 getCollisionShape(경계 바깥 전부 — {@code Shapes.join(INFINITY, box(floor(minX), -inf, floor(minZ), ceil(maxX), +inf, ceil(maxZ)), ONLY_FIRST)}).
     * 바닐라는 경계 범위(extent)가 모양을 들고 있지만 값은 지금 경계 좌표만으로 정해진다.
     */
    public net.minecraft.world.phys.shapes.VoxelShape getCollisionShape() {
        return org.domi.furnace.compat.nms.NmsShapes.outsideBorder(getMinX(), getMinZ(), getMaxX(), getMaxZ());
    }

    /** 바닐라 isInsideCloseToBorder: d = max(|상자 x 길이|, |상자 z 길이|, 1) 일 때 엔티티가 경계까지 2d 미만이고 경계를 d 넓힌 안에 있는가. */
    public boolean isInsideCloseToBorder(net.minecraft.world.entity.Entity entity, net.minecraft.world.phys.AABB box) {
        double d = Math.max(Math.max(Math.abs(box.maxX - box.minX), Math.abs(box.maxZ - box.minZ)), 1.0);
        return getDistanceToBorder(entity.getX(), entity.getZ()) < d * 2.0 && isWithinBounds(entity.getX(), entity.getZ(), d);
    }

    /** 바닐라 createSettings: 지금 값의 저장 꼴. */
    public Settings createSettings() { return new Settings(this); }
}
