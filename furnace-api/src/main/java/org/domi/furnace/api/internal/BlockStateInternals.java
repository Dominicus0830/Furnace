// 블록 상태 속성 다리(N2b-6). 호환 계층의 NMS BlockState shim 이 바닐라 BlockStateBase 의 캐시값(빛 막는 정도, 모양, 마찰, 저항 등)을 읽는 길이다.
// 값은 서버가 바닐라 1.21.1 에서 뽑아 둔 표 그대로다. 상태 번호는 BlockTypes.stateId 와 같다. 불안정한 내부 다리다(호환 계층 전용).
package org.domi.furnace.api.internal;

/** 상태 번호 단위 블록 속성 표. 모든 값이 고정 표라서 아무 스레드에서 읽을 수 있다. */
public interface BlockStateInternals {

    /** {@link Table#flags} 비트. */
    int CAN_OCCLUDE = 1, SOLID_RENDER = 2, REPLACEABLE = 4, BLOCKS_MOTION = 8, SIGNAL_SOURCE = 16, HAS_BLOCK_ENTITY = 32,
            /** 바닐라 hasAnalogOutputSignal(비교기가 읽는 블록, T-204). */
            ANALOG_OUTPUT = 64,
            /** 바닐라 hasPostProcess(마그마 블록·갈색·빨간 버섯 — Properties.hasPostProcess(Blocks::always), T-204). */
            POST_PROCESS = 128,
            /** 바닐라 useShapeForLightOcclusion(빛 가림에 모양을 쓰는 상태 — 반 블록·계단 등, NMS shim 5d). */
            USE_SHAPE_FOR_LIGHT = 256,
            /** 바닐라 isSolid()(legacySolid — 힘줌 속성이나 충돌 모양 크기로 정해진 값, 서버 상태 표와 같다). */
            LEGACY_SOLID = 512,
            /** 바닐라 hasDynamicShape — 이 상태는 캐시(BlockStateBase.Cache)가 없어 모양·지지·충돌을 세계에 물어 정한다(셜커 상자·움직이는 피스톤 등). */
            DYNAMIC_SHAPE = 1024,
            /** 바닐라 캐시 isCollisionShapeFullBlock(빈 세계 충돌 모양이 꽉 찬 블록). */
            COLLISION_FULL_BLOCK = 2048,
            /** 바닐라 isRedstoneConductor(빈 세계, 원점). */
            REDSTONE_CONDUCTOR = 4096,
            /** 블록 속성 술어 isSuffocating·isViewBlocking·emissiveRendering(빈 세계, 원점 — 서버 질식 판정과 같은 값, 12-05). */
            SUFFOCATING = 8192, VIEW_BLOCKING = 16384, EMISSIVE = 32768;

    /**
     * 상태 번호를 인덱스로 하는 표다(배열 길이는 상태 수).
     * pushReaction 은 바닐라 PushReaction 서수다(NORMAL, DESTROY, BLOCK, IGNORE, PUSH_ONLY).
     * mapColorCols 는 바닐라 MapColor 번호별 RGB 다(번호가 인덱스).
     * destroySpeed·explosionResistance·friction 은 상태가 속한 블록의 값이다.
     * mapColor 는 상태별 RGB 다(바닐라 properties.mapColor.apply(state)).
     */
    record Table(byte[] lightBlock, byte[] lightEmission, byte[] pushReaction, short[] flags, float[] destroySpeed,
                 float[] explosionResistance, float[] friction, int[] mapColor, int[] mapColorCols) {}

    /** 전체 상태 표(처음 한 번 만들어 둔다). */
    Table table();

    /** 그 상태의 바닐라 getShape(빈 세계, 원점) 상자 목록이다. 상자마다 minX,minY,minZ,maxX,maxY,maxZ 를 담는다. 빈 모양이거나 모르는 번호면 길이 0. */
    double[] outlineBoxes(int stateId);

    /** 그 상태의 바닐라 캐시 충돌 모양(빈 세계, 원점, 빈 충돌 문맥) 상자 목록이다. 꼴은 {@link #outlineBoxes} 와 같다. */
    double[] collisionBoxes(int stateId);

    /**
     * 그 상태의 바닐라 캐시 isFaceSturdy(빈 세계) 비트: {@code 1 << (지지 종류 서수 * 6 + 방향 서수)} — 지지 종류는 FULL·CENTER·RIGID,
     * 방향은 Direction.values() 순서.
     */
    int faceSturdyBits(int stateId);

    /** 그 상태의 블록이 바닐라 EntityBlock 이면 블록 엔티티 종류(예 "minecraft:chest"), 아니면 null. 움직이는 피스톤은 종류는 있으나 newBlockEntity 가 null 이다. */
    String blockEntityType(int stateId);

    /**
     * 바닐라 {@code EntityBlock.newBlockEntity(BlockPos.ZERO, state)} 로 갓 만든 블록 엔티티의 saveWithId 꼴이다(종류별 필드와 "id", x·y·z 는 없음).
     * 블록 엔티티를 만들지 않는 블록(EntityBlock 이 아님, 움직이는 피스톤)이면 null. 새 객체. 아무 스레드(월드에 닿지 않는다).
     */
    org.domi.furnace.api.nbt.NbtCompound defaultBlockEntityNbt(int stateId);

    /** 바닐라 PoiTypes 의 관심 지점 종류 하나: 레지스트리 이름(예 "minecraft:home"), 최대 티켓 수, 유효 거리. */
    record PoiTypeRow(String name, int maxTickets, int validRange) {}

    /** 관심 지점 종류 전부, 바닐라 등록 차례(= 레지스트리 번호, NMS shim 5d). */
    java.util.List<PoiTypeRow> poiTypes();

    /** 그 상태가 속한 관심 지점 종류의 번호({@link #poiTypes()} 의 인덱스), 없으면 -1(바닐라 PoiTypes.forState). */
    int poiType(int stateId);

    /** 그 상태의 블록 속성(바닐라 BlockBehaviour 필드 hasCollision — Properties.noCollision 이 아니면 참). 모르는 번호면 거짓. 고정 표. */
    boolean blockHasCollision(int stateId);

    /** 바닐라 BlockBehaviour.speedFactor(블록 속성). 모르는 번호면 1. */
    float blockSpeedFactor(int stateId);

    /** 바닐라 BlockBehaviour.explosionResistance(그 상태가 속한 블록의 지금 값). 모르는 번호면 0. */
    float blockExplosionResistance(int stateId);

    /** 플러그인이 바닐라 필드를 리플렉션으로 바꿀 때(BedWars 의 TNT 저항 유리): 그 블록의 폭발 저항을 바꾼다. 모르는 번호면 아무것도 안 한다. */
    void setBlockExplosionResistance(int stateId, float value);

    /** 바닐라 BlockBehaviour.jumpFactor(블록 속성). 모르는 번호면 1. */
    float blockJumpFactor(int stateId);

    /** 바닐라 BlockBehaviour.dynamicShape(블록 속성). 모르는 번호면 거짓. */
    boolean blockDynamicShape(int stateId);

    /** 바닐라 BlockBehaviour.isRandomlyTicking(블록 속성 randomTicks 로 정한 필드). 모르는 번호면 거짓. */
    boolean blockRandomTicksProperty(int stateId);

    /** 바닐라 BlockStateBase.ignitedByLava(블록 속성). 모르는 번호면 거짓. */
    boolean blockIgnitedByLava(int stateId);

    /** 그 상태의 블록 드롭 표 이름(바닐라 BlockBehaviour.drops 의 위치, 없음은 minecraft:empty). 모르는 번호면 null. 고정 표. */
    String blockLootTable(int stateId);

    /**
     * 그 상태의 블록 정의 인자(바닐라 블록 정의 보고서의 값 — potted·fluid 등). 없거나 모르는 번호면 null. 고정 표.
     * 이름에 {@code /} 가 있으면 묶음 안으로 들어간다({@code base_state/Name}). 목록은 0부터 센 번호로({@code suspicious_stew_effects/0/id}).
     */
    String blockParam(int stateId, String name);

    /** 바닐라 {@code RedStoneWireBlock.shouldSignal}: 이 스레드에서 레드스톤 가루가 신호를 내는가. */
    boolean wireShouldSignal();

    void wireShouldSignal(boolean value);

    /**
     * 그 상태의 블록 소리 종류(바닐라 BlockBehaviour.soundType — 블록 속성의 sound, 상태와 무관): {@code "크기 높이 부수기 걸음 놓기 맞기 떨어짐"}
     * (소리 이름은 minecraft: 포함). 모르는 번호면 null. 고정 표.
     */
    default String blockSoundType(int stateId) { return null; }

    /**
     * 그 상태 블록의 생성 가능 판정 꼴(바닐라 Properties.isValidSpawn 술어): {@code never}·{@code always}·{@code ocelot_parrot}(나뭇잎)·
     * {@code polar_bear}(얼음)·{@code fire_immune}(마그마)·{@code default}(위 면이 단단하고 빛 14 미만). 모르는 번호면 null. 고정 표.
     */
    default String blockSpawnRule(int stateId) { return null; }

    /** 그 상태 블록의 소리 블록 악기(바닐라 Properties.instrument — NoteBlockInstrument 이름, 대문자). 모르는 번호면 null. 고정 표. */
    default String blockInstrument(int stateId) { return null; }

    /** 그 상태 블록의 어긋남 꼴(바닐라 Properties.offsetType — 꽃·풀·대나무 …): {@code none}·{@code xz}·{@code xyz}. 모르는 번호면 null. 고정 표. */
    default String blockOffsetType(int stateId) { return null; }

    /** 그 상태 블록의 바닐라 Properties 힘줌: 비트 1 = forceSolidOn, 비트 2 = forceSolidOff. 모르는 번호면 0. 고정 표. */
    default int blockForceSolid(int stateId) { return 0; }

    /** 그 상태 블록의 바닐라 Properties.spawnTerrainParticles. 모르는 번호면 참. 고정 표. */
    default boolean blockTerrainParticles(int stateId) { return true; }

    /** 바닐라 FireBlock.igniteOdds(ignite)·burnOdds 의 그 블록 값(표에 없으면 0). 모르는 번호면 0. 고정 표. */
    int blockFireOdds(int stateId, boolean ignite);

    /** 바닐라 캐시 isFaceSturdy(dir, type): dir 은 바닐라 Direction 서수(아래·위·북·남·서·동), type 은 SupportType 서수(FULL·CENTER·RIGID). 모르는 번호면 거짓. */
    boolean faceSturdy(int stateId, int dir, int type);

    /** 바닐라 캐시 isCollisionShapeFullBlock(충돌 모양이 꽉 찬 블록인가). 모르는 번호면 거짓. */
    boolean collisionShapeFullBlock(int stateId);
}
