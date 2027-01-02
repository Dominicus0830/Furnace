package net.minecraft.world.level.border;

import net.minecraft.core.BlockPos;

/**
 * 월드 경계 shim(Mojang 이름, T-204). 서버 경계(world.WorldBorder)를 비춘다 — 멤버는 이식 다리 줄(ports-1.21.10/5-level-chunk-storage.ports, value:v2·check=any)로
 * 서버 메서드를 그대로 부른다(짝 열쇠는 이 경계를 가진 api 월드). 설정자는 서버가 Paper 처럼 경계 이벤트·듣는 이 알림을 낸다. 경계 틱은 서버가 돌리므로
 * 서버 월드의 경계는 서버가 틱한다. 판정은 바닐라 1.21.1 그대로(isWithinBounds(pos) = isWithinBounds(x, z)). 아무 스레드.
 */
class WorldBorder implements org.domi.furnace.compat.nms.port.PortPeer {

    /** 바닐라: 새 월드의 경계 저장 값(중심 0·0, 칸마다 피해 0.2, 안전 거리 5, 경고 5칸·15초, 크기 5999만 9968). */
    public static final Settings DEFAULT_SETTINGS = new Settings(0.0, 0.0, 0.2, 5.0, 5, 15, 5.9999968E7, 0L, 0.0);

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

    /** 바닐라: 끝난 크기 바꾸기를 멈춘 크기로 정리한다. 크기는 늘 시각으로 세므로(끝난 뒤에는 목표 크기) 정리하지 않아도 답이 같다. */
    public void tick() {}

    /** 바닐라 createSettings: 지금 값의 저장 꼴. */
    public Settings createSettings() { return new Settings(this); }

    /** 바닐라: 경계의 저장 값(level.dat 의 Border… 칸들). */
    public static class Settings {
        private final double centerX, centerZ, damagePerBlock, safeZone, size, sizeLerpTarget;
        private final int warningBlocks, warningTime;
        private final long sizeLerpTime;

        Settings(double centerX, double centerZ, double damagePerBlock, double safeZone, int warningBlocks, int warningTime, double size, long sizeLerpTime, double sizeLerpTarget) {
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.damagePerBlock = damagePerBlock;
            this.safeZone = safeZone;
            this.warningBlocks = warningBlocks;
            this.warningTime = warningTime;
            this.size = size;
            this.sizeLerpTime = sizeLerpTime;
            this.sizeLerpTarget = sizeLerpTarget;
        }

        Settings(WorldBorder b) {
            this(b.getCenterX(), b.getCenterZ(), b.getDamagePerBlock(), b.getDamageSafeZone(), b.getWarningBlocks(), b.getWarningTime(), b.getSize(), b.getLerpRemainingTime(),
                    b.getLerpTarget());
        }

        public double getCenterX() { return centerX; }

        public double getCenterZ() { return centerZ; }

        public double getDamagePerBlock() { return damagePerBlock; }

        public double getSafeZone() { return safeZone; }

        public int getWarningBlocks() { return warningBlocks; }

        public int getWarningTime() { return warningTime; }

        public double getSize() { return size; }

        public long getSizeLerpTime() { return sizeLerpTime; }

        public double getSizeLerpTarget() { return sizeLerpTarget; }

        /** 없는 칸은 defaults 의 값. 중심만 ±29,999,984 로 자른다. */
        public static Settings read(com.mojang.serialization.DynamicLike<?> dynamic, Settings defaults) {
            double limit = 2.9999984E7;
            return new Settings(Math.clamp(dynamic.get("BorderCenterX").asDouble(defaults.centerX), -limit, limit),
                    Math.clamp(dynamic.get("BorderCenterZ").asDouble(defaults.centerZ), -limit, limit),
                    dynamic.get("BorderDamagePerBlock").asDouble(defaults.damagePerBlock), dynamic.get("BorderSafeZone").asDouble(defaults.safeZone),
                    dynamic.get("BorderWarningBlocks").asInt(defaults.warningBlocks), dynamic.get("BorderWarningTime").asInt(defaults.warningTime),
                    dynamic.get("BorderSize").asDouble(defaults.size), dynamic.get("BorderSizeLerpTime").asLong(defaults.sizeLerpTime),
                    dynamic.get("BorderSizeLerpTarget").asDouble(defaults.sizeLerpTarget));
        }

        public void write(net.minecraft.nbt.CompoundTag nbt) {
            nbt.putDouble("BorderCenterX", centerX);
            nbt.putDouble("BorderCenterZ", centerZ);
            nbt.putDouble("BorderSize", size);
            nbt.putLong("BorderSizeLerpTime", sizeLerpTime);
            nbt.putDouble("BorderSafeZone", safeZone);
            nbt.putDouble("BorderDamagePerBlock", damagePerBlock);
            nbt.putDouble("BorderSizeLerpTarget", sizeLerpTarget);
            nbt.putDouble("BorderWarningBlocks", warningBlocks);
            nbt.putDouble("BorderWarningTime", warningTime);
        }
    }
}
