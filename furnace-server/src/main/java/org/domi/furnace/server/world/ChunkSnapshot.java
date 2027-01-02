// 직렬화용 불변 청크 카피. region 스레드가 떠서 chunkPool이 락프리로 직렬화한다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import java.util.ArrayList;
import java.util.List;

public record ChunkSnapshot(int chunkX, int chunkZ, long[] heightmap, long[] worldSurfaceHeightmap, long[] noLeavesHeightmap,
                             Section[] sections, List<BlockEntitySnapshot> blockEntities, SaveData save, Light light) {

    /** 빛 배열 복사본(ChunkLight 의 틀 그대로, 아직 빛이 없는 청크면 ChunkSnapshot.light 가 null). */
    public record Light(byte[][] sky, byte[][] block) {}

    /** 빛 배열을 뺀 사본(저장하면 isLightOn=0 — 바닐라가 열 때 다시 계산한다). */
    public ChunkSnapshot withoutLight() {
        return new ChunkSnapshot(chunkX, chunkZ, heightmap, worldSurfaceHeightmap, noLeavesHeightmap, sections, blockEntities, save, null);
    }


    /**
     * 디스크 저장에만 필요한 추가 상태(forSave 로만 채워진다, 네트워크용 스냅샷은 null).
     * generatedBlockEntities 의 BlockEntitySnapshot.tag 는 깊은 복사본, typeId 는 -1.
     */
    public record SaveData(int minY, long[] oceanFloorHeightmap, long[] motionBlockingNoLeavesHeightmap,
                           List<BlockEntitySnapshot> generatedBlockEntities, List<NbtCompound> entities,
                           NbtCompound extraNbt, long inhabitedTime) {}

    /** 체스트 block_entity_type id(§0.2 BlockEntityType 등록순서: FURNACE=0, CHEST=1). */
    public static final int CHEST_TYPE_ID = 1;

    /**
     * 섹션 사본. C-5: region 스레드에서는 팔레트 원본(PaletteStorage 읽기 사본, 4비트면 약 2KB)만 복사하고
     * int[4096] 풀기는 처음 {@link #blocks()} 를 부르는 스레드(본문 직렬화 풀)로 미룬다. 푼 값은 예전 즉시 풀기와 같은 배열이다.
     */
    public static final class Section {
        private final short nonAirCount;
        /** 청크 패킷 섹션 머리의 nonEmptyBlockCount(바닐라 필드 값 — ChunkSection.packetNonEmptyCount). */
        private final short packetNonEmpty;
        private final PaletteStorage blockSrc, biomeSrc;
        private volatile int[] blocks, biomes;

        public Section(short nonAirCount, int[] blocks, int[] biomes) {
            this(nonAirCount, nonAirCount, blocks, biomes);
        }

        /** 패킷 개수를 따로 주는 판(시험이 같은 스냅샷을 다른 경로로 다시 만들 때). */
        public Section(short nonAirCount, short packetNonEmpty, int[] blocks, int[] biomes) {
            this.nonAirCount = nonAirCount;
            this.packetNonEmpty = packetNonEmpty;
            this.blockSrc = null;
            this.biomeSrc = null;
            this.blocks = blocks;
            this.biomes = biomes;
        }

        private Section(ChunkSection s) {
            this.nonAirCount = s.nonAirCount();
            this.packetNonEmpty = (short) s.packetNonEmptyCount();
            this.blockSrc = s.blocksReadCopy();
            this.biomeSrc = s.biomesReadCopy();
            if (blockSrc == null) this.blocks = s.blocks();   // scratch 가 열려 있으면 예전처럼 즉시 복사
        }

        public short nonAirCount() { return nonAirCount; }

        /** 청크 패킷에 쓰는 바닐라 nonEmptyBlockCount(유체 칸 두 번 셈 등 바닐라 그대로, ChunkSection.packetNonEmptyCount). */
        public short packetNonEmpty() { return packetNonEmpty; }

        /** 블록 상태 id 4096개(YZX). 같은 배열을 돌려준다 — 고치지 않는다. */
        public int[] blocks() {
            int[] b = blocks;
            if (b == null) blocks = b = blockSrc.unpack();   // 경합 시 같은 값으로 두 번 풀 수 있을 뿐(무해)
            return b;
        }

        /** 상태마다 map[상태] 로 바꾼 새 배열, 바뀌는 칸이 없으면 null. 팔레트에 해당 상태가 없는 섹션은 펼치지 않는다. */
        int[] blocksMapped(int[] map) {
            if (blockSrc != null && !blockSrc.maybeHas(s -> map[s] != s)) return null;
            int[] src = blocks(), out = null;
            for (int i = 0; i < src.length; i++) {
                int to = map[src[i]];
                if (to == src[i]) continue;
                if (out == null) out = src.clone();
                out[i] = to;
            }
            return out;
        }

        /** 블록 저장소 읽기 사본(펼친 배열만 가진 섹션이면 null). 고치지 않는다. */
        PaletteStorage packed() { return blockSrc; }

        /** 이 블록 하나뿐인 섹션인가(저장 꼴 기준 — 바닐라가 비트 없이 보내는 섹션). */
        boolean uniform(int state) { return blockSrc != null && blockSrc.singleValueOr(-1) == state; }

        /** 그런 블록이 있을 수도 있는가. false 면 확실히 없다. */
        boolean mayHaveBlock(java.util.function.IntPredicate p) { return blockSrc == null || blockSrc.maybeHas(p); }

        /** 블록만 바꾼 사본(클라이언트로 보낼 때만 — 개수는 진짜 값 그대로). */
        Section withBlocks(int[] shown) { return new Section(this, shown); }

        private Section(Section s, int[] shown) {
            this.nonAirCount = s.nonAirCount;
            this.packetNonEmpty = s.packetNonEmpty;
            this.blockSrc = null;
            this.biomeSrc = s.biomeSrc;
            this.blocks = shown;
            this.biomes = s.biomes;
        }

        /** 바이옴 id 64개. 같은 배열을 돌려준다 — 고치지 않는다. */
        public int[] biomes() {
            int[] b = biomes;
            if (b == null) biomes = b = biomeSrc.unpack();
            return b;
        }

        /** 섹션 로컬 인덱스(y*256+z*16+x)의 블록 하나 — 섹션 전체를 펼치지 않는다. */
        public int blockAt(int idx) {
            int[] b = blocks;
            if (b != null) return b[idx];
            return blockSrc.get(idx);
        }

        /**
         * T-015: 블록의 첫 등장 순 색인(펼치지 않음). 펼친 배열만 가진 섹션(공개 생성자·scratch 사본)이나 직접 저장이면 null —
         * 그때는 {@link #blocks()} 로 옛 경로. 돌려준 객체는 스레드별(블록용)이라 이 스레드의 다음 blockIndex 호출 전까지만 쓴다.
         */
        public FirstSeenIndex blockIndex() {
            return index(blockSrc, FirstSeenIndex.forBlocks());
        }

        /** {@link #blockIndex()} 의 바이옴판(따로 된 스레드별 객체 — 블록 색인과 동시에 쥐어도 된다). */
        public FirstSeenIndex biomeIndex() {
            return index(biomeSrc, FirstSeenIndex.forBiomes());
        }

        private static FirstSeenIndex index(PaletteStorage src, FirstSeenIndex out) {
            if (src == null) return null;
            return src.indexFirstSeen(out) ? out : null;
        }
    }

    /** 청크 패킷 block_entities 배열 항목 — localX/localZ는 청크 내부 0..15, y는 절대 월드 y. */
    public record BlockEntitySnapshot(int localX, int y, int localZ, int typeId, NbtCompound tag) {}

    /** region 스레드서 호출 — 섹션 블록/바이옴 배열 + 블록엔티티를 카피해 불변 스냅샷 생성. */
    public static ChunkSnapshot of(int chunkX, int chunkZ, ChunkColumn col) {
        ChunkSection[] src = col.sections();
        Section[] out = new Section[src.length];
        for (int i = 0; i < src.length; i++) {
            out[i] = new Section(src[i]);
        }
        List<BlockEntitySnapshot> beOut = new ArrayList<>();
        for (var be : col.blockEntities().values()) {
            if (be instanceof org.domi.furnace.server.block.entity.CustomBlockEntity) continue;   // 사용자 블록의 것은 서버 안에만(클라이언트는 그 칸을 바탕 블록으로 안다)
            var p = be.pos();
            if (be instanceof ChestBlockEntity) {
                // 바닐라 상자 getUpdateTag 는 빈 컴파운드 → 청크 패킷에는 null(TAG_END). 내용물은 클라이언트로 보내지 않는다.
                beOut.add(new BlockEntitySnapshot(p.x() & 15, p.y(), p.z() & 15, be.typeId(), null));
            } else {
                // ClientboundLevelChunkPacketData.BlockEntityInfo: getUpdateTag 가 비면 null
                NbtCompound tag = be.sentUpdateTag();
                beOut.add(new BlockEntitySnapshot(p.x() & 15, p.y(), p.z() & 15, be.typeId(), tag == null || tag.tags().isEmpty() ? null : tag));
            }
        }
        return new ChunkSnapshot(chunkX, chunkZ, col.motionBlockingHeightmap(), col.worldSurfaceHeightmap(), col.motionBlockingNoLeavesHeightmap(), out, beOut, null, copyLight(col));
    }

    /**
     * region 스레드서 호출 — 클라이언트로 보낼 본문용: {@link #of} 에서 다른 상태로 보이는 칸(그냥 놓인 바닐라 블록의 덮개 표, 사용자 블록의 모양)만
     * 바꾼다(그런 칸이 없으면 of 그대로). 보이는 상태는 진짜 상태와 공기 여부·유체·움직임 막기가 같다고 등록 때 검사하므로 섹션 개수·높이맵·빛은 그대로다.
     */
    public static ChunkSnapshot forClient(int chunkX, int chunkZ, ChunkColumn col) {
        ChunkSnapshot base = of(chunkX, chunkZ, col);
        var h = org.domi.furnace.server.block.CustomBlockHooks.get();
        int[] natural = org.domi.furnace.server.block.CustomBlockHooks.vanillaLooks();
        boolean custom = h != null && col.hasCustomBlocks() && (natural != null || h.anyAppearance());
        if (natural == null && !custom) return base;
        Section[] secs = base.sections();
        int[][] edited = new int[secs.length][];
        if (natural != null) for (int i = 0; i < secs.length; i++) edited[i] = secs[i].blocksMapped(natural);
        int minY = col.minY();
        if (custom) col.forEachCustomBlock((lx, y, lz, entry) -> {
            int si = (y - minY) >> 4, idx = ((y - minY) & 15) << 8 | lz << 4 | lx;
            if (si < 0 || si >= secs.length) return;
            int state = secs[si].blockAt(idx);
            int shown = h.appearance(entry, state);
            if (shown < 0) return;   // 등록되지 않은 표시 — 그냥 놓인 블록과 같다
            if (shown == (edited[si] != null ? edited[si][idx] : state)) return;
            if (edited[si] == null) edited[si] = secs[si].blocks().clone();
            edited[si][idx] = shown;
        });
        Section[] out = null;
        for (int i = 0; i < secs.length; i++) {
            if (edited[i] == null) continue;
            if (out == null) out = secs.clone();
            out[i] = new Section(secs[i].nonAirCount(), secs[i].packetNonEmpty(), edited[i], secs[i].biomes());
        }
        return out == null ? base : new ChunkSnapshot(chunkX, chunkZ, base.heightmap(), base.worldSurfaceHeightmap(), base.noLeavesHeightmap(), out, base.blockEntities(), base.save(), base.light());
    }

    /** region 스레드서 호출 — 디스크 저장용(of + 높이맵 4종·생성 블록 엔티티·엔티티·미지 NBT 사본). */
    /** 사용자 블록 표시가 사는 청크 영속 데이터 자리(ChunkBukkitValues."furnace:custom_blocks"). 불러올 때 컬럼으로 옮기고 영속 데이터에서는 뺀다. */
    public static final String CUSTOM_BLOCKS_PDC = "ChunkBukkitValues", CUSTOM_BLOCKS_KEY = "furnace:custom_blocks";

    /** 불러오기: extra 의 영속 데이터에 사용자 블록 표시가 있으면 컬럼으로 옮기고 그 키를 뺀다(영속 데이터가 비면 그것도). */
    public static void takeCustomBlocks(NbtCompound extra, ChunkColumn col) {
        if (extra == null || !(extra.tags().get(CUSTOM_BLOCKS_PDC) instanceof NbtCompound pdc)
                || !(pdc.tags().remove(CUSTOM_BLOCKS_KEY) instanceof org.domi.furnace.server.net.io.nbt.NbtList list)) return;
        col.loadCustomBlocks(list);
        if (pdc.tags().isEmpty()) extra.tags().remove(CUSTOM_BLOCKS_PDC);
    }

    public static ChunkSnapshot forSave(int chunkX, int chunkZ, ChunkColumn col) {
        ChunkSnapshot base = of(chunkX, chunkZ, col);
        // 저장본에는 아직 열지 않은 전리품 상자의 LootTable·LootTableSeed 도 남긴다(클라이언트로는 보내지 않는다).
        List<BlockEntitySnapshot> chests = new ArrayList<>();
        List<BlockEntitySnapshot> generated = new ArrayList<>();
        for (var be : col.blockEntities().values()) {
            if (be instanceof org.domi.furnace.server.block.entity.CustomBlockEntity) continue;   // 칸 표시와 함께 저장한다(customBlocksNbt)
            if (!(be instanceof ChestBlockEntity ce)) {
                // 종류별 블록 엔티티는 바닐라 저장 꼴(id·x·y·z 포함) 그대로 — 코덱이 생성 블록 엔티티와 같은 길로 쓴다.
                var p = be.pos();
                generated.add(new BlockEntitySnapshot(p.x() & 15, p.y(), p.z() & 15, -1, be.saveWithFullMetadata()));
                continue;
            }
            NbtCompound tag = chestTag(ce.items);
            if (ce.lootTable != null) {
                if (tag == null) tag = new NbtCompound();
                tag.putString("LootTable", ce.lootTable);
                ce.lootableData().save(tag);   // Paper.LootableData(다시 채우기 기록)
                if (ce.lootSeed != 0L) tag.putLong("LootTableSeed", ce.lootSeed);
            }
            if (ce.customName != null || ce.lock != null || !ce.components().isEmpty()) {   // 이름·잠금·남은 컴포넌트
                if (tag == null) tag = new NbtCompound();
                if (ce.customName != null) tag.put("CustomName", org.domi.furnace.server.item.FlatText.toTag(ce.customName));
                org.domi.furnace.server.item.LockCode.save(tag, ce.lock);
                NbtCompound full = ce.saveWithoutMetadata();
                if (full.tags().get("components") instanceof NbtCompound c) tag.putCompound("components", c);
            }
            NbtCompound bukkit = new NbtCompound();
            ce.writeBukkitValues(bukkit);
            if (!bukkit.tags().isEmpty()) {   // 플러그인 영속 데이터(Bukkit TileState PDC)
                if (tag == null) tag = new NbtCompound();
                tag.putCompound(org.domi.furnace.server.block.entity.BlockEntity.BUKKIT_VALUES, bukkit.getCompound(org.domi.furnace.server.block.entity.BlockEntity.BUKKIT_VALUES));
            }
            chests.add(new BlockEntitySnapshot(ce.x & 15, ce.y, ce.z & 15, CHEST_TYPE_ID, tag));
        }
        col.forEachGeneratedBlockEntity((lx, y, lz, nbt) -> generated.add(new BlockEntitySnapshot(lx, y, lz, -1, nbt.copy())));
        List<NbtCompound> entities = new ArrayList<>();
        for (NbtCompound e : col.generatedEntities()) entities.add(e.copy());
        NbtCompound extra = null;
        if (col.extraNbt() != null) {
            extra = new NbtCompound();
            // 예약 목록은 저장할 때마다 새로 만들어 넣고 고치지 않으므로(ChunkLevel.saveChunkTicks) 베끼지 않는다 — 예약 100개면 NBT 객체가 수백 개다
            for (var e : col.extraNbt().tags().entrySet()) {
                extra.tags().put(e.getKey(), org.domi.furnace.server.block.ChunkLevel.isTickList(e.getKey()) ? e.getValue()
                        : org.domi.furnace.server.net.io.nbt.NbtList.copyValue(e.getValue()));
            }
        }
        var customBlocks = col.customBlocksNbt(chunkX, chunkZ);
        if (customBlocks != null) {   // 사용자 블록 표시는 청크 영속 데이터의 한 키로(Paper 도 ChunkBukkitValues 를 그대로 보존한다)
            if (extra == null) extra = new NbtCompound();
            NbtCompound pdc = extra.tags().get(CUSTOM_BLOCKS_PDC) instanceof NbtCompound c ? c : new NbtCompound();
            pdc.putList(CUSTOM_BLOCKS_KEY, customBlocks);
            extra.putCompound(CUSTOM_BLOCKS_PDC, pdc);
        }
        if (!col.structures().isEmpty()) {
            if (extra == null) extra = new NbtCompound();
            extra.putCompound("structures", col.structures().toNbt());
        }
        SaveData save = new SaveData(col.minY(), col.oceanFloorHeightmap(), base.noLeavesHeightmap,
                generated, entities, extra, col.inhabitedTime());
        return new ChunkSnapshot(chunkX, chunkZ, base.heightmap, base.worldSurfaceHeightmap, base.noLeavesHeightmap, base.sections, chests, save, base.light);
    }

    /** 저장 전 내부 꼴: Compound{ Items: List<Compound>{Slot,Id,Count,components?} }, 빈 체스트면 null(=updateTag 없음). */
    private static NbtCompound chestTag(ItemStack[] items) {
        NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
        for (int i = 0; i < items.length; i++) {
            ItemStack s = items[i];
            if (s == null || s.isEmpty()) continue;
            NbtCompound entry = new NbtCompound();
            entry.putByte("Slot", (byte) i);
            entry.putInt("Id", s.itemId());
            entry.putInt("Count", s.count());
            NbtCompound components = org.domi.furnace.server.item.ItemNbt.write(s.patch());
            if (components != null) entry.putCompound(org.domi.furnace.server.item.ItemNbt.KEY, components);
            list.add(entry);
        }
        if (list.size() == 0) return null;
        NbtCompound tag = new NbtCompound();
        tag.putList("Items", list);
        return tag;
    }

    /** 모두 0·모두 15 인 빛 층의 공유 사본(C-5). 스냅샷 빛 배열은 읽기 전용이라 여러 스냅샷이 같이 가리켜도 된다 — 고치지 않는다. */
    private static final byte[] ZERO_LAYER = new byte[2048], FULL_LAYER = new byte[2048];
    static {
        java.util.Arrays.fill(FULL_LAYER, (byte) 0xFF);
    }

    private static Light copyLight(ChunkColumn col) {
        var l = col.light();
        if (l == null) return null;
        int n = l.sections;
        byte[][] sky = new byte[n][], block = new byte[n][];
        for (int i = 0; i < n; i++) {
            sky[i] = l.skyFrozen(i) ? l.skyCopy(i) : copyLayer(l.sky(i));
            block[i] = l.blockFrozen(i) ? l.blockCopy(i) : copyLayer(l.block(i));
        }
        return new Light(sky, block);
    }

    /** 균일한 층(0 또는 0xFF)이면 공유 사본, 아니면 복제. 내용은 언제나 원본과 같다. */
    static byte[] copyLayer(byte[] a) {
        // 살아 있는 청크의 공유 층(T-012)은 훑지 않고 바로 — 내용이 같은 스냅샷 공유 사본으로
        if (org.domi.furnace.server.light.ChunkLight.isKnownZero(a)) return ZERO_LAYER;
        if (org.domi.furnace.server.light.ChunkLight.isKnownFull(a)) return FULL_LAYER;
        if (a.length == 2048) {
            byte first = a[0];
            if (first == 0 || first == (byte) 0xFF) {
                int i = 1;
                while (i < 2048 && a[i] == first) i++;
                if (i == 2048) return first == 0 ? ZERO_LAYER : FULL_LAYER;
            }
        }
        return a.clone();
    }
}
