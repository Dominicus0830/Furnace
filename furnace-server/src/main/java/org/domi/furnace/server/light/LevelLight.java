// 한 차원의 빛 엔진 묶음(바닐라 LevelLightEngine): 블록빛 + (하늘이 있으면) 하늘빛. 청크 켜기·블록 변경·갱신 실행.
package org.domi.furnace.server.light;

import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.lighting.LevelLightEngine")
public final class LevelLight {
    private final LightWorld world;
    private final BlockLightEngine block;
    private final SkyLightEngine sky;

    public LevelLight(LightWorld world, boolean hasSkyLight) {
        this.world = world;
        this.block = new BlockLightEngine(world);
        this.sky = hasSkyLight ? new SkyLightEngine(world) : null;
    }

    /** 이웃 쪽(이 청크에서 본 방향)과 서로 이어지는 가장자리 방향 순서: 북 남 서 동. */
    private static final int[] SIDES = {LightEngine.NORTH, LightEngine.SOUTH, LightEngine.WEST, LightEngine.EAST};
    private static final int[] DCX = {0, 0, -1, 1}, DCZ = {-1, 1, 0, 0};

    /** 이 청크의 빛을 처음 만든다(ChunkLight 는 world 에 이미 올라와 있어야 한다). 이웃의 빛이 이쪽으로 번지게 가장자리도 민다. */
    public void lightChunk(int cx, int cz) {
        world.begin();
        try {
            lightChunk0(cx, cz);
        } finally {
            world.end();
        }
    }

    private void lightChunk0(int cx, int cz) {
        ChunkLight cl = world.light(cx, cz);
        cl.lightEnabled = true;
        if (sky != null) {
            sky.computeSources(cx, cz);
            sky.propagateLightSources(cx, cz);
        }
        block.propagateLightSources(cx, cz);
        for (int i = 0; i < 4; i++) {
            int nx = cx + DCX[i], nz = cz + DCZ[i];
            ChunkLight n = world.light(nx, nz);
            if (n == null || !n.lightEnabled) continue;
            int toward = SIDES[i] ^ 1;   // 이웃에서 이 청크 쪽 방향
            block.pushEdge(nx, nz, toward);
            if (sky != null) sky.pushEdge(nx, nz, toward);
        }
        runUpdates();
    }

    /** 청크 하나의 블록 상태를 읽는 함수(월드 좌표). 구역 힌트 두 개는 빠른 경로용({@link LightWorld} 의 같은 이름 참고). */
    public interface StateReader {
        int state(int x, int y, int z);

        default int uniformSectionState(int sectionY) { return -1; }

        default boolean sectionMayEmit(int sectionY) { return true; }

        /** 그 구역이 공기뿐인가({@link LightWorld#sectionHasOnlyAir} — 결과를 정한다). 기본은 칸을 훑는다. */
        default boolean sectionHasOnlyAir(int chunkX, int sectionY, int chunkZ) {
            int x0 = chunkX << 4, y0 = sectionY << 4, z0 = chunkZ << 4;
            for (int y = y0; y < y0 + 16; y++) for (int z = z0; z < z0 + 16; z++) for (int x = x0; x < x0 + 16; x++) {
                if (!org.domi.furnace.server.world.ChunkSection.isAir(state(x, y, z))) return false;
            }
            return true;
        }
    }

    /**
     * 그 청크 하나만 있는 세계에서 빛을 미리 계산한다(생성 스레드용 — 월드 상태를 건드리지 않는다). 이웃은 없는 것으로 보므로
     * 바깥으로 번지는 빛과 바깥에서 들어오는 빛은 빠져 있다 — 올릴 때 {@link #attachPrecomputed} 로 가장자리를 맞춘다.
     */
    public static ChunkLight computeIsolated(int cx, int cz, StateReader blocks, int bedrockState, int minY, int maxY, boolean hasSkyLight) {
        ChunkLight own = ChunkLight.forHeight(minY, maxY);
        LightWorld w = isolated(own, cx, cz, blocks, bedrockState, minY, maxY);
        new LevelLight(w, hasSkyLight).lightChunk(cx, cz);
        own.compact();   // 다 계산한 뒤 균일해진 층을 공유 상수로
        return own;
    }

    /**
     * 디스크에서 읽은 빛(own)의 하늘빛 원천 높이만 블록에서 센다(바닐라도 원천은 저장하지 않고 올릴 때 initializeLightSources 로 센다).
     * 빛 값은 건드리지 않는다. 생성 스레드에서 부른다 — 월드 상태를 읽지 않는다.
     */
    public static void computeStoredSources(ChunkLight own, int cx, int cz, StateReader blocks, int minY, int maxY, boolean hasSkyLight) {
        if (!hasSkyLight) return;
        LightWorld w = new LightWorld() {
            public ChunkLight light(int x, int z) { return x == cx && z == cz ? own : null; }
            public int state(int x, int y, int z) { return y < minY || y >= maxY ? StateIds.VOID_AIR : blocks.state(x, y, z); }
            public int unloadedState() { return 0; }
            public int uniformSectionState(int x, int sy, int z) { return x == cx && z == cz ? blocks.uniformSectionState(sy) : -1; }
            public boolean sectionHasOnlyAir(int x, int sy, int z) { return x == cx && z == cz ? blocks.sectionHasOnlyAir(x, sy, z) : LightWorld.super.sectionHasOnlyAir(x, sy, z); }
            public int minY() { return minY; }
            public int maxY() { return maxY; }
        };
        new SkyLightEngine(w).computeSources(cx, cz);
    }

    /**
     * 다른 빛 엔진이 저장한 빛(own) 위에서 이 청크의 발광 블록을 모두 다시 민다. 증가 전파는 이미 그만큼 밝은 칸에서 멈추므로 맞는 빛은 한 칸도
     * 안 바뀌고, 발광 블록이 닿아야 할 만큼 밝지 않은 칸만 고친다. 청크 밖은 올릴 때 가장자리 맞추기가 잇는다. 월드 상태를 읽지 않는다.
     */
    public static void respreadEmitters(ChunkLight own, int cx, int cz, StateReader blocks, int bedrockState, int minY, int maxY) {
        LightWorld w = isolated(own, cx, cz, blocks, bedrockState, minY, maxY);
        w.begin();
        try {
            BlockLightEngine e = new BlockLightEngine(w);
            e.propagateLightSources(cx, cz);
            e.runUpdates();
        } finally {
            w.end();
        }
    }

    /** 이 청크 하나만 있는 세계(이웃은 없음 — 블록은 bedrockState 로 보인다). */
    private static LightWorld isolated(ChunkLight own, int cx, int cz, StateReader blocks, int bedrockState, int minY, int maxY) {
        return new LightWorld() {
            public ChunkLight light(int x, int z) { return x == cx && z == cz ? own : null; }
            public int state(int x, int y, int z) { return y < minY || y >= maxY ? StateIds.VOID_AIR : blocks.state(x, y, z); }
            public int unloadedState() { return bedrockState; }
            public int uniformSectionState(int x, int sy, int z) { return x == cx && z == cz ? blocks.uniformSectionState(sy) : -1; }
            public boolean sectionMayEmit(int x, int sy, int z) { return x != cx || z != cz || blocks.sectionMayEmit(sy); }
            public boolean sectionHasOnlyAir(int x, int sy, int z) { return x == cx && z == cz ? blocks.sectionHasOnlyAir(x, sy, z) : LightWorld.super.sectionHasOnlyAir(x, sy, z); }
            public int minY() { return minY; }
            public int maxY() { return maxY; }
        };
    }

    /**
     * 그 청크의 하늘빛 원천 높이만 지금 블록에서 다시 센다(빛 값은 그대로). 빛 다시 계산(T-197)을 끼운 뒤 — 바닐라에서 원천은 블록을 바꿀 때 그 자리에서
     * 고쳐지므로 늘 지금 블록과 맞고, 빛은 검사가 따라간다. 하늘이 없으면 아무것도 안 한다.
     */
    public void recomputeSources(int cx, int cz) {
        if (sky == null) return;
        world.begin();
        try {
            sky.computeSources(cx, cz);
        } finally {
            world.end();
        }
    }

    /** 미리 계산한 빛이 올라온 청크를 이웃과 잇는다: 양쪽 가장자리를 서로 민다(이미 켜진 이웃만). */
    public void attachPrecomputed(int cx, int cz) {
        world.begin();
        try {
            attachPrecomputed0(cx, cz);
        } finally {
            world.end();
        }
    }

    private void attachPrecomputed0(int cx, int cz) {
        ChunkLight cl = world.light(cx, cz);
        cl.lightEnabled = true;
        for (int i = 0; i < 4; i++) {
            int nx = cx + DCX[i], nz = cz + DCZ[i];
            ChunkLight n = world.light(nx, nz);
            if (n == null || !n.lightEnabled) continue;
            int toward = SIDES[i] ^ 1;   // 이웃에서 이 청크 쪽 방향
            block.pushEdge(nx, nz, toward);
            block.pushEdge(cx, cz, SIDES[i]);
            if (sky != null) {
                sky.pushEdge(nx, nz, toward);
                sky.pushEdge(cx, cz, SIDES[i]);
            }
        }
        runUpdates();
    }

    // 빛 작업 모드(T-064): 하늘빛 원천 고치기를 블록이 바뀐 자리에서 하지 않고 칸 좌표만 모아 두었다가 빛 작업이 순서대로 한다
    // (원천 높이 배열은 빛 작업이 쓰는 동안 region 이 건드리면 안 된다). 끈 동안은 늘 비어 있다.
    private boolean deferSources;
    private long[] pendingSources = new long[16];
    private int pendingSourceCount;

    /** 켜면 이후 blockChanged 의 하늘빛 원천 고치기를 미룬다(다음 runUpdates 가 넣은 순서대로 먼저 한다). */
    public void deferSources(boolean on) { deferSources = on; }

    /** 블록이 바뀐 뒤(LevelChunk.setBlockState): 하늘빛 원천을 고치고 두 엔진에 검사를 건다. 실제 계산은 runUpdates. */
    public void blockChanged(int x, int y, int z) {
        long p = LightEngine.pack(x, y, z);
        if (sky != null) {
            if (deferSources) {
                if (pendingSourceCount == pendingSources.length) pendingSources = java.util.Arrays.copyOf(pendingSources, pendingSourceCount * 2);
                pendingSources[pendingSourceCount++] = p;
            } else {
                sky.updateSource(x, y, z);
            }
        }
        block.checkBlock(p);
        if (sky != null) sky.checkBlock(p);
    }

    /** 가짜 광원이 바뀌었거나 다시 걸 때: 블록빛만 그 칸을 다시 본다(하늘빛 원천은 블록이 그대로라 같다). 계산은 runUpdates. */
    public void emissionChanged(int x, int y, int z) { block.checkBlock(LightEngine.pack(x, y, z)); }

    /** 아직 처리하지 않은 칸 검사(블록빛·하늘빛)를 sel(칸 묶음 좌표)에 맞는 것만 target 으로 옮긴다 — region 합치기·나누기용. */
    public void moveChecksTo(LevelLight target, java.util.function.LongPredicate sel) {
        block.moveChecksTo(target.block, sel);
        if (sky != null && target.sky != null) sky.moveChecksTo(target.sky, sel);
    }

    /** 붙잡힌 검사 중 sel 에 맞는 것을 target 의 통으로 — region 합치기·나누기(붙잡기 수는 세계에 있어 그대로다). */
    public void moveHeldTo(LevelLight target, java.util.function.LongPredicate sel) {
        if (held == null || !held.hasChecks()) return;
        if (target.held == null) target.held = new LevelLight(target.world, target.sky != null);
        held.moveChecksTo(target.held, sel);
        target.heldGen = -1;   // 옮겨 온 검사는 다음에 다시 훑는다(보내는 쪽이 본 세대가 더 옛것일 수 있다)
    }

    /** 지금 돌릴 일이 있는가(붙잡힌 검사는 빼고 — 먼저 붙잡기를 맞춘다). 주인 스레드. */
    public boolean hasWork() {
        applyHold();
        return pendingSourceCount > 0 || block.hasWork() || sky != null && sky.hasWork();
    }

    // ------------------------------------------------------------------ 검사 붙잡기(T-197 relight)
    // 일꾼이 청크를 새 빛으로 계산하는 동안 그 둘레 3×3 청크의 칸 검사는 계산하지 않고 통에 붙잡아 둔다 — 결과를 끼운 뒤 풀어 그 위에서 계산해야
    // 그 사이의 빛 갱신을 잃지 않는다(Paper 는 relight 동안 빛 대기열 전체를 미룬다). 붙잡는 것은 검사뿐이고 하늘빛 원천 고치기는 그대로 한다.

    /**
     * 붙잡기 판정(세계 단위, 아무 스레드가 바꾼다). active 가 거짓이면 아무것도 붙잡지 않는다. generation 은 붙잡는 자리가 바뀔 때마다 오른다 —
     * 그대로면 통을 다시 훑지 않는다. held 는 칸(묶은 좌표)이 지금 붙잡힐 자리인가.
     */
    public interface Hold {
        boolean active();

        long generation();

        boolean held(long packedPos);
    }

    private Hold hold;
    /** 붙잡힌 검사 통(엔진은 검사 집합만 쓴다 — 넣은 순서 유지·중복 없음). 처음 붙잡을 때 만든다. */
    private LevelLight held;
    /** 통의 검사가 모두 이 세대에서 붙잡힐 자리였다(-1 = 모름). */
    private long heldGen = -1;

    /** 붙잡기 판정을 단다(region 레벨이 세계의 붙잡기 판정을 넘긴다). */
    public void hold(Hold h) { this.hold = h; }

    private boolean hasChecks() { return block.hasChecks() || sky != null && sky.hasChecks(); }

    private void forEachCheckUntil(java.util.function.LongPredicate stop) {
        if (block.forEachCheckUntil(stop)) return;
        if (sky != null) sky.forEachCheckUntil(stop);
    }

    /**
     * 붙잡기를 맞춘다: 풀린 검사는 통에서 꺼내 다시 걸고(세대가 바뀌었을 때만 훑는다), 붙잡힐 검사는 통으로 옮긴다(넣은 순서 유지). 계산·빛 작업
     * 넘기기·일 있음 판정 전에 부른다. 붙잡기가 없으면 읽기 몇 번. 통에서 풀려 나온 검사가 있으면 true.
     */
    public boolean applyHold() {
        Hold h = hold;
        if (h == null) return false;
        long g = h.generation();   // 먼저 읽는다 — 훑는 사이 바뀌면 다음에 다시 훑는다
        boolean active = h.active();
        boolean released = false;
        if (held != null && g != heldGen && held.hasChecks()) {
            int before = held.checkCount();
            if (!active) held.moveChecksTo(this, p -> true);
            else held.moveChecksTo(this, p -> !h.held(p));
            released = held.checkCount() != before;
        }
        if (active && hasChecks()) {
            if (held == null) held = new LevelLight(world, sky != null);
            moveChecksTo(held, h::held);
        }
        heldGen = g;
        return released;
    }

    private int checkCount() {
        int[] n = {0};
        forEachCheckUntil(p -> {
            n[0]++;
            return false;
        });
        return n[0];
    }

    /** 붙잡힌 검사가 그 청크의 체비셰프 1 안에 있는가 — 그 검사가 풀리면 이 청크의 빛도 바뀔 수 있다(저장 전 stale 표시 판단, 검토 R1). */
    public boolean heldNear(int cx, int cz) {
        if (held == null || !held.hasChecks()) return false;
        boolean[] any = {false};
        held.forEachCheckUntil(p -> {
            if (Math.abs((LightEngine.px(p) >> 4) - cx) <= 1 && Math.abs((LightEngine.pz(p) >> 4) - cz) <= 1) any[0] = true;
            return any[0];
        });
        return any[0];
    }

    /** 붙잡히지 않은 칸 검사 중 sel(묶은 칸 좌표)에 맞는 것이 있는가 — 빛 다시 계산이 새로 붙잡기 전 판단(검토 F2). applyHold 뒤에 부른다. */
    public boolean anyCheck(java.util.function.LongPredicate sel) {
        if (!hasChecks()) return false;
        boolean[] any = {false};
        forEachCheckUntil(p -> any[0] = sel.test(p));
        return any[0];
    }

    /** 붙잡힌 검사 수(시험용). */
    public int heldCount() { return held == null ? 0 : held.checkCount(); }

    /** 미뤄 둔 하늘빛 원천 고치기를 넣은 순서대로 한다(블록 상태는 지금 것). */
    private void applyPendingSources0() {
        int n = pendingSourceCount;
        pendingSourceCount = 0;
        for (int i = 0; i < n; i++) {
            long p = pendingSources[i];
            sky.updateSource(LightEngine.px(p), LightEngine.py(p), LightEngine.pz(p));
        }
    }

    /** 미처리 일(미룬 원천 고치기·칸 검사)을 순서를 지켜 통째로 target 으로 넘긴다 — 빛 작업에 한 묶음을 넘길 때. */
    public void moveWorkTo(LevelLight target) {
        applyHold();
        for (int i = 0; i < pendingSourceCount; i++) {
            if (target.pendingSourceCount == target.pendingSources.length) {
                target.pendingSources = java.util.Arrays.copyOf(target.pendingSources, target.pendingSourceCount * 2);
            }
            target.pendingSources[target.pendingSourceCount++] = pendingSources[i];
        }
        pendingSourceCount = 0;
        moveChecksTo(target, p -> true);
    }

    /** 미처리 일이 걸린 칸 좌표(묶은 값)를 모두 본다 — 원천 고치기, 블록빛 검사, 하늘빛 검사 순(겹칠 수 있다). */
    public void forEachPendingPos(java.util.function.LongConsumer c) {
        for (int i = 0; i < pendingSourceCount; i++) c.accept(pendingSources[i]);
        block.forEachCheck(c);
        if (sky != null) sky.forEachCheck(c);
    }

    public void runUpdates() {
        world.begin();
        try {
            runUpdates0();
        } finally {
            world.end();
        }
    }

    private void runUpdates0() {
        applyHold();
        if (pendingSourceCount > 0) applyPendingSources0();
        if (sky != null) sky.runUpdates();
        block.runUpdates();
    }

    public int skyLight(int x, int y, int z) {
        ChunkLight cl = world.light(x >> 4, z >> 4);
        if (cl == null || y < cl.minY || y >= cl.maxY) return 0;
        return cl.skyAt(x, y, z);
    }

    public int blockLight(int x, int y, int z) {
        ChunkLight cl = world.light(x >> 4, z >> 4);
        if (cl == null || y < cl.minY || y >= cl.maxY) return 0;
        return cl.blockAt(x, y, z);
    }
}
