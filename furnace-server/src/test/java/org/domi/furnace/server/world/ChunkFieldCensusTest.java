// N2b 필드 전수 시험(설계 3.4·R1·R9): 플러그인이 섹션을 통째로 바꾸면(N2b 들여오기) 블록에서 파생된 Furnace 전용 캐시를 하나도 빠짐없이
// 버려야 한다. ChunkColumn·ChunkSection·ChunkLight 의 필드를 리플렉션으로 모두 나열해 아래 분류표와 맞춘다 — 새 필드가 생기면
// 이 시험이 실패하므로, 만든 사람이 "블록에서 파생되는가, 들여오기가 다루는가"를 정해 표에 넣어야 한다. 표에만 있고 사라진 필드도 실패.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.server.light.ChunkLight;
import org.junit.jupiter.api.Test;

class ChunkFieldCensusTest {

    /** 들여오기(N2b-4 importSection)에서의 처리. */
    enum Kind {
        /** 상수·정적 표·모양(높이·섹션 수) — 블록 내용과 무관. */
        FIXED,
        /** 블록·바이옴 내용 자체 — 들여오기가 거울에서 옮겨 쓴다. */
        CONTENT,
        /** Furnace 전용 블록 파생 캐시 — 들여오기가 반드시 버리거나 다시 만든다(빠뜨리면 바닐라와 조용히 다름, R1). */
        FURNACE_CACHE,
        /** 하이트맵 — 바닐라는 원시 쓰기 뒤 낡은 값을 둔다. 고정 하이트맵 모드(설계 3.5)가 다룬다. */
        HEIGHTMAP,
        /** 바닐라에도 있는 파생 상태(빛·하늘빛 원천·블록 엔티티) — 바닐라처럼 플러그인 몫, 들여오기가 고치지 않는다(설계 2장). */
        VANILLA_DERIVED,
        /** 바닐라 섹션 개수 셋(nonEmpty·tickingBlock·tickingFluid) — 원시 쓰기·필드 대입 뒤 블록과 어긋날 수 있는 바닐라 상태라 들여오기는 다시 세지 말고 거울 섹션의 필드를 옮긴다. */
        VANILLA_COUNTS,
        /** 블록에서 파생되지 않는 상태(저장 표시·월드젠 단계·엔티티·POI 원본·보내기 대기 등). */
        UNRELATED,
    }

    private static final Map<String, Kind> COLUMN = new TreeMap<>(Map.ofEntries(
        // 상수·정적 표
        e("SECTION_COUNT", Kind.FIXED), e("MIN_Y", Kind.FIXED), e("MAX_Y", Kind.FIXED),
        e("DEFAULT_BIOME_DIRECT_BITS", Kind.FIXED), e("UNSET_HEIGHT", Kind.FIXED),
        e("HAS_BE", Kind.FIXED), e("TOP_MB_NO_LEAVES", Kind.FIXED), e("TOP_MB", Kind.FIXED),
        e("TOP_OCEAN_FLOOR", Kind.FIXED), e("TOP_WORLD_SURFACE", Kind.FIXED),
        e("WS", Kind.FIXED), e("OF", Kind.FIXED), e("MB", Kind.FIXED), e("MBNL", Kind.FIXED), e("leavesTable", Kind.FIXED), e("motionBlockingTable", Kind.FIXED),
        e("blocksMotionTable", Kind.FIXED), e("hasFluidTable", Kind.FIXED), e("fluidRegistry", Kind.FIXED),
        e("minY", Kind.FIXED), e("sectionCount", Kind.FIXED), e("heightmapBits", Kind.FIXED),
        // 내용
        e("sections", Kind.CONTENT),
        // 하이트맵 다섯을 이어 둔 배열과 그 압축본(SURFACE·MOTION_BLOCKING 는 라이브, OCEAN_FLOOR·MOTION_BLOCKING 은 칸별 UNSET 지연 — 고정 모드 대상,
        // SURFACE_WG·WG_OCEAN_FLOOR 는 월드젠 뒤 안 바뀜)
        e("heights", Kind.HEIGHTMAP), e("packedHeights", Kind.HEIGHTMAP),
        e("SURFACE", Kind.FIXED), e("SURFACE_WG", Kind.FIXED), e("OCEAN_FLOOR", Kind.FIXED), e("WG_OCEAN_FLOOR", Kind.FIXED),
        e("MOTION_BLOCKING", Kind.FIXED), e("HEIGHTS", Kind.FIXED),
        // 고정 하이트맵(N2b-2): 원시 쓰기·setRawData 뒤 바닐라처럼 낡은 값을 든다 — 들여오기도 블록에서 다시 만들지 않는다
        e("fixedHeights", Kind.HEIGHTMAP),
        // 월드젠 하이트맵(얼린 뒤엔 바뀌지 않음 — 바닐라 WG 하이트맵도 생성 뒤 갱신 안 함)
        e("wgHeightmapsFrozen", Kind.UNRELATED),
        // 디버그 구독에 마지막으로 보낸 값 — 블록에서 파생되지 않고 틱마다 다시 견준다
        e("debugCache", Kind.UNRELATED),
        // Furnace 전용 캐시 — touch() 가 버리는 것들과 섹션 공유·무작위 틱 마스크
        e("modCount", Kind.FURNACE_CACHE), e("cachedSerializedBody", Kind.FURNACE_CACHE), e("cachedBodyLooks", Kind.FURNACE_CACHE),
        e("antiXray", Kind.FURNACE_CACHE), e("bodyUsed", Kind.FURNACE_CACHE),
        e("inflightSerializedBody", Kind.FURNACE_CACHE), e("cachedMotionBlockingHeightmap", Kind.FURNACE_CACHE),
        e("cachedWorldSurfaceHeightmap", Kind.FURNACE_CACHE), e("cachedSnapshot", Kind.FURNACE_CACHE),
        e("sharedSections", Kind.FURNACE_CACHE), e("randomTickMask", Kind.FURNACE_CACHE),
        // 무작위 틱 덩어리 비트: 구역의 블록에서 파생 — replaceBlocks 의 countsUnknown 이 모름으로 되돌린다(ChunkColumnImportSectionTest)
        e("tickCells", Kind.FURNACE_CACHE), e("tickCellsKnown", Kind.FURNACE_CACHE),
        // 공개 스냅샷(N2b-3): 재사용 판정이 modCount·섹션 정체성·섹션 판 번호라 들여오기는 touch()·섹션 판 올림을 빠뜨리면 안 된다
        e("readView", Kind.FURNACE_CACHE),
        e("viewHolder", Kind.UNRELATED), e("viewTouched", Kind.UNRELATED), e("viewRequested", Kind.UNRELATED),
        e("viewIdle", Kind.UNRELATED), e("viewVersion", Kind.UNRELATED), e("VIEW_HOLDER", Kind.FIXED), e("VIEW_REQUESTED", Kind.FIXED),
        // 미리 저장하며 덮은 앞의 저장본(디스크 내용) — 저장이 지나가면 버린다. 지금 블록에서 파생되지 않는다
        e("idleUndo", Kind.UNRELATED),
        // 만진 청크를 다시 미리 저장할 수 있는 때(시각) — 블록에서 파생되지 않는다
        e("touchSaveAfter", Kind.UNRELATED),
        // 거울 대기 상태(N2b-4) — 블록에서 파생되지 않는다. importedUnsaved 는 D3 경고 표시(저장하면 내린다)
        e("mirrorPending", Kind.UNRELATED), e("mirrorHeld", Kind.UNRELATED), e("mirrorSyncing", Kind.UNRELATED),
        e("importedUnsaved", Kind.UNRELATED), e("MIRROR_PENDING", Kind.FIXED), e("mirrorOps", Kind.FIXED),   // mirrorOps: 다리가 꽂는 거울 훅(3단계)
        // 바닐라에도 있는 파생 상태
        e("blockEntities", Kind.VANILLA_DERIVED), e("light", Kind.VANILLA_DERIVED),
        // 블록과 무관
        e("dirty", Kind.UNRELATED), e("generatedBlockEntities", Kind.UNRELATED), e("postProcessMarks", Kind.UNRELATED),
        e("generatedFluidTicks", Kind.UNRELATED), e("generatedBlockTicks", Kind.UNRELATED), e("generatedEntities", Kind.UNRELATED), e("freshlyGenerated", Kind.UNRELATED), e("spawnRandom", Kind.UNRELATED),
        // 생성 중 훅이 바꿔 넣은 바이옴 id(T-217) — 장식 단계 바이옴 집합에만 쓰는 생성 표시
        e("newlyCreated", Kind.UNRELATED), e("populateEventPending", Kind.UNRELATED), e("bodyWaits", Kind.UNRELATED), e("lightWaits", Kind.UNRELATED),
        e("lightWaitTick", Kind.UNRELATED), e("lightPrecomputed", Kind.UNRELATED), e("lightStored", Kind.UNRELATED),
        e("lightStaleSeq", Kind.UNRELATED), e("listenerRegistries", Kind.UNRELATED), e("extraNbt", Kind.UNRELATED),
        e("inhabitedTime", Kind.UNRELATED), e("poiNbt", Kind.UNRELATED), e("poi", Kind.UNRELATED),
        e("structures", Kind.UNRELATED), e("foreignEntities", Kind.UNRELATED), e("entitiesOnDisk", Kind.UNRELATED),
        e("entitiesLoaded", Kind.UNRELATED), e("pendingEntityLoad", Kind.UNRELATED), e("loadToken", Kind.UNRELATED),
        // 사용자 블록 표시(저장 대상, 블록에서 파생 안 됨) — 칸 상태가 바뀌면 setBlock·원시 쓰기·들여오기가 그 칸 표시를 지운다
        e("customBlocks", Kind.UNRELATED),
        // 메모리가 모자랄 때 "지난번 본 뒤 안 바뀌었는가" 를 재는 수정 카운터 사본 — 들여오기가 modCount 를 올리면 저절로 다시 기다린다
        e("idleMod", Kind.UNRELATED)));

    private static final Map<String, Kind> SECTION = new TreeMap<>(Map.ofEntries(
        e("AIR", Kind.FIXED), e("DEFAULT_DIRECT_BITS", Kind.FIXED),
        e("DEFAULT_BIOME_DIRECT_BITS", Kind.FIXED), e("randomTicking", Kind.FIXED), e("fluidPresent", Kind.FIXED), e("fluidLava", Kind.FIXED),
        e("blocks", Kind.CONTENT), e("biomes", Kind.CONTENT),
        // 개수·평평한 사본은 블록에서 파생 — 들여오기가 다시 센다(nonAirCount 는 바닐라 개수와 다른 Furnace 정의다, VanillaSectionOracleTest)
        e("nonAirCount", Kind.FURNACE_CACHE), e("UNKNOWN", Kind.FIXED),
        // 바닐라 개수 셋(N2b-2): 원시 쓰기·필드 대입 뒤 블록과 어긋날 수 있다 — 들여오기는 거울 섹션의 개수 필드를 옮긴다(다시 세지 않음)
        e("nonEmpty", Kind.VANILLA_COUNTS), e("tickingCount", Kind.VANILLA_COUNTS), e("fluidCount", Kind.VANILLA_COUNTS),
        e("scratch", Kind.FURNACE_CACHE),
        // 공개 스냅샷의 섹션 재사용 판정(N2b-3) — 들여오기가 섹션 내용을 갈면 반드시 올린다
        e("version", Kind.FURNACE_CACHE),
        // 폭발이 읽는 공기 아님 비트 — 만든 때의 version 과 다르면 다시 만든다(들여오기는 version 을 올리므로 저절로 버려진다)
        e("nonAirBits", Kind.FURNACE_CACHE), e("nonAirBitsVersion", Kind.FURNACE_CACHE),
        // 충돌 훑기의 "칸 밖으로 나가는 모양이 있을 수 있는가" 답 — 만든 때의 version 을 함께 담아 들여오기가 version 을 올리면 버려진다(ChunkColumnImportSectionTest)
        e("overhang", Kind.FURNACE_CACHE),
        // 길찾기의 "옆에 있으면 위험한 블록이 있을 수 있는가" 답 — overhang 과 같은 꼴(ChunkColumnImportSectionTest)
        e("danger", Kind.FURNACE_CACHE),
        // 컬럼 소속·빛 작업 얼림 — 섹션을 갈아 끼울 때 attach/detach·ownSection 규칙을 따라야 한다
        e("owner", Kind.FURNACE_CACHE), e("ownerIndex", Kind.FURNACE_CACHE), e("lightFrozen", Kind.FURNACE_CACHE),
        // 얼림 수의 원자 접근 손잡이(T-197 — 다른 스레드가 녹인다)
        e("LIGHT_FROZEN", Kind.FIXED)));

    private static final Map<String, Kind> LIGHT = new TreeMap<>(Map.ofEntries(
        e("MIN_SECTION", Kind.FIXED), e("SECTIONS", Kind.FIXED), e("minSection", Kind.FIXED), e("sections", Kind.FIXED),
        e("minY", Kind.FIXED), e("maxY", Kind.FIXED), e("noBlocker", Kind.FIXED), e("LAYER_BYTES", Kind.FIXED), e("ZERO", Kind.FIXED), e("FULL", Kind.FIXED),
        // 빛 배열·하늘빛 원천은 바닐라 DataLayer·ChunkSkyLightSources 와 같은 파생 상태 — 바닐라처럼 낡은 채로 둔다(D2 추천 A)
        e("sky", Kind.VANILLA_DERIVED), e("block", Kind.VANILLA_DERIVED), e("lowestSource", Kind.VANILLA_DERIVED),
        e("lightEnabled", Kind.UNRELATED),
        // 빛 작업 쓰기 사본 관리(T-064)
        e("base", Kind.UNRELATED), e("OWN_SKY", Kind.FIXED), e("OWN_BLOCK", Kind.FIXED), e("VIEW_SKY", Kind.FIXED), e("VIEW_BLOCK", Kind.FIXED),
        // 압축된 층을 풀어 끼우는 원자 접근 손잡이(압축본은 sky·block 칸에 든다 — 들여오기가 층을 통째로 갈면 함께 사라진다)
        e("LAYER", Kind.FIXED),
        // 층마다의 표시: 사본이 바꿔 가진 층, 공개 스냅샷과 나눠 쓰는 층(T-205) — 쓸 때 사본을 뜨게 할 뿐, adoptLayersFrom 이 뒤쪽을 지운다
        e("marks", Kind.UNRELATED),
        // 디스크에서 읽고 올리기 전까지만 켜져 있는 표시(Paper 가 쓴 빛)
        e("foreign", Kind.UNRELATED)));

    private static Map.Entry<String, Kind> e(String k, Kind v) { return Map.entry(k, v); }

    @Test
    void chunkColumnFieldsAreClassified() { check(ChunkColumn.class, COLUMN); }

    @Test
    void chunkSectionFieldsAreClassified() { check(ChunkSection.class, SECTION); }

    @Test
    void chunkLightFieldsAreClassified() { check(ChunkLight.class, LIGHT); }

    private static void check(Class<?> c, Map<String, Kind> table) {
        List<String> unknown = new ArrayList<>(), gone = new ArrayList<>();
        Map<String, Field> actual = new TreeMap<>();
        for (Field f : c.getDeclaredFields()) {
            if (f.isSynthetic()) continue;   // $assertionsDisabled·자코코 등
            actual.put(f.getName(), f);
        }
        for (String name : actual.keySet()) if (!table.containsKey(name)) unknown.add(name);
        for (String name : table.keySet()) if (!actual.containsKey(name)) gone.add(name);
        assertTrue(unknown.isEmpty(), c.getSimpleName() + " 에 분류 안 된 필드 " + unknown
            + " — 블록 내용에서 파생되면 N2b 들여오기(importSection)가 버리거나 다시 만들게 하고 ChunkFieldCensusTest 표에 넣을 것");
        assertTrue(gone.isEmpty(), c.getSimpleName() + " 에서 사라진 필드 " + gone + " — 표에서 지울 것");
    }

    @Test
    void cacheListIsNotEmpty() {
        // 분류표가 형식만 남지 않게: 지금 확인된 Furnace 전용 캐시가 표에 있는가
        assertEquals(Kind.FURNACE_CACHE, COLUMN.get("cachedSerializedBody"));
        assertEquals(Kind.FURNACE_CACHE, SECTION.get("nonAirCount"));
        assertEquals(Kind.VANILLA_COUNTS, SECTION.get("nonEmpty"));
    }
}
