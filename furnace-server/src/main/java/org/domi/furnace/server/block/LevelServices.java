// 블록 레벨이 서버에서 가져다 쓰는 것(게임룰·난이도·보더·날씨·시간·플레이어 방송). ServerCore 가 World 에 설치한다.
package org.domi.furnace.server.block;

import org.domi.furnace.api.text.Text;
import java.util.function.Consumer;
import org.domi.furnace.server.entity.Player;

public interface LevelServices {
    boolean gameRule(String name);

    int gameRuleInt(String name);

    int difficulty();

    /** 서버 설정 pvp(server.properties). 서버 없이 쓰는 레벨은 켜짐. */
    default boolean pvp() { return true; }

    /** 엑스레이 막기를 지나치는 권한(Paper paper.antixray.bypass)이 있는가. 권한이 없는 서버(시험)는 거짓. */
    default boolean antiXrayBypass(Player p) { return false; }

    /** 이 레벨의 플러그인 켬·끔 값(허공 피해 등). 월드가 없으면 기본값. */
    default org.domi.furnace.server.world.WorldToggles toggles() { return org.domi.furnace.server.world.WorldToggles.NONE; }

    /** 이 월드의 furnace.yml 값(미리 푼 한 벌). 월드가 없으면 기본값. */
    default org.domi.furnace.server.config.game.GameValues game() { return org.domi.furnace.server.config.game.GameValues.DEFAULT; }

    /** 디버그 구독자. 서버 없이 쓰는 레벨은 null. */
    default org.domi.furnace.server.debug.DebugSubscribers debugSubscribers() { return null; }

    /** 서버 점수판(팀 충돌 규칙 조회용). 서버 없이 쓰는 레벨은 null. */
    default org.domi.furnace.server.scores.Scoreboard scoreboard() { return null; }

    /** 월드 기본 게임 모드(level.dat GameType)가 모험인가 — adjustSpawnLocation 이 모험이면 흩뿌리지 않는다. */
    default boolean worldAdventure() { return false; }

    boolean withinBorder(int x, int z);

    /** 보더 {minX, minZ, maxX, maxZ}(기본은 최대 크기). */
    default double[] borderBounds() { return new double[] {-2.9999984E7, -2.9999984E7, 2.9999984E7, 2.9999984E7}; }

    /** 그 차원 레벨의 보더 {minX, minZ, maxX, maxZ}(바닐라 server.getLevel(key).getWorldBorder()). 모르는 차원·서버 없는 레벨은 이 레벨 것. */
    default double[] borderBoundsOf(String dimension) { return borderBounds(); }

    /** 그 차원 레벨의 furnace.yml 값. 모르는 차원·서버 없는 레벨은 이 레벨 것. */
    default org.domi.furnace.server.config.game.GameValues gameOf(String dimension) { return game(); }

    /** 그 차원 레벨의 차원 타입. 기본 차원이 아닌데 모르는 이름이면 null. */
    default org.domi.furnace.server.world.DimensionType dimensionTypeOf(String dimension) { return org.domi.furnace.server.world.DimensionType.byLevelKey(dimension); }

    boolean isRaining();

    boolean isThundering();

    /** Level.getRainLevel(1.0F)(0..1, 날씨가 바뀔 때 서서히 변한다). */
    default float rainLevel() { return isRaining() ? 1f : 0f; }

    /** Level.getRainLevel(delta)(틱 사이 보간). 하늘빛 없는 차원은 0. 시계가 없는 서비스는 delta 를 무시한다. */
    default float rainLevel(float delta) { return rainLevel(); }

    /** Level.getThunderLevel(delta) = 천둥 세기 보간 × 비 세기 보간. */
    default float thunderLevel(float delta) { return thunderLevel(); }

    /** 천둥 세기(비 세기를 곱하기 전, 0..1). */
    default float thunderLevel() { return isThundering() ? 1f : 0f; }

    long dayTime();

    long gameTime();

    /**
     * 바닐라 Level.skyDarken 칸 — ServerLevel.tick 이 날씨 진행 뒤·시간 진행 전에 한 번 정해 두고 그 틱 내내(그 뒤 다음 틱까지) 같은 값.
     * 저장 칸이 없는 구현은 -1(부르는 쪽이 그때그때 계산).
     */
    default int skyDarken() { return -1; }

    String dimension();

    boolean ultraWarm();

    /** DimensionType.hasSkyLight. */
    default boolean hasSkyLight() { return true; }

    /** 빛 계산 풀(T-064, furnace.properties light.async). null 이면 끔 — region 스레드가 틱 끝에 그 자리에서 계산한다(기본). */
    default java.util.concurrent.Executor lightExecutor() { return org.domi.furnace.server.config.LightSettings.executorIfEnabled(); }

    /** 이 레벨의 차원 타입(높이·천장·좌표 비). 기본: 차원 키가 바닐라 세 차원이면 그 타입, 아니면 오버월드. */
    default org.domi.furnace.server.world.DimensionType dimensionType() {
        var t = org.domi.furnace.server.world.DimensionType.byLevelKey(dimension());
        return t != null ? t : org.domi.furnace.server.world.DimensionType.OVERWORLD;
    }

    /** server.properties max-chained-neighbor-updates. */
    int maxChainedNeighborUpdates();

    /**
     * 같은 차원의 플레이어 목록(바닐라 {@code level.players()}): 죽고 20틱이 지났거나 엔드 크레딧을 보는 플레이어는 빠진다(엔티티가 제거됐다).
     * 잠 비율·사라짐·스폰·근접 조회·입자·폭발 같은 "레벨 안 엔티티" 판정용.
     */
    void forEachPlayer(Consumer<Player> c);

    /**
     * 같은 차원에 접속한 플레이어 전원(바닐라 {@code PlayerList.broadcast} 가 보는 서버 전체 목록에서 차원이 같은 것) — 죽음 화면·크레딧 중인
     * 플레이어 포함. 소리·레벨 이벤트·블록 이벤트 방송용. 기본은 {@link #forEachPlayer} 와 같다(제거 개념이 없는 구현).
     */
    default void forEachConnectedPlayer(Consumer<Player> c) { forEachPlayer(c); }

    /** 차원과 무관하게 서버에 접속한 플레이어 전원(바닐라 {@code PlayerList.getPlayers}). 월드가 하나뿐인 구현은 그 월드의 목록이다. */
    default void forEachServerPlayer(Consumer<Player> c) { forEachConnectedPlayer(c); }

    /** 어느 레벨에 있든 접속해 있는 그 UUID 의 플레이어. 없으면 null. 서버 없이 쓰는 레벨은 이 레벨에서만 찾는다. */
    default Player onlinePlayer(java.util.UUID id) {
        Player[] found = new Player[1];
        forEachConnectedPlayer(p -> { if (id.equals(p.uuid())) found[0] = p; });
        return found[0];
    }

    /**
     * forEachPlayer 와 같은 플레이어·같은 순서를 근접 색인으로 거를 수 있는 목록(실서버 월드). null 이면 근접 조회도 forEachPlayer 를
     * 모두 훑는다. forEachPlayer 를 바꿔 쓰는 구현은 이것을 그와 맞게 주거나 null 로 둬야 한다(Delegating 은 넘기지 않는다).
     */
    default org.domi.furnace.server.world.PlayerRoster.Level playerIndex() { return null; }

    /** MinecraftServer.getLevel(key): 이 서버가 띄운 다른 차원의 레벨. 띄우지 않았으면 null(바닐라도 null 이면 포털이 아무것도 안 한다). */
    default ChunkLevel otherLevel(String dimension) { return null; }

    /**
     * 다른 region 스레드 소유의 차원으로 옮기는 서버 쪽 경로(없으면 null — 시험 레벨은 otherLevel 로 같은 스레드에서 옮긴다).
     */
    default DimensionTravel dimensionTravel() { return null; }

    /** 차원 이동 경로(World 가 구현). */
    interface DimensionTravel {
        /** MinecraftServer.isLevelEnabled + 그 차원을 띄웠는가. */
        boolean isLevelEnabled(String dimension);

        /** 종료 저장 기준점(World.holdForShutdown) 뒤 참: 새 차원·region 사이 이동을 시작하지 않는다(엔티티는 제자리에 남는다). */
        default boolean frozen() { return false; }

        /** 원천 레벨 스레드에서 엔티티가 떠나기 직전(차원·관문 이동 공통). 도착·되돌림 작업을 넣은 뒤 {@link #settled} 와 짝을 이룬다. */
        default void departing() {}

        /** 떠난 이동이 도착했거나 되돌림 작업을 넣었다(아무 스레드). */
        default void settled() {}

        /**
         * 목적 차원에서 plan.complete 로 목적지를 확정하고 arrive(목적 레벨, 목적지)를 목적 레벨 스레드에서 부른다.
         * 목적 차원이 없거나 목적지가 없으면 arrive(null, null) — 부르는 쪽이 되돌린다. 어느 스레드에서 불러도 된다.
         */
        void travel(org.domi.furnace.server.entity.PortalTravel plan,
                    java.util.function.BiConsumer<ChunkLevel, org.domi.furnace.server.entity.TeleportTransition> arrive);

        /** 원천 레벨 스레드에서: 되돌릴 때 그 칸 주인 region 에서 task(그 레벨). */
        void runAtSource(int blockX, int blockZ, java.util.function.Consumer<ChunkLevel> task);

        /**
         * 이 차원(원천 레벨과 같은 차원)에서: (centerX, centerZ) 둘레 createRadius 블록 안 청크를 생성해서라도 올리고, 그 청크들이
         * 한 region 에 모이면 그 region 스레드에서 task(레벨). 청크를 준비하지 못하면 task(null). 어느 스레드에서 불러도 된다.
         */
        default void withLoadedChunks(int centerX, int centerZ, int createRadius, java.util.function.Consumer<ChunkLevel> task) { task.accept(null); }

        /** 넘어가기 전에 목적 쪽 청크만 미리 올려 둔다(플레이어가 지옥문에서 기다리는 동안). 목적지는 정하지 않는다. 어느 스레드든. */
        default void prewarm(org.domi.furnace.server.entity.PortalTravel plan) {}

        /**
         * 탈것과 함께 포털을 건너는 승객 플레이어(바닐라 changeDimension 이 승객마다 부르는 passenger.changeDimension)를 원천 region 에서 뗀다.
         * 원천 레벨 스레드에서, 탈것에서 내린 뒤 부른다. 뗐으면 참 — 그러면 arrivePassenger 또는 returnPassenger 가 꼭 한 번 불린다.
         * 거짓이면(그 플레이어가 이 스레드 region 에 없다) 내려놓기만 한다.
         */
        default boolean departPassenger(Player p) { return false; }

        /**
         * 목적 레벨 스레드에서: 뗀 승객 플레이어를 탈것과 같은 목적지 t 로 보내고(다른 차원이면 ServerPlayer.changeDimension, 같은 레벨이면
         * connection.teleport), 목적 region 에 편입되면 vehicle 에 startRiding(vehicle, true) 로 다시 태운다. vehicle 이 null 이면 태우지 않는다.
         */
        default void arrivePassenger(Player p, ChunkLevel target, org.domi.furnace.server.entity.TeleportTransition t,
                                     org.domi.furnace.server.entity.Entity vehicle) {}

        /** 원천 레벨 스레드에서: 목적지가 없어 되돌릴 때 뗀 승객 플레이어를 제자리 region 에 되돌리고 vehicle(되살린 탈것)에 다시 태운다. */
        default void returnPassenger(Player p, ChunkLevel source, org.domi.furnace.server.entity.Entity vehicle) {}
    }

    /** 그 칸의 바이옴(Level.getBiome — 확대 지터 포함)이 태그에 드는가. 모르면 거짓. */
    default boolean biomeIs(int x, int y, int z, String tag) { return false; }

    /**
     * 블록 전리품(Block.getDrops — BLOCK 문맥): 그 전리품 표를 origin·tool·block_state·this_entity·explosion_radius 로 평가한다.
     * entity 는 Player(없으면 null), explosionRadius 가 null 이면 폭발 아님. 데이터 팩이 없으면 빈 목록.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> blockDrops(String lootTable, int state, double x, double y, double z,
            org.domi.furnace.server.entity.ItemStack tool, Object entity, Float explosionRadius, java.util.Map<String, Object> blockEntity) { return java.util.List.of(); }

    /**
     * 엔티티 사망 전리품(LivingEntity.dropFromLootTable): 표를 this_entity·origin·damage_source·attacking_entity·last_damage_player 로 평가.
     * source 는 피해 원인(때린 쪽 포함), lastPlayer 는 마지막으로 때린 플레이어(없으면 null). 데이터 팩이 없으면 빈 목록.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z, org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) { return java.util.List.of(); }

    /**
     * 낚시 전리품(FishingHook.retrieve — FISHING 문맥): gameplay/fishing 을 origin·tool·this_entity(낚시찌)·luck 로 평가.
     * 데이터 팩이 없으면 빈 목록.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y,
            double z, org.domi.furnace.server.entity.ItemStack tool, float luck) { return java.util.List.of(); }

    /** 선물 전리품(GIFT 문맥: origin·this_entity). 표의 random_sequence 가 없으면 월드 난수. 데이터 팩이 없으면 빈 목록. */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> giftLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z) { return java.util.List.of(); }

    /** 가위질 전리품(SHEARING 문맥: origin·this_entity·tool). 데이터 팩이 없으면 빈 목록. */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> shearingLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self,
            double x, double y, double z, org.domi.furnace.server.entity.ItemStack tool) { return java.util.List.of(); }

    /**
     * 일반 전리품 평가(시련 방·금고·장비 표): origin·this_entity·luck 로 평가한다. seed != 0 이면 그 시드(Legacy), 아니면 random 이 있으면 그 난수,
     * 아니면 표의 random_sequence/월드 난수. 최대 스택으로 나눈 결과. 데이터 팩이 없으면 빈 목록.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> lootItems(String lootTable, double[] origin,
            org.domi.furnace.server.loot.LootEntity thisEntity, float luck, long seed, org.domi.furnace.server.block.RandomSource random) {
        return java.util.List.of();
    }

    /** 금고 보상: 표를 VAULT 문맥(origin, this_entity, tool=꽂은 열쇠, luck)으로, 표의 random_sequence/월드 난수로 평가한다. */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> vaultLoot(String lootTable, double[] origin,
            org.domi.furnace.server.loot.LootEntity thisEntity, float luck, org.domi.furnace.server.entity.ItemStack tool) {
        return lootItems(lootTable, origin, thisEntity, luck, 0L, null);
    }

    /**
     * 고고학 전리품: 표를 ARCHAEOLOGY 문맥(origin, this_entity=플레이어, tool=솔, luck)과 시드로 평가한다(바닐라 BrushableBlockEntity.unpackLootTable).
     * player 는 Player(없으면 null). 데이터 팩이 없으면 빈 목록.
     */
    default java.util.List<org.domi.furnace.server.entity.ItemStack> archaeologyLoot(String lootTable, long seed, double x, double y, double z,
            Object player, float luck, org.domi.furnace.server.entity.ItemStack tool) { return java.util.List.of(); }

    /**
     * ComponentUtils.updateForEntity(플레이어 소스, 글, 그 플레이어, 0): 서명된 책 쪽 안의 선택자·점수·NBT 글을 값으로 푼다.
     * 풀 수 없는 서버(시험)는 그대로. 풀기 실패는 예외로 끝나는 future.
     */
    default java.util.concurrent.CompletableFuture<Text> resolveBookText(Object player, Text text) {
        return java.util.concurrent.CompletableFuture.completedFuture(text);
    }

    /** Level.getBiome(pos) 의 이름(확대 지터 포함). 모르면 null. */
    default String biomeAt(int x, int y, int z) { return null; }

    /** NaturalSpawner.getRoughBiome: 확대 지터 없이 그 칸이 든 quart 의 바이옴 이름(높이는 월드 안으로 자른다). 기본은 biomeAt. */
    default String roughBiomeAt(int x, int y, int z) { return biomeAt(x, y, z); }

    /** 월드 시드(슬라임 청크 …). */
    default long seed() { return 0L; }

    /** 월드 스폰 지점 {x, y, z}. */
    default int[] sharedSpawnPos() { return new int[] {0, 64, 0}; }

    /** 그 차원의 월드 스폰 지점(엔드 귀환 포털이 목적 월드의 것을 미리 본다). 모르는 차원이면 이 월드 것. */
    default int[] sharedSpawnPosOf(String dimension) { return sharedSpawnPos(); }

    /** 바닐라 Level.getRespawnData: 이 레벨이 보는 월드 스폰(차원까지). */
    default org.domi.furnace.server.world.SpawnPoint respawnPoint() {
        int[] p = sharedSpawnPos();
        return new org.domi.furnace.server.world.SpawnPoint(p[0], p[1], p[2], 0.0f, 0.0f, "minecraft:overworld");
    }

    /** 이 레벨의 엔드 귀환 포털이 보내는 차원(월드 스폰 차원). */
    default String endExitDimension() { return "minecraft:overworld"; }

    /** server.properties spawn-monsters. 동물은 설정이 없어졌고(1.21.2) 플러그인만 끌 수 있다(Bukkit setSpawnFlags). */
    default boolean spawnMonsters() { return true; }

    default boolean spawnAnimals() { return true; }

    /** server.properties simulation-distance. */
    default int simulationDistance() { return 10; }

    /** server.properties player-idle-timeout(분, 0 이면 끔). */
    default int playerIdleTimeoutMinutes() { return 0; }

    /** RandomizableContainer.unpackLootTable(null): 열지 않은 전리품 상자를 채운다(부술 때). 데이터 팩이 없으면 아무것도. */
    default void unpackContainerLoot(Object container) {}

    /** Paper unpackLootTable(player, true) — {@link BlockLevel#unpackContainerLootForced}. */
    default void unpackContainerLootForced(Object container) { unpackContainerLoot(container); }

    /** 서버 레시피 매니저(RecipeManager, 없으면 null) — 화로 굽기 등. */
    default Object recipes() { return null; }

    /** 탐험 지도 만들기 지원(구조물 찾기·바이옴). 월드 생성기가 없으면 null — 지도 거래는 만들어지지 않는다. */
    default org.domi.furnace.server.map.ExplorerMaps.Backend explorerMaps() { return null; }

    /** 데이터 팩 전리품 데이터(인챈트 정의·마법 부여 제공자). 데이터 팩이 없으면 null. */
    default org.domi.furnace.server.loot.LootData loot() { return null; }

    /** server.properties entity-broadcast-range-percentage(엔티티 추적 거리 비율). */
    default int entityBroadcastRangePercentage() { return 100; }

    /** server.properties allow-flight(MinecraftServer.isFlightAllowed) — 참이면 공중에 떠 있어도 비행 킥이 없다. */
    default boolean flightAllowed() { return false; }

    /** ServerTickRateManager.runsNormally — 틱이 멈춘(/tick freeze) 동안은 거짓. 이동 속도 검사가 이때 꺼진다. */
    default boolean tickRunsNormally() { return true; }

    /** 바닐라 기본값이 false 인 참/거짓 게임룰(DEFAULT 가 참으로 답하지 않을 것들). */
    java.util.Set<String> DEFAULT_FALSE_RULES = java.util.Set.of("lavaSourceConversion", "doImmediateRespawn", "doLimitedCrafting",
            "universalAnger", "reducedDebugInfo", "disablePlayerMovementCheck", "disableElytraMovementCheck", "disableRaids", "keepInventory", "tntExplosionDropDecay");

    /** 표지판 클릭 명령(BlockLevel.runSignCommand). player 는 Player(없으면 null). */
    default void runSignCommand(Player player, int x, int y, int z, String command) {}

    /** 면을 아는 표지판 클릭 명령. 플러그인이 취소했으면 false. 기본은 면 없는 쪽으로 넘기고 true. */
    default boolean runSignCommand(Player player, int x, int y, int z, boolean front, String command) {
        runSignCommand(player, x, y, z, command);
        return true;
    }

    /** 표지판 글 풀기(BlockLevel.resolveSignLines). 서버 없는 레벨은 그대로 level 에서 바로. */
    default void resolveSignLines(BlockLevel level, int x, int y, int z, java.util.List<org.domi.furnace.api.text.Text> lines,
                                  java.util.function.BiConsumer<BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
        apply.accept(level, lines);
    }

    /** 독서대가 서명된 책을 풀기(LecternBlockEntity.resolveBook). 서버 없는 레벨은 그대로. 결과는 apply(그 칸의 주인 레벨, 풀린 책)로. */
    default void resolveLecternBook(BlockLevel level, int x, int y, int z, org.domi.furnace.server.entity.ItemStack book,
                                    java.util.function.BiConsumer<BlockLevel, org.domi.furnace.server.entity.ItemStack> apply) {
        apply.accept(level, book);
    }

    /** server.properties enable-command-block(MinecraftServer.isCommandBlockEnabled). 서버 없는 레벨은 꺼짐(바닐라 기본값). */
    default boolean commandBlockEnabled() { return false; }

    /**
     * 명령 블록·명령 블록 수레의 명령 실행: 전역 스레드에서 sink 를 출력 대상(권한 2)으로 돌리고, 명령 컨텍스트가 모두 끝나면
     * (지연 결과 포함) 성공 콜백이 불린 횟수로 done 을 부른다 — done 은 어느 스레드에서든 불릴 수 있다(받는 쪽이 소유 region 으로 넘긴다).
     * 서버 없는 레벨은 아무것도 안 돌리고 0.
     */
    default void runBlockCommand(BlockCommandSink sink, String command, java.util.function.IntConsumer done) { done.accept(0); }

    /** 플러그인 이벤트 입구. 서버 없는 레벨은 아무것도 안 부른다. */
    default org.domi.furnace.server.plugin.GameEvents gameEvents() { return org.domi.furnace.server.plugin.GameEvents.NONE; }

    /** 기본값(서버 없이 쓰는 테스트·도구용). */
    LevelServices DEFAULT = new LevelServices() {
        public boolean gameRule(String name) { return !DEFAULT_FALSE_RULES.contains(name); }
        public int gameRuleInt(String name) {
            return switch (name) {
                case "randomTickSpeed" -> 3;
                case "playersSleepingPercentage" -> 100;
                case "minecartMaxSpeed" -> 8;
                default -> 0;
            };
        }
        public int difficulty() { return 2; }
        public boolean withinBorder(int x, int z) { return true; }
        public boolean isRaining() { return false; }
        public boolean isThundering() { return false; }
        public long dayTime() { return 0; }
        public long gameTime() { return 0; }
        public String dimension() { return "minecraft:overworld"; }
        public boolean ultraWarm() { return false; }
        public int maxChainedNeighborUpdates() { return 1000000; }
        public void forEachPlayer(Consumer<Player> c) {}
    };

    /** 일부만 바꿔 쓰는 위임. */
    class Delegating implements LevelServices {
        private final LevelServices d;

        public Delegating(LevelServices d) { this.d = d; }

        public boolean gameRule(String name) { return d.gameRule(name); }
        public int gameRuleInt(String name) { return d.gameRuleInt(name); }
        public int difficulty() { return d.difficulty(); }
        public boolean pvp() { return d.pvp(); }
        public org.domi.furnace.server.debug.DebugSubscribers debugSubscribers() { return d.debugSubscribers(); }
        public org.domi.furnace.server.world.WorldToggles toggles() { return d.toggles(); }
        public org.domi.furnace.server.config.game.GameValues game() { return d.game(); }
        public org.domi.furnace.server.config.game.GameValues gameOf(String dimension) { return d.gameOf(dimension); }
        public org.domi.furnace.server.plugin.GameEvents gameEvents() { return d.gameEvents(); }
        public org.domi.furnace.server.scores.Scoreboard scoreboard() { return d.scoreboard(); }
        public boolean worldAdventure() { return d.worldAdventure(); }
        public boolean withinBorder(int x, int z) { return d.withinBorder(x, z); }
        public double[] borderBounds() { return d.borderBounds(); }
        public double[] borderBoundsOf(String dimension) { return d.borderBoundsOf(dimension); }
        public org.domi.furnace.server.world.DimensionType dimensionTypeOf(String dimension) { return d.dimensionTypeOf(dimension); }
        public boolean isRaining() { return d.isRaining(); }
        public boolean isThundering() { return d.isThundering(); }
        public float rainLevel() { return d.rainLevel(); }
        public float rainLevel(float delta) { return d.rainLevel(delta); }
        public float thunderLevel(float delta) { return d.thunderLevel(delta); }
        public float thunderLevel() { return d.thunderLevel(); }
        public long dayTime() { return d.dayTime(); }
        public long gameTime() { return d.gameTime(); }
        public String dimension() { return d.dimension(); }
        public boolean ultraWarm() { return d.ultraWarm(); }
        public boolean hasSkyLight() { return d.hasSkyLight(); }
        public java.util.concurrent.Executor lightExecutor() { return d.lightExecutor(); }
        public org.domi.furnace.server.world.DimensionType dimensionType() { return d.dimensionType(); }
        public int maxChainedNeighborUpdates() { return d.maxChainedNeighborUpdates(); }
        public void forEachPlayer(Consumer<Player> c) { d.forEachPlayer(c); }
        public void forEachServerPlayer(Consumer<Player> c) { d.forEachServerPlayer(c); }
        public ChunkLevel otherLevel(String dimension) { return d.otherLevel(dimension); }
        public DimensionTravel dimensionTravel() { return d.dimensionTravel(); }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> blockDrops(String lootTable, int state, double x, double y, double z,
                org.domi.furnace.server.entity.ItemStack tool, Object entity, Float explosionRadius, java.util.Map<String, Object> blockEntity) {
            return d.blockDrops(lootTable, state, x, y, z, tool, entity, explosionRadius, blockEntity);
        }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> entityDrops(String lootTable, org.domi.furnace.server.loot.LootEntity self,
                double x, double y, double z, org.domi.furnace.server.loot.LootDamageSource source, Player lastPlayer, long seed) {
            return d.entityDrops(lootTable, self, x, y, z, source, lastPlayer, seed);
        }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> fishingLoot(org.domi.furnace.server.loot.LootEntity hook, double x, double y,
                double z, org.domi.furnace.server.entity.ItemStack tool, float luck) {
            return d.fishingLoot(hook, x, y, z, tool, luck);
        }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> giftLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self,
                double x, double y, double z) {
            return d.giftLoot(lootTable, self, x, y, z);
        }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> shearingLoot(String lootTable, org.domi.furnace.server.loot.LootEntity self,
                double x, double y, double z, org.domi.furnace.server.entity.ItemStack tool) {
            return d.shearingLoot(lootTable, self, x, y, z, tool);
        }
        public java.util.List<org.domi.furnace.server.entity.ItemStack> lootItems(String lootTable, double[] origin,
                org.domi.furnace.server.loot.LootEntity thisEntity, float luck, long seed, RandomSource random) {
            return d.lootItems(lootTable, origin, thisEntity, luck, seed, random);
        }

        public java.util.List<org.domi.furnace.server.entity.ItemStack> vaultLoot(String lootTable, double[] origin,
                org.domi.furnace.server.loot.LootEntity thisEntity, float luck, org.domi.furnace.server.entity.ItemStack tool) {
            return d.vaultLoot(lootTable, origin, thisEntity, luck, tool);
        }

        public java.util.List<org.domi.furnace.server.entity.ItemStack> archaeologyLoot(String lootTable, long seed, double x, double y, double z,
                Object player, float luck, org.domi.furnace.server.entity.ItemStack tool) {
            return d.archaeologyLoot(lootTable, seed, x, y, z, player, luck, tool);
        }
        public java.util.concurrent.CompletableFuture<Text> resolveBookText(Object player, Text text) { return d.resolveBookText(player, text); }
        public String biomeAt(int x, int y, int z) { return d.biomeAt(x, y, z); }
        public String roughBiomeAt(int x, int y, int z) { return d.roughBiomeAt(x, y, z); }
        public int simulationDistance() { return d.simulationDistance(); }
        public int playerIdleTimeoutMinutes() { return d.playerIdleTimeoutMinutes(); }
        public int entityBroadcastRangePercentage() { return d.entityBroadcastRangePercentage(); }
        public boolean flightAllowed() { return d.flightAllowed(); }
        public boolean antiXrayBypass(Player p) { return d.antiXrayBypass(p); }
        public boolean tickRunsNormally() { return d.tickRunsNormally(); }
        public void unpackContainerLoot(Object container) { d.unpackContainerLoot(container); }
        public void unpackContainerLootForced(Object container) { d.unpackContainerLootForced(container); }
        public Object recipes() { return d.recipes(); }
        public org.domi.furnace.server.loot.LootData loot() { return d.loot(); }
        public boolean biomeIs(int x, int y, int z, String tag) { return d.biomeIs(x, y, z, tag); }
        public long seed() { return d.seed(); }
        public int[] sharedSpawnPos() { return d.sharedSpawnPos(); }
        public int[] sharedSpawnPosOf(String dimension) { return d.sharedSpawnPosOf(dimension); }
        public org.domi.furnace.server.world.SpawnPoint respawnPoint() { return d.respawnPoint(); }
        public String endExitDimension() { return d.endExitDimension(); }
        public boolean spawnMonsters() { return d.spawnMonsters(); }
        public boolean spawnAnimals() { return d.spawnAnimals(); }
        public void runSignCommand(Player player, int x, int y, int z, String command) { d.runSignCommand(player, x, y, z, command); }
        public boolean runSignCommand(Player player, int x, int y, int z, boolean front, String command) { return d.runSignCommand(player, x, y, z, front, command); }
        public void resolveSignLines(BlockLevel level, int x, int y, int z, java.util.List<org.domi.furnace.api.text.Text> lines,
                                     java.util.function.BiConsumer<BlockLevel, java.util.List<org.domi.furnace.api.text.Text>> apply) {
            d.resolveSignLines(level, x, y, z, lines, apply);
        }
        public void resolveLecternBook(BlockLevel level, int x, int y, int z, org.domi.furnace.server.entity.ItemStack book,
                                       java.util.function.BiConsumer<BlockLevel, org.domi.furnace.server.entity.ItemStack> apply) {
            d.resolveLecternBook(level, x, y, z, book, apply);
        }
        public boolean commandBlockEnabled() { return d.commandBlockEnabled(); }
        public void runBlockCommand(BlockCommandSink sink, String command, java.util.function.IntConsumer done) { d.runBlockCommand(sink, command, done); }
    }
}
