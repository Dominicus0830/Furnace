// 바닐라 WorldBorder — 중심·크기(시간에 따른 선형 보간 포함)·경고·피해 설정. 크기 보간은 바닐라 MovingBorderExtent 처럼
// 벽시계(Util.getMillis = nanoTime/1e6)로 진행하고, 매 틱 tick() 에서 보간이 끝나면 정적 크기로 바뀐다.
// 명령/틱은 전역 스레드, 접속 시 InitializeBorder 는 네트워크 스레드가 읽으므로 모든 접근은 이 객체의 모니터로 직렬화한다.
// @PortAnyThread(이식 다리 value:v2 check=any): 이 모니터로 스스로 잠그는 읽기·설정자(설정자의 이벤트·듣는 이는 부른 스레드에서 — Paper NMS 설정자와 같다).
// 차원마다 따로 있다(1.21.9+ ServerLevel.getWorldBorder: 차원 저장 자료 data/world_border.dat). 서로 따라가지 않고 네더의 중심도 나누지 않는다.
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.port.PortAnyThread;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.border.WorldBorder")
public final class WorldBorder {

    /** 바닐라 MAX_SIZE = 5.999997E7F (float 리터럴이 double 로 확장된 값 59999968). */
    public static final double MAX_SIZE = 5.999997E7F;
    public static final double MAX_CENTER_COORDINATE = 2.9999984E7;
    public static final int DEFAULT_ABSOLUTE_MAX_SIZE = 29999984;
    /** 바닐라 Settings.DEFAULT(보간 목표 0.0 — 보간 시간이 0 이면 쓰이지 않는다). */
    public static final Settings DEFAULT_SETTINGS = new Settings(0.0, 0.0, 0.2, 5.0, 5, 15, MAX_SIZE, 0L, 0.0);

    /** 바닐라 BorderStatus(경계 색: GROWING 초록 / SHRINKING 빨강 / STATIONARY 파랑). */
    public enum Status {
        GROWING(4259712), SHRINKING(16724016), STATIONARY(2138367);

        private final int color;

        Status(int color) { this.color = color; }

        public int color() { return color; }
    }

    /** 바닐라 BorderChangeListener. 피해량·안전 거리 변경은 PlayerList 리스너가 아무것도 보내지 않는다. */
    public interface Listener {
        default void onSizeSet(WorldBorder border, double size) {}

        default void onSizeLerping(WorldBorder border, double fromSize, double toSize, long timeMs) {}

        default void onCenterSet(WorldBorder border, double x, double z) {}

        default void onWarningTimeSet(WorldBorder border, int seconds) {}

        default void onWarningBlocksSet(WorldBorder border, int blocks) {}

        default void onDamagePerBlockSet(WorldBorder border, double damagePerBlock) {}

        default void onDamageSafeZoneSet(WorldBorder border, double safeZone) {}
    }

    /** 바닐라 WorldBorder.Settings — 차원의 data/world_border.dat(옛 level.dat 의 world_border) 꼴. sizeLerpTime 은 남은 보간 시간(ms). */
    public record Settings(double centerX, double centerZ, double damagePerBlock, double safeZone, int warningBlocks,
                           int warningTime, double size, long sizeLerpTime, double sizeLerpTarget) {

        /** 바닐라 Settings.CODEC: 키가 하나라도 없거나 숫자가 아니거나 중심이 범위 밖이면 읽지 못한 것(null). */
        public static Settings read(NbtCompound data) {
            for (String k : new String[] {"center_x", "center_z", "damage_per_block", "safe_zone", "warning_blocks", "warning_time",
                    "size", "lerp_time", "lerp_target"}) {
                if (!(data.tags().get(k) instanceof Number)) return null;
            }
            double centerX = data.getDouble("center_x");
            double centerZ = data.getDouble("center_z");
            if (!(Math.abs(centerX) <= MAX_CENTER_COORDINATE && Math.abs(centerZ) <= MAX_CENTER_COORDINATE)) return null;
            return new Settings(centerX, centerZ, data.getDouble("damage_per_block"), data.getDouble("safe_zone"),
                    ((Number) data.tags().get("warning_blocks")).intValue(), ((Number) data.tags().get("warning_time")).intValue(),
                    data.getDouble("size"), ((Number) data.tags().get("lerp_time")).longValue(), data.getDouble("lerp_target"));
        }

        /** 바닐라 createLevels: 옛 보더를 옮길 때 중심만 차원 좌표 비로 나눈다. */
        public Settings divideCenter(double scale) {
            return new Settings(centerX / scale, centerZ / scale, damagePerBlock, safeZone, warningBlocks, warningTime, size, sizeLerpTime, sizeLerpTarget);
        }

        public void write(NbtCompound out) {
            out.put("center_x", centerX);
            out.put("center_z", centerZ);
            out.put("damage_per_block", damagePerBlock);
            out.put("safe_zone", safeZone);
            out.put("warning_blocks", warningBlocks);
            out.put("warning_time", warningTime);
            out.put("size", size);
            out.put("lerp_time", sizeLerpTime);
            out.put("lerp_target", sizeLerpTarget);
        }
    }

    private final List<Listener> listeners = new ArrayList<>();
    private final LongSupplier millis;
    private double damagePerBlock = 0.2;
    private double damageSafeZone = 5.0;
    private int warningTime = 15;
    private int warningBlocks = 5;
    private double centerX;
    private double centerZ;
    private int absoluteMaxSize = DEFAULT_ABSOLUTE_MAX_SIZE;
    private Extent extent = new StaticExtent(MAX_SIZE);
    /** 크기(extent)를 마지막으로 바꾼 스레드 — tick 이 완료 이벤트를 부르는 동안 다른 스레드의 변경을 덮어쓰지 않게 가른다. */
    private volatile Thread extentWriter;
    /** 정적 크기일 때의 {minX, minZ, maxX, maxZ} 스냅숏(잠금 없이 읽는다). 중심·크기·최대 크기가 바뀌면 지운다. 보간 중이면 늘 null. */
    private volatile double[] staticBounds;
    /** 바닐라 SavedData.isDirty: 저장 뒤 바뀐 적이 있으면 참. */
    private volatile boolean dirty;
    /** Paper 의 WorldBorder.world != null 자리: 한 월드의 경계일 때만 달려, 크기·중심을 바꾸기 직전과 보간이 끝날 때 이벤트를 부른다. 복사본·개인 보더는 없음. */
    private volatile Events events;

    /** 바뀌기 직전 알림 고리(Paper WorldBorder*Event). */
    public interface Events {
        /** 중심 바꾸기 직전: 쓸 새 중심 {x, z}, 취소면 null. old 는 좌표 비로 나눈 지금 중심. */
        double[] centerChange(double oldX, double oldZ, double newX, double newZ);

        /** 크기 바꾸기 직전: 쓸 크기·시간, 취소면 null. started 는 보간 시작(from != to)인지. */
        Bounds boundsChange(boolean started, double oldSize, double newSize, long duration);

        /** 보간이 끝나 정적 크기로 바뀌기 직전. */
        void boundsFinish(double from, double to, double durationMs);
    }

    public record Bounds(double newSize, long duration) {}

    public void events(Events e) { this.events = e; }

    public WorldBorder() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    /** 시간원(ms)을 주입한다(바닐라 Util.getMillis 대응) — 테스트용. */
    public WorldBorder(LongSupplier millis) {
        this.millis = millis;
    }

    /** 같은 상태(중심·크기·보간·피해·경고)의 복사본. */
    public synchronized WorldBorder copy() {
        WorldBorder c = new WorldBorder(millis);
        c.setAbsoluteMaxSize(absoluteMaxSize);
        c.applySettings(createSettings());
        return c;
    }

    public boolean isDirty() { return dirty; }

    public void dirty(boolean value) { this.dirty = value; }

    // ------------------------------------------------------------------ 크기 범위

    private static double clamp(double v, double min, double max) { return v < min ? min : Math.min(v, max); }

    /** 바닐라 Mth.lerp(delta, start, end). */
    private static double lerp(double delta, double start, double end) { return start + delta * (end - start); }

    /** WorldBorder.clampToBounds(x, y, z) = BlockPos.containing(clamp(x, minX, maxX - 1.0E-5F), y, clamp(z, minZ, maxZ - 1.0E-5F)). */
    @PortAnyThread
    public synchronized org.domi.furnace.server.block.Pos clampToBounds(double x, double y, double z) {
        return new org.domi.furnace.server.block.Pos(floor(clampTo(x, getMinX(), getMaxX() - (double) 1.0E-5F)), floor(y), floor(clampTo(z, getMinZ(), getMaxZ() - (double) 1.0E-5F)));
    }

    /** WorldBorder.clampToBounds(BlockPos). */
    @PortAnyThread
    public synchronized org.domi.furnace.server.block.Pos clampToBounds(org.domi.furnace.server.block.Pos pos) {
        return clampToBounds((double) pos.x(), (double) pos.y(), (double) pos.z());
    }

    private static double clampTo(double v, double min, double max) { return v < min ? min : (v > max ? max : v); }

    private static int floor(double d) { int i = (int) d; return d < (double) i ? i - 1 : i; }

    @PortAnyThread
    public synchronized double getMinX() { return clamp(getCenterX() - extent.size() / 2.0, -absoluteMaxSize, absoluteMaxSize); }

    @PortAnyThread
    public synchronized double getMinZ() { return clamp(getCenterZ() - extent.size() / 2.0, -absoluteMaxSize, absoluteMaxSize); }

    @PortAnyThread
    public synchronized double getMaxX() { return clamp(getCenterX() + extent.size() / 2.0, -absoluteMaxSize, absoluteMaxSize); }

    @PortAnyThread
    public synchronized double getMaxZ() { return clamp(getCenterZ() + extent.size() / 2.0, -absoluteMaxSize, absoluteMaxSize); }

    /**
     * {minX, minZ, maxX, maxZ}. 정적 크기면 잠금 없이 스냅숏을 돌려준다(충돌 검사가 엔티티 이동마다 부르므로). 보간 중이면 벽시계로 매번
     * 계산한다(바닐라 getMinX 등과 같은 값). 돌려준 배열은 공유되므로 고치지 않는다.
     */
    public double[] bounds() {
        double[] s = staticBounds;
        if (s != null) return s;
        synchronized (this) {
            double[] b = {getMinX(), getMinZ(), getMaxX(), getMaxZ()};
            if (extent instanceof StaticExtent) staticBounds = b;
            return b;
        }
    }

    // ------------------------------------------------------------------ 범위 판정

    public boolean isWithinBounds(int blockX, int blockZ) { return isWithinBounds((double) blockX, (double) blockZ); }

    @PortAnyThread
    public boolean isWithinBounds(double x, double z) { return isWithinBounds(x, z, 0.0); }

    @PortAnyThread
    public synchronized boolean isWithinBounds(double x, double z, double margin) {
        return x >= getMinX() - margin && x < getMaxX() + margin && z >= getMinZ() - margin && z < getMaxZ() + margin;
    }

    /** Paper isBlockInBounds(x, z): 블록 (x, 64, z) 의 x·z 가 isWithinBounds(double, double) 안(Paper 는 BlockPos 를 거쳐 같은 두 값으로 부른다). */
    @PortAnyThread
    public boolean isBlockInBounds(int blockX, int blockZ) { return isWithinBounds((double) blockX, (double) blockZ); }

    /** Paper isChunkInBounds(cx, cz): 청크의 최대 모서리 블록((cx<<4)+15, (cz<<4)+15) 하나만 본다(isWithinBounds(ChunkPos) 의 두 모서리와 다르다). */
    @PortAnyThread
    public boolean isChunkInBounds(int chunkX, int chunkZ) {
        return isWithinBounds((double) ((chunkX << 4) + 15), (double) ((chunkZ << 4) + 15));
    }

    /** 청크 전체가 경계 안인지(청크의 두 모서리 블록이 모두 안). */
    public boolean isWithinBounds(ChunkPos chunk) {
        return isWithinBounds((double) (chunk.x() << 4), (double) (chunk.z() << 4))
                && isWithinBounds((double) ((chunk.x() << 4) + 15), (double) ((chunk.z() << 4) + 15));
    }

    /** 바닐라 isWithinBounds(AABB): 최대 모서리에서 1e-5 를 뺀 뒤 두 모서리가 모두 안이어야 한다. */
    public boolean isWithinBounds(double minX, double minZ, double maxX, double maxZ) {
        return isWithinBounds(minX, minZ) && isWithinBounds(maxX - 1.0E-5F, maxZ - 1.0E-5F);
    }

    /** 바닐라 getDistanceToBorder(x, z): 네 변 중 가장 가까운 변까지의 거리(밖이면 음수). */
    @PortAnyThread
    public synchronized double getDistanceToBorder(double x, double z) {
        double d0 = z - getMinZ();
        double d1 = getMaxZ() - z;
        double d2 = x - getMinX();
        double d3 = getMaxX() - x;
        double d4 = Math.min(d2, d3);
        d4 = Math.min(d4, d0);
        return Math.min(d4, d1);
    }

    /**
     * 플레이어에게 줄 보더 피해(바닐라 LivingEntity.baseTick): 몸 상자(minX..maxZ)가 경계 밖이고 안전 거리까지 벗어났을 때
     * max(1, floor(-거리 * 블록당 피해)). 피해가 없으면 0. PlayerVitals.tick 이 outside_border 피해로 준다.
     */
    public synchronized float computePlayerDamage(double minX, double minZ, double maxX, double maxZ, double x, double z) {
        if (isWithinBounds(minX, minZ, maxX, maxZ)) return 0f;
        double distance = getDistanceToBorder(x, z) + damageSafeZone;
        if (distance >= 0.0) return 0f;
        if (damagePerBlock <= 0.0) return 0f;
        return (float) Math.max(1, (int) Math.floor(-distance * damagePerBlock));
    }

    // ------------------------------------------------------------------ 중심·크기

    @PortAnyThread
    public synchronized double getCenterX() { return centerX; }

    @PortAnyThread
    public synchronized double getCenterZ() { return centerZ; }

    @PortAnyThread
    public void setCenter(double x, double z) {
        Events ev = events;
        if (ev != null) {   // Paper: 이벤트 old 는 getCenterX/Z, new 는 받은 x·z 그대로. 처리기가 바꾼 새 중심을 쓴다
            double[] n = ev.centerChange(getCenterX(), getCenterZ(), x, z);
            if (n == null) return;
            x = n[0];
            z = n[1];
        }
        applyCenter(x, z);
    }

    private synchronized void applyCenter(double x, double z) {
        this.centerX = x;
        this.centerZ = z;
        staticBounds = null;
        dirty = true;
        for (Listener l : listeners()) l.onCenterSet(this, x, z);
    }

    /** 현재 크기(보간 중이면 지금 시각의 보간값). */
    @PortAnyThread
    public synchronized double getSize() { return extent.size(); }

    /** 보간 목표 크기(정적이면 현재 크기). */
    @PortAnyThread
    public synchronized double getLerpTarget() { return extent.lerpTarget(); }

    /** 보간 종료까지 남은 ms(정적이면 0). tick 전에는 음수일 수 있다. */
    @PortAnyThread
    public synchronized long getLerpRemainingTime() { return extent.lerpRemaining(); }

    @PortAnyThread
    public synchronized double getLerpSpeed() { return extent.lerpSpeed(); }

    public synchronized Status getStatus() { return extent.status(); }

    @PortAnyThread
    public void setSize(double size) {
        Events ev = events;
        if (ev != null) {   // Paper: 즉시 바꾸기 이벤트(old = 지금 크기, 시간 0). 즉시 바꾸기는 duration 을 쓰지 않는다
            Bounds b = ev.boundsChange(false, getSize(), size, 0L);
            if (b == null) return;
            size = b.newSize();
        }
        applySize(size);
    }

    private synchronized void applySize(double size) {
        extentWriter = Thread.currentThread();
        this.extent = new StaticExtent(size);
        staticBounds = null;
        dirty = true;
        for (Listener l : listeners()) l.onSizeSet(this, size);
    }

    /** 바닐라 lerpSizeBetween: 같은 크기면 정적, 아니면 지금부터 timeMs 동안 보간. 리스너에는 항상 보간 알림을 보낸다. */
    @PortAnyThread
    public void lerpSizeBetween(double from, double to, long timeMs) {
        Events ev = events;
        if (ev != null) {   // Paper: from == to 면 즉시, 아니면 시작 이벤트. 처리기가 새 크기·시간을 고칠 수 있다(from 은 그대로)
            Bounds b = ev.boundsChange(from != to, from, to, timeMs);
            if (b == null) return;
            to = b.newSize();
            timeMs = b.duration();
        }
        applyLerp(from, to, timeMs);
    }

    private synchronized void applyLerp(double from, double to, long timeMs) {
        extentWriter = Thread.currentThread();
        this.extent = from == to ? new StaticExtent(to) : new MovingExtent(from, to, timeMs);
        staticBounds = null;
        dirty = true;
        for (Listener l : listeners()) l.onSizeLerping(this, from, to, timeMs);
    }

    @PortAnyThread
    public synchronized int getAbsoluteMaxSize() { return absoluteMaxSize; }

    @PortAnyThread
    public synchronized void setAbsoluteMaxSize(int size) {
        this.absoluteMaxSize = size;
        staticBounds = null;
    }

    // ------------------------------------------------------------------ 경고·피해

    @PortAnyThread
    public synchronized double getDamageSafeZone() { return damageSafeZone; }

    @PortAnyThread
    public synchronized void setDamageSafeZone(double distance) {
        this.damageSafeZone = distance;
        dirty = true;
        for (Listener l : listeners()) l.onDamageSafeZoneSet(this, distance);
    }

    @PortAnyThread
    public synchronized double getDamagePerBlock() { return damagePerBlock; }

    @PortAnyThread
    public synchronized void setDamagePerBlock(double damage) {
        this.damagePerBlock = damage;
        dirty = true;
        for (Listener l : listeners()) l.onDamagePerBlockSet(this, damage);
    }

    @PortAnyThread
    public synchronized int getWarningTime() { return warningTime; }

    @PortAnyThread
    public synchronized void setWarningTime(int seconds) {
        this.warningTime = seconds;
        dirty = true;
        for (Listener l : listeners()) l.onWarningTimeSet(this, seconds);
    }

    @PortAnyThread
    public synchronized int getWarningBlocks() { return warningBlocks; }

    @PortAnyThread
    public synchronized void setWarningBlocks(int blocks) {
        this.warningBlocks = blocks;
        dirty = true;
        for (Listener l : listeners()) l.onWarningBlocksSet(this, blocks);
    }

    // ------------------------------------------------------------------ 틱·저장

    /** 매 틱: 보간이 끝났으면 정적 크기로 바꾼다(바닐라 WorldBorder.tick). */
    public void tick() {
        Extent cur;
        synchronized (this) { cur = extent; }
        Extent next = cur.update();   // 끝난 보간은 여기서 완료 이벤트를 부른다(잠금 밖 — Paper 도 정적 크기로 바꾸기 전에 부른다)
        if (next == cur) return;      // 바뀐 게 없으면 쓰지 않는다(다른 스레드의 크기 변경을 옛 값으로 덮어쓰지 않게)
        synchronized (this) {
            // 이벤트 처리기가 이 스레드에서 크기를 바꿨다면 Paper 처럼 완료 결과가 덮는다. 다른 스레드가 그 사이 바꾼 크기는 지킨다
            if (extent != cur && extentWriter != Thread.currentThread()) return;
            staticBounds = null;
            extent = next;
            dirty = true;
        }
    }

    /** 바닐라 Settings(WorldBorder). */
    public synchronized Settings createSettings() {
        return new Settings(centerX, centerZ, damagePerBlock, damageSafeZone, warningBlocks, warningTime, getSize(),
                getLerpRemainingTime(), getLerpTarget());
    }

    /** 바닐라 applySettings: 중심·피해·경고를 적용한 뒤 남은 보간 시간이 있으면 보간, 없으면 크기 고정. */
    public synchronized void applySettings(Settings s) {
        setCenter(s.centerX(), s.centerZ());
        setDamagePerBlock(s.damagePerBlock());
        setDamageSafeZone(s.safeZone());
        setWarningBlocks(s.warningBlocks());
        setWarningTime(s.warningTime());
        if (s.sizeLerpTime() > 0L) lerpSizeBetween(s.size(), s.sizeLerpTarget(), s.sizeLerpTime());
        else setSize(s.size());
    }

    public synchronized void addListener(Listener l) { listeners.add(l); }

    public synchronized void removeListener(Listener l) { listeners.remove(l); }

    private List<Listener> listeners() { return new ArrayList<>(listeners); }

    // ------------------------------------------------------------------ 크기 상태(바닐라 BorderExtent)

    private interface Extent {
        double size();

        double lerpSpeed();

        long lerpRemaining();

        double lerpTarget();

        Status status();

        Extent update();
    }

    private static final class StaticExtent implements Extent {
        private final double size;

        StaticExtent(double size) { this.size = size; }

        @Override
        public double size() { return size; }

        @Override
        public double lerpSpeed() { return 0.0; }

        @Override
        public long lerpRemaining() { return 0L; }

        @Override
        public double lerpTarget() { return size; }

        @Override
        public Status status() { return Status.STATIONARY; }

        @Override
        public Extent update() { return this; }
    }

    private final class MovingExtent implements Extent {
        private final double from;
        private final double to;
        private final long lerpEnd;
        private final long lerpBegin;
        private final double lerpDuration;

        MovingExtent(double from, double to, long durationMs) {
            this(from, to, millis.getAsLong(), durationMs);
        }

        MovingExtent(double from, double to, long beginMs, long durationMs) {
            this.from = from;
            this.to = to;
            this.lerpDuration = (double) durationMs;
            this.lerpBegin = beginMs;
            this.lerpEnd = lerpBegin + durationMs;
        }

        @Override
        public double size() {
            double progress = (double) (millis.getAsLong() - lerpBegin) / lerpDuration;
            return progress < 1.0 ? lerp(progress, from, to) : to;
        }

        @Override
        public double lerpSpeed() { return Math.abs(from - to) / (double) (lerpEnd - lerpBegin); }

        @Override
        public long lerpRemaining() { return lerpEnd - millis.getAsLong(); }

        @Override
        public double lerpTarget() { return to; }

        @Override
        public Status status() { return to < from ? Status.SHRINKING : Status.GROWING; }

        @Override
        public Extent update() {
            if (lerpRemaining() > 0L) return this;
            Events ev = events;
            if (ev != null) ev.boundsFinish(from, to, lerpDuration);
            return new StaticExtent(to);
        }
    }
}
