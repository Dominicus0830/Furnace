package net.minecraft.world.level.levelgen;

import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * 하이트맵 shim(Mojang 이름, N2a): 로드된 청크의 하이트맵 <b>보기</b> — 읽을 때마다 서버 청크의 지금 값을 본다(소유 region 스레드 전용).
 * 월드젠 전용 종류(*_WG)는 바닐라 LevelChunk 처럼 남아 있지 않아 비어 있는(모든 칸 = 최저 높이) 하이트맵이다.
 * 살아 있는 네 종류의 {@link #setRawData}·{@link #update}(N2b-2)는 바닐라 그대로 서버 하이트맵에 쓴다 — 서버 청크는 고정 하이트맵 모드로 들어가 그 뒤로는
 * 바닐라 증분 갱신으로만 바뀐다(블록에서 다시 계산하지 않는다). 저장 표시는 하지 않는다. 주인이 아닌 스레드의 쓰기는 거울 일지에 쌓여 주인이 섹션 쓰기와 같은
 * 순서로 재생한다(N2b-4, 보통 같은 틱 안). 그 스레드의 하이트맵 읽기는 재생·공개 전까지 공개 스냅샷이고(하이트맵 덧칠은 없다), {@code update} 의 돌려줌은
 * false 다(주인이 재생할 때의 결과를 그 자리에서 알 수 없다).
 * <p>바닐라 생성자로 만든 것(2026-12-22 — 플러그인이 직접 만든 청크의 하이트맵도)은 서버와 이어지지 않고 자기 칸 256개를 든다.
 */
public class Heightmap {

    private final ChunkAccess chunk;
    private final Types type;
    /** 자기 칸(첫 빈 y − 최저 높이, x + z*16). 서버 청크의 보기면 null. */
    private final int[] own;

    private Heightmap(ChunkAccess chunk, Types type, boolean view) {
        this.chunk = java.util.Objects.requireNonNull(chunk, "chunk");
        this.type = java.util.Objects.requireNonNull(type, "type");
        this.own = view ? null : new int[256];
    }

    /** 바닐라 생성자: 모든 칸이 최저 높이인 하이트맵. 청크에는 넣지 않는다. */
    public Heightmap(ChunkAccess chunk, Types type) { this(chunk, type, false); }

    /** 호환 모듈 전용: 청크의 하이트맵 보기. */
    public static Heightmap furnaceView(ChunkAccess chunk, Types type) { return new Heightmap(chunk, type, true); }

    /**
     * 바닐라 Heightmap#primeHeightmaps: 청크에 그 종류의 하이트맵을 채운다(플러그인이 직접 만든 청크는 블록을 위에서 훑는다). 서버 청크의 하이트맵은 서버 청크를 비추는 살아 있는 보기라
     * 따로 계산해 채울 것이 없다 — 없는 종류의 보기를 만들어 "채워진" 것으로 보이게 한다.
     */
    public static void primeHeightmaps(ChunkAccess chunk, java.util.Set<Types> types) {
        java.util.List<Heightmap> fill = new java.util.ArrayList<>();
        for (Types t : types) {
            Heightmap h = chunk.getOrCreateHeightmapUnprimed(t);
            if (h.own != null) fill.add(h);
        }
        if (fill.isEmpty()) return;
        // 블록이 든 맨 위 섹션부터(바닐라 getHighestSectionPosition + 16)
        var sections = chunk.getSections();
        int filled = sections.length - 1, bottom = chunk.getMinBuildHeight();
        while (filled > 0 && sections[filled].hasOnlyAir()) filled--;
        int top = bottom + (filled + 1) * 16;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                java.util.List<Heightmap> left = new java.util.ArrayList<>(fill);
                for (int y = top - 1; y >= bottom && !left.isEmpty(); y--) {
                    var state = chunk.getBlockState(pos.set(x, y, z));
                    if (state.is(net.minecraft.world.level.block.Blocks.AIR)) continue;
                    int i = x + z * 16, first = y + 1 - bottom;
                    left.removeIf(h -> {
                        if (!h.type.isOpaque().test(state)) return false;
                        h.own[i] = first;
                        return true;
                    });
                }
            }
        }
    }

    /** 그 칸(청크 안 x·z, 0~15) 위로 처음 비는 y — 가장 높은 해당 블록 y + 1. 빈 기둥이면 최저 높이. */
    public int getFirstAvailable(int x, int z) {
        if (own != null) return chunk.getMinBuildHeight() + own[x + z * 16];
        if (!type.keepAfterWorldgen()) return chunk.getMinBuildHeight();
        return chunk.furnaceFirstAvailable(type, x & 15, z & 15);
    }

    /** 바닐라: 칸 번호(x + z*16)로. */
    private int getFirstAvailable(int index) { return getFirstAvailable(index & 15, index >> 4); }

    /** 바닐라: 그 칸의 값(첫 빈 y)을 그대로 넣는다. */
    private void setHeight(int x, int z, int height) {
        int index = x + z * 16, value = height - chunk.getMinBuildHeight();
        if (own != null) {
            own[index] = value;
            return;
        }
        long[] raw = getRawData();
        int bits = 32 - Integer.numberOfLeadingZeros(chunk.getHeight()), perLong = 64 / bits, shift = index % perLong * bits;
        raw[index / perLong] = raw[index / perLong] & ~((1L << bits) - 1L << shift) | (long) value << shift;
        setRawData(chunk, type, raw);
    }

    public int getHighestTaken(int x, int z) { return getFirstAvailable(x, z) - 1; }

    /**
     * 바닐라 Heightmap.update: 주어진 상태가 이 종류의 술어를 만족하고 y 가 지금 높이 이상이면 y + 1, 지금 맨 위 칸(높이 - 1)이 술어를 잃으면 아래로 훑어
     * 다시 찾는다. 바뀌면 true. 칸은 바닐라처럼 x + z*16 으로 고른다(자르지 않는다 — 범위 밖이면 바닐라 SimpleBitStorage 처럼 IllegalArgumentException).
     */
    public boolean update(int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {
        if (own != null) return updateOwn(x, y, z, state);
        if (!type.keepAfterWorldgen()) throw wgWrite("update");
        int index = x + z * 16;
        if (index < 0 || index > 255) {
            throw new IllegalArgumentException(String.format("The value %s is not in the specified inclusive range of %s to %s", (long) index, 0L, 255L));
        }
        return chunk.furnaceHeightmapUpdate(type, index & 15, y, index >> 4, state.furnaceStateId());
    }

    private boolean updateOwn(int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {
        int first = getFirstAvailable(x, z);
        if (y <= first - 2) return false;
        int bottom = chunk.getMinBuildHeight();
        if (type.isOpaque().test(state)) {
            if (y < first) return false;
            own[x + z * 16] = y + 1 - bottom;
            return true;
        }
        if (first - 1 != y) return false;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        int below = y - 1;
        while (below >= bottom && !type.isOpaque().test(chunk.getBlockState(pos.set(x, below, z)))) below--;
        own[x + z * 16] = below + 1 - bottom;
        return true;
    }

    /**
     * 바닐라 Heightmap.setRawData: 길이가 바닐라 배열과 같으면 값을 그대로 복사(검사 없음), 다르면 경고를 남기고 이 종류를 지금 블록에서 다시 채운다
     * (찾지 못한 기둥은 옛 값 그대로 — 바닐라 primeHeightmaps). 바닐라처럼 복사는 이 하이트맵에, 다시 채우기는 <b>인자로 받은</b> 청크·종류에 한다.
     */
    public void setRawData(ChunkAccess chunk, Types type, long[] rawData) {
        if (own != null) {
            if (!unpack(rawData)) {
                org.slf4j.LoggerFactory.getLogger(Heightmap.class).warn("Ignoring heightmap data for chunk {}, size does not match; expected: {}, got: {}",
                        chunk.getPos(), getRawData().length, rawData.length);
                primeHeightmaps(chunk, java.util.EnumSet.of(type));
            }
            return;
        }
        if (!this.type.keepAfterWorldgen()) throw wgWrite("setRawData");
        int bits = 32 - Integer.numberOfLeadingZeros(this.chunk.getHeight());   // getRawData 와 같은 배치
        int perLong = 64 / bits;
        if (rawData.length == (256 + perLong - 1) / perLong || (chunk == this.chunk && type == this.type)) {
            this.chunk.furnaceSetHeightmapRaw(this.type, rawData);
        } else {
            if (!type.keepAfterWorldgen()) throw wgWrite("setRawData");
            chunk.furnaceSetHeightmapRaw(type, rawData);   // 길이가 틀려 서버가 그 청크의 그 종류를 prime(경고 포함)
        }
    }

    private boolean unpack(long[] raw) {
        int bits = 32 - Integer.numberOfLeadingZeros(chunk.getHeight());
        int perLong = 64 / bits;
        if (raw.length != (256 + perLong - 1) / perLong) return false;
        long mask = (1L << bits) - 1L;
        for (int i = 0; i < 256; i++) own[i] = (int) (raw[i / perLong] >>> ((i % perLong) * bits) & mask);
        return true;
    }

    private RuntimeException wgWrite(String what) {
        return new org.domi.furnace.compat.nms.UnsupportedNmsCall("Heightmap#" + what + " (" + type.getSerializationKey() + ")",
                "the worldgen heightmaps (*_WG) of a loaded chunk are not kept after generation in vanilla either - the four live kinds work");
    }

    /**
     * 바닐라 저장·패킷 꼴(SimpleBitStorage: 칸 256개, 칸당 ceil(log2(높이 + 1)) 비트, long 을 넘지 않게 채움, 값 = 첫 빈 y - 최저 높이).
     * 새 배열이다 — 고쳐도 청크에 닿지 않는다(바닐라는 내부 배열을 준다).
     */
    public long[] getRawData() {
        int min = chunk.getMinBuildHeight();
        int bits = 32 - Integer.numberOfLeadingZeros(chunk.getHeight());   // Mth.ceillog2(height + 1)
        int perLong = 64 / bits;
        long[] out = new long[(256 + perLong - 1) / perLong];
        long mask = (1L << bits) - 1L;
        if (own != null) {
            for (int i = 0; i < 256; i++) out[i / perLong] |= (own[i] & mask) << ((i % perLong) * bits);
            return out;
        }
        if (!type.keepAfterWorldgen()) return out;   // 월드젠 종류는 비어 있다(모든 칸 = 최저 높이 → 0)
        int[] first = chunk.furnaceFirstAvailableAll(type);   // 한 판에서(다른 스레드면 공개 스냅샷 하나)
        for (int i = 0; i < 256; i++) {
            long v = (first[i] - min) & mask;
            out[i / perLong] |= v << ((i % perLong) * bits);
        }
        return out;
    }

    /** 바닐라 Heightmap.Types — 이름·직렬화 키·용도(월드젠/살아 있는 월드/클라이언트)가 같다. */
    public enum Types implements net.minecraft.util.StringRepresentable {
        WORLD_SURFACE_WG("WORLD_SURFACE_WG", Usage.WORLDGEN, Heightmap::notAir),
        WORLD_SURFACE("WORLD_SURFACE", Usage.CLIENT, Heightmap::notAir),
        OCEAN_FLOOR_WG("OCEAN_FLOOR_WG", Usage.WORLDGEN, Heightmap::materialMotionBlocking),
        OCEAN_FLOOR("OCEAN_FLOOR", Usage.LIVE_WORLD, Heightmap::materialMotionBlocking),
        MOTION_BLOCKING("MOTION_BLOCKING", Usage.CLIENT, Heightmap::motionBlocking),
        MOTION_BLOCKING_NO_LEAVES("MOTION_BLOCKING_NO_LEAVES", Usage.LIVE_WORLD, Heightmap::motionBlockingNoLeaves);

        private final String serializationKey;
        private final Usage usage;
        private final java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> isOpaque;

        Types(String serializationKey, Usage usage, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> isOpaque) {
            this.serializationKey = serializationKey;
            this.usage = usage;
            this.isOpaque = isOpaque;
        }

        /** 바닐라 isOpaque: 이 하이트맵이 막힌 칸으로 세는 상태. */
        public java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> isOpaque() { return isOpaque; }

        public String getSerializationKey() { return serializationKey; }

        public boolean sendToClient() { return usage == Usage.CLIENT; }

        public boolean keepAfterWorldgen() { return usage != Usage.WORLDGEN; }

        @Override
        public String getSerializedName() { return serializationKey; }
    }

    public enum Usage { WORLDGEN, LIVE_WORLD, CLIENT }

    // 바닐라 Heightmap 의 막힌 칸 판정(NOT_AIR·MATERIAL_MOTION_BLOCKING 과 두 MOTION_BLOCKING 람다) 그대로
    private static boolean notAir(net.minecraft.world.level.block.state.BlockState state) { return !state.isAir(); }

    private static boolean materialMotionBlocking(net.minecraft.world.level.block.state.BlockState state) { return state.blocksMotion(); }

    private static boolean motionBlocking(net.minecraft.world.level.block.state.BlockState state) {
        return state.blocksMotion() || !state.getFluidState().isEmpty();
    }

    private static boolean motionBlockingNoLeaves(net.minecraft.world.level.block.state.BlockState state) {
        return motionBlocking(state) && !(state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock);
    }
}
