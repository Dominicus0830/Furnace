package org.domi.furnace.api.internal;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.world.World;

/**
 * <b>호환 어댑터 전용</b>: 바닐라 레벨·레벨 데이터에 붙은 작은 자리들(청크마다의 예약 틱, 구역마다의 게임 이벤트 듣는 이, 예약 함수, 떠돌이 상인 값,
 * 난이도 잠금, 드래곤 전투 저장 값). 불안정. {@code …Now} 는 그 청크를 가진 region 스레드에서만(아니면 ThreadOwnershipException), 나머지는 아무 스레드.
 */
public interface LevelInternals {

    /**
     * 예약 틱 하나. type 은 블록이면 그 블록의 기본 상태 번호, 유체면 유체 종류 0..4({@link ChunkInternals#EFFECT_SCHEDULE_FLUID_TICK} 과 같다),
     * delay 는 남은 틱(지난 예약이면 0 이하), order 는 레벨 순번.
     */
    record ChunkTick(int x, int y, int z, int type, long delay, int priority, long order) {}

    /** 그 청크의 블록(fluid 면 유체) 예약 틱 — 바닐라 LevelChunkTicks 큐의 배열 순서(저장 순서). 로드돼 있지 않으면 빈 목록. */
    List<ChunkTick> chunkTicksNow(World world, int chunkX, int chunkZ, boolean fluid);

    /** 그 청크의 예약 가운데 술어가 참인 것을 버리고 개수를 돌려준다(바닐라 LevelChunkTicks.removeIf). */
    int removeChunkTicksNow(World world, int chunkX, int chunkZ, boolean fluid, Predicate<ChunkTick> remove);

    /**
     * 게임 이벤트 듣는 이(바닐라 GameEventListener). 플러그인 것은 호환 계층이 구현하고, 서버 것(스컬크·알레이·워든)은 서버가 이 꼴로 감싸 준다.
     * equals 는 듣는 이가 같은지로 답한다(바닐라 목록이 equals 로 지운다).
     */
    interface GameEventTap {
        /** 지금 위치 {x, y, z}. 사라졌으면 null. */
        double[] position();

        int radius();

        /** 바닐라 DeliveryMode.BY_DISTANCE — 가까운 것부터 모아 부른다. */
        boolean byDistance();

        /** 이벤트 이름("minecraft:step"), 일어난 자리, 원인 엔티티(없으면 null), 영향받은 블록 상태(없으면 -1). */
        boolean handle(String event, double x, double y, double z, Entity source, int state);
    }

    /** 그 청크 구역(16칸)에 듣는 이를 넣거나(add) 뺀다. 넣은 이는 청크가 내려가면 함께 사라진다(바닐라). 로드돼 있지 않으면 거짓. */
    boolean gameEventTapNow(World world, int chunkX, int sectionY, int chunkZ, GameEventTap tap, boolean add);

    /** 그 구역에서 듣는 이 모두(서버 것 포함, 넣은 순서). 플러그인이 넣은 것은 넣은 그 객체다. */
    List<GameEventTap> gameEventTapsNow(World world, int chunkX, int sectionY, int chunkZ);

    /** /schedule 의 예약 하나: 이름, 실행할 게임 시각, 태그의 함수들인가, 함수(태그) id. */
    record ScheduledCall(String name, long time, boolean tag, String id) {}

    /** 서버의 예약 함수(실행 순서). */
    List<ScheduledCall> scheduledCalls();

    /** 예약을 넣는다 — 같은 (이름, 시각)이 있으면 그대로 둔다(바닐라 TimerQueue.schedule). */
    void scheduleCall(ScheduledCall call);

    /** 그 이름의 예약을 모두 지우고 개수를 돌려준다. */
    int removeScheduledCalls(String name);

    /** 떠돌이 상인 저장 값. traderId 는 없으면 null. */
    record TraderValues(int spawnDelay, int spawnChance, UUID traderId) {}

    /** 그 월드의 떠돌이 상인 값. 상인이 오지 않는 월드(주 오버월드가 아닌 곳)는 null. */
    TraderValues wanderingTrader(World world);

    /** 떠돌이 상인 값을 바꾼다. 상인이 오지 않는 월드면 거짓. */
    boolean setWanderingTrader(World world, TraderValues values);

    /** 그 월드 level.dat 의 난이도 잠금을 바꾸고 접속자에게 알린다. 잠금을 저장하지 않는 월드(네더·엔드)면 거짓. */
    boolean setDifficultyLocked(World world, boolean locked);

    /** 그 월드의 비·천둥을 바꾼다(null 이면 그대로). cause 는 날씨 이벤트에 실을 까닭(WeatherChangeEvent.Cause 이름). */
    void changeWeather(World world, Boolean raining, Boolean thundering, String cause);

    /** 비·천둥의 세기(0~1)를 곧바로 정한다(음수면 그대로). 다음 틱부터 서버 날씨가 이 값에서 이어 간다. */
    void weatherStrength(World world, float rain, float thunder);

    /** 플레이어 없는 월드가 엔티티 틱을 쉬기까지 세는 수를 0 으로. */
    void resetEmptyTime(World world);

    /** 이 월드 시계의 날씨를 한 틱 진행하고 접속자에게 알린다(서버 틱의 날씨 단계). 하늘빛이 없거나 오버월드의 시계를 함께 쓰는 월드면 아무 일도 하지 않는다. */
    void advanceWeather(World world);

    /**
     * 이 월드의 시간을 한 틱 진행한다(gameTime + 1 → 예약된 함수 → doDaylightCycle 이면 dayTime + 1). 오버월드의 시계를 함께 쓰는 월드면 아무 일도
     * 하지 않는다. 예약된 함수는 명령 차례에서 돈다.
     */
    void advanceTime(World world);

    /** 이 차원의 특수 스포너(팬텀·순찰·고양이·포위·상인)를 한 틱 돌린다. 스포너가 없는 차원이면 아무 일도 하지 않는다. */
    void tickDimensionSpawners(World world, boolean spawnMonsters, boolean spawnAnimals);

    /** 기다리는 블록 이벤트를 처리한다. 부른 스레드가 가진 region 은 그 자리에서, 나머지는 그 region 의 다음 차례에. */
    void runBlockEvents(World world);

    /** 부른 스레드가 지금 이 월드의 틱을 돌고 있는가. */
    boolean tickingHere(World world);

    /**
     * 그 월드의 region 을 모두 이 스레드가 갖게 한다(빌림 — 바쁜 region 은 틱이 끝나기를 기다린다). 월드 전체를 더해 바로 돌려주는 Bukkit 읽기용.
     * 비동기 스레드처럼 region 을 가질 수 없는 곳이면 거짓(그 스레드는 Future 를 기다릴 수 있다).
     */
    boolean claimWorld(World world);

    /**
     * 그 월드에 로드된 청크마다 {x, z, 단계}(이어 붙인 배열, 단계는 {@link ChunkInternals#fullChunkStatusNow} 와 같은 번호). region 마다 그 region 에서 읽는다 —
     * 부른 스레드가 다 갖고 있으면({@link #claimWorld}) 끝난 Future 다.
     */
    java.util.concurrent.CompletableFuture<int[]> chunkStages(World world);

    /** 마지막으로 저장한 드래곤 전투 값(바닐라 EndDragonFight.Data 의 NBT). 전투가 없는 월드면 null. */
    NbtCompound savedDragonFight(World world);
}
