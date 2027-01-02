// /execute E2 단계(if|unless entity·block·blocks·biome·loaded·dimension·predicate·items)의 참/거짓·반전·개수·메시지,
// 포크와의 상호작용(as 뒤에서 소스가 걸러지는지), 조회성 조건이 region 을 만들지 않는지.
package org.domi.furnace.server.command.exec;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.LiteralArgumentBuilder;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.Dimensions;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExecuteE2Test {

    private static final DimensionType NETHER = new DimensionType("minecraft:the_nether", "minecraft:the_nether", -64, 384, 384,
            false, true, true, false, 8.0, 18000L, false, true, true, NoiseWorldSource.Dimension.NETHER);

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    ChunkColumn column;
    Cow[] cows;
    DataPackManager packs;
    final List<CommandSource> probed = Collections.synchronizedList(new ArrayList<>());
    final List<String> messages = Collections.synchronizedList(new ArrayList<>());

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        column = core.world().awaitChunk(new ChunkPos(0, 0));
        cows = DeferredResultTest.spawnCows(core, 2);
        core.addConsoleListener(t -> messages.add(t.getString()));
        var reg = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        World nether = new World(NETHER, new SuperflatWorldSource(reg, 0), new org.domi.furnace.server.net.ChunkWorkerPool(1), sched, 1, 4, 1, 2, 2,
                reg.directBits(), 7, TestServers.ioPool(), TestServers.ioPool());
        Dimensions dims = new Dimensions();
        dims.register(core.world());
        dims.register(nether);
        core.dimensions(dims);
        core.commands().getDispatcher().register(LiteralArgumentBuilder.<CommandSource>literal("probe").executes(c -> {
            probed.add(c.getSource());
            return 1;
        }));
        inRegion(() -> {
            cows[0].addTag("a");
            cows[1].addTag("b");
        });
    }

    @AfterEach
    void tearDown() {
        sched.close();
        if (packs != null) packs.close();
    }

    private <T> T inRegion(java.util.function.Supplier<T> task) {
        return core.world().submitAtChunk(new ChunkPos(0, 0), r -> task.get()).orTimeout(10, TimeUnit.SECONDS).join();
    }

    private void inRegion(Runnable task) { inRegion(() -> { task.run(); return null; }); }

    private CommandResult run(String command) {
        messages.clear();
        return core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).orTimeout(20, TimeUnit.SECONDS).join();
    }

    private void set(int x, int y, int z, String block) {
        int state = B.defaultState(block);
        inRegion(() -> column.setBlock(x, y, z, state));
    }

    private void loadPacks(String predicateName, String predicateJson) throws IOException {
        Path vanilla = tmp.resolve("vanilla");
        Files.createDirectories(vanilla.resolve("data/minecraft/tags/item"));
        Files.writeString(vanilla.resolve("data/minecraft/tags/item/x.json"), "{\"values\":[]}");
        // 가짜 바닐라 팩에는 시험이 묻는 블록 태그만 둔다(태그는 이제 데이터 팩 표를 따르므로 jar 의 바닐라 표로 채워 주지 않는다)
        Files.createDirectories(vanilla.resolve("data/minecraft/tags/block"));
        Files.writeString(vanilla.resolve("data/minecraft/tags/block/guarded_by_piglins.json"), "{\"values\":[\"minecraft:chest\"]}");
        Path pack = tmp.resolve("datapacks/mine");
        Files.createDirectories(pack.resolve("data/test/predicate"));
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"t\",\"pack_format\":48}}");
        Files.writeString(pack.resolve("data/test/predicate/" + predicateName + ".json"), predicateJson);
        Files.createDirectories(pack.resolve("data/test/loot_table"));
        Files.writeString(pack.resolve("data/test/loot_table/chest.json"), "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:stone\","
                + "\"functions\":[{\"function\":\"minecraft:set_count\",\"count\":5}]}]}]}");
        packs = DataPackManager.start(vanilla, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true, false,
                org.domi.furnace.server.world.GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        core.dataPacks(packs);
    }

    // ---------------------------------------------------------------- entity

    @Test
    void entityTerminalCountsMatchesAndUnlessInvertsWithFailCount() {
        CommandResult r = run("execute if entity @e[type=cow]");
        assertEquals(new CommandResult(true, 2, 1), r, "if entity 의 결과는 일치 수");
        assertEquals(List.of("Test passed. Count: 2"), messages);
        r = run("execute if entity @e[type=cow,tag=none]");
        assertEquals(new CommandResult(false, 0, 1), r);
        assertEquals(List.of("Test failed"), messages);
        r = run("execute unless entity @e[type=cow,tag=none]");
        assertEquals(new CommandResult(true, 1, 1), r);
        assertEquals(List.of("Test passed"), messages);
        r = run("execute unless entity @e[type=cow]");
        assertEquals(new CommandResult(false, 0, 1), r);
        assertEquals(List.of("Test failed. Count: 2"), messages, "unless 가 실패하면 일치 수를 알린다");
    }

    @Test
    void entityForkKeepsOrDropsTheSource() {
        CommandResult r = run("execute if entity @e[tag=a] run tag @e[tag=b] add hit");
        assertEquals(1, r.callbacks());
        assertTrue(inRegion(() -> cows[1].getTags().contains("hit")));
        assertEquals(CommandResult.NONE, run("execute if entity @e[tag=none] run tag @e[tag=b] add miss"));
        assertFalse(inRegion(() -> cows[1].getTags().contains("miss")));
        assertEquals(1, run("execute unless entity @e[tag=none] run probe").callbacks());
        assertEquals(CommandResult.NONE, run("execute unless entity @e[tag=a] run probe"));
    }

    @Test
    void conditionsFilterForkedSourcesPerEntity() {
        // as 가 소 둘로 포크하고, 각 소스에서 @s[tag=a] 가 하나만 남긴다
        CommandResult r = run("execute as @e[type=cow] if entity @s[tag=a] run tag @s add only");
        assertEquals(1, r.callbacks());
        assertTrue(inRegion(() -> cows[0].getTags().contains("only")));
        assertFalse(inRegion(() -> cows[1].getTags().contains("only")));
        // unless 는 반대쪽만 남긴다
        assertEquals(1, run("execute as @e[type=cow] unless entity @s[tag=a] run tag @s add other").callbacks());
        assertTrue(inRegion(() -> cows[1].getTags().contains("other")));
        // 조건을 여러 번 이으면 모두 통과해야 한다
        assertEquals(1, run("execute as @e[type=cow] if entity @s[tag=a] unless entity @s[tag=b] if dimension minecraft:overworld run probe").callbacks());
    }

    // ---------------------------------------------------------------- block / loaded / dimension

    @Test
    void blockMatchesStateInOwningRegionAndReportsUnloadedAndOutOfWorld() {
        set(3, -60, 3, "minecraft:stone");
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 3 -60 3 minecraft:stone"));
        assertEquals(List.of("Test passed"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 3 -60 3 minecraft:dirt"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless block 3 -60 3 minecraft:dirt"));
        assertEquals(new CommandResult(false, 0, 1), run("execute unless block 3 -60 3 minecraft:stone"));
        assertEquals(1, run("execute if block 3 -60 3 minecraft:stone run probe").callbacks());
        assertEquals(CommandResult.NONE, run("execute if block 3 -60 3 minecraft:dirt run probe"));
        // 상대 좌표는 소스 위치 기준
        assertEquals(1, run("execute positioned 3 -61 3 if block ~ ~1 ~ minecraft:stone run probe").callbacks());

        int before = core.world().regionCount();
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 1000000 0 1000000 minecraft:stone"));
        assertEquals(List.of("That position is not loaded"), messages);
        assertEquals(CommandResult.NONE, run("execute unless block 1000000 0 1000000 minecraft:stone run probe"), "로드 안 된 칸은 unless 도 참이 아니라 오류");
        assertEquals(before, core.world().regionCount(), "조회성 조건이 region 을 만들었다");
        // 청크는 로드돼 있지만 월드 높이 밖
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 3 5000 3 minecraft:stone"));
        assertEquals(List.of("That position is out of this world!"), messages);
    }

    @Test
    void blockNbtMatchesBlockEntityPartiallyLikeVanilla() {
        run("setblock 5 -60 5 minecraft:chest{CustomName:'\"Box\"'}");
        run("item replace block 5 -60 5 container.2 with minecraft:stone 3");
        // 바닐라: saveWithFullMetadata 와 부분 일치 — 내용이 맞으면 통과
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 5 -60 5 minecraft:chest{CustomName:'\"Box\"'}"));
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 5 -60 5 minecraft:chest{Items:[{Slot:2b,id:\"minecraft:stone\"}]}"));
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 5 -60 5 #minecraft:guarded_by_piglins{Items:[{count:3}]}"));
        // id·x·y·z 도 비교 대상(full metadata)
        assertEquals(new CommandResult(true, 1, 1), run("execute if block 5 -60 5 minecraft:chest{id:\"minecraft:chest\",x:5,y:-60,z:5}"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 5 -60 5 minecraft:chest{x:6}"));
        assertEquals(1, run("execute if block 5 -60 5 minecraft:chest{} run probe").callbacks());
        // 내용이 다르면 실패, unless 는 반대
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 5 -60 5 minecraft:chest{Items:[{count:4}]}"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless block 5 -60 5 minecraft:chest{CustomName:'\"Other\"'}"));
        // 블록 엔티티가 없는 블록에 NBT 를 걸면 (빈 {} 라도) 실패
        set(7, -60, 5, "minecraft:stone");
        assertEquals(new CommandResult(false, 0, 1), run("execute if block 7 -60 5 minecraft:stone{}"));
    }

    @Test
    void loadedAndDimensionAreBooleans() {
        // 바닐라 ENTITY_TICKING: 플레이어도 forceload 도 없으면 로드돼 있어도 거짓
        assertEquals(new CommandResult(false, 0, 1), run("execute if loaded 0 0 0"));
        assertEquals(1, run("forceload add 0 0").callbacks());
        // 바닐라처럼 강제 티켓(수준 31)이 둘레 2칸을 다 올린 뒤에야 ENTITY_TICKING 이 된다 — 명령 직후가 아니라 몇 틱 뒤
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
        while (!run("execute if loaded 0 0 0").success() && System.nanoTime() < deadline) {
            try { Thread.sleep(20); } catch (InterruptedException e) { throw new AssertionError(e); }
        }
        int before = core.world().regionCount();
        assertEquals(new CommandResult(true, 1, 1), run("execute if loaded 0 0 0"));
        assertEquals(new CommandResult(false, 0, 1), run("execute unless loaded 0 0 0"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if loaded 1000000 0 1000000"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless loaded 1000000 0 1000000"));
        assertEquals(CommandResult.NONE, run("execute if loaded 1000000 0 1000000 run probe"));
        assertEquals(before, core.world().regionCount(), "if loaded 가 region 을 만들었다");

        assertEquals(new CommandResult(true, 1, 1), run("execute if dimension minecraft:overworld"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if dimension minecraft:the_nether"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless dimension minecraft:the_nether"));
        assertEquals(1, run("execute in minecraft:the_nether if dimension minecraft:the_nether run probe").callbacks());
        assertEquals("minecraft:the_nether", probed.get(probed.size() - 1).level().dimension());
    }

    // ---------------------------------------------------------------- blocks

    @Test
    void blocksCountsMatchedCellsAndMaskedSkipsAir() {
        for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++) {
            set(x, -60, z, "minecraft:stone");
            set(x + 6, -60, z, "minecraft:stone");
        }
        // 2x1x2 영역 4칸, 같은 모양의 사본
        assertEquals(new CommandResult(true, 4, 1), run("execute if blocks 2 -60 2 3 -60 3 8 -60 2 all"));
        assertEquals(List.of("Test passed. Count: 4"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute unless blocks 2 -60 2 3 -60 3 8 -60 2 all"));
        assertEquals(List.of("Test failed. Count: 4"), messages);
        // 사본 한 칸을 바꾸면 불일치
        set(9, -60, 3, "minecraft:dirt");
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 2 -60 2 3 -60 3 8 -60 2 all"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless blocks 2 -60 2 3 -60 3 8 -60 2 all"));
        assertEquals(CommandResult.NONE, run("execute if blocks 2 -60 2 3 -60 3 8 -60 2 all run probe"));
        assertEquals(1, run("execute unless blocks 2 -60 2 3 -60 3 8 -60 2 all run probe").callbacks());
        // masked: 원본이 공기인 칸은 건너뛴다 — 위쪽 줄(y=-59)은 원본 전부 공기라 0칸이 일치(0 도 "있음")
        assertEquals(new CommandResult(true, 0, 1), run("execute if blocks 2 -59 2 3 -59 3 8 -59 2 masked"));
        assertEquals(List.of("Test passed. Count: 0"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute unless blocks 2 -59 2 3 -59 3 8 -59 2 masked"));
        assertEquals(List.of("Test failed. Count: 0"), messages);
        // 사본의 흙 한 칸: masked 에서도 원본(돌)이 공기가 아니므로 불일치
        assertEquals(CommandResult.NONE, run("execute if blocks 2 -60 2 3 -60 3 8 -60 2 masked run probe"));
        // 영역이 겹쳐도 읽기만 하므로 자기 자신과는 항상 일치
        assertEquals(new CommandResult(true, 4, 1), run("execute if blocks 2 -60 2 3 -60 3 2 -60 2 all"));
    }

    @Test
    void blocksRejectsTooBigAndUnloadedAreas() {
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 0 -64 0 15 100 15 0 -64 0 all"));
        assertEquals(List.of("Too many blocks in the specified area (maximum 32768, but specified 42240)"), messages);
        int before = core.world().regionCount();
        // 대상이 다른 region/미로드 청크
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 0 -60 0 1 -60 1 160 -60 160 all"));
        assertEquals(List.of("That position is not loaded"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 1000000 0 1000000 1000001 0 1000001 0 -60 0 all"));
        assertEquals(before, core.world().regionCount(), "if blocks 가 region 을 만들었다");
    }

    @Test
    void blocksWithStartInAnotherRegionIsUnloaded() throws Exception {
        core.world().awaitChunk(new ChunkPos(200, 200));   // 멀리 떨어진 두 번째 region
        int before = core.world().regionCount();
        // 시작 영역은 (200,200) region, 대상은 (0,0) region — 한 region 에 같이 로드돼 있지 않다
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 3200 -60 3200 3201 -60 3201 0 -60 0 all"));
        assertEquals(List.of("That position is not loaded"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute if blocks 0 -60 0 1 -60 1 3200 -60 3200 all"));
        assertEquals(before, core.world().regionCount());
    }

    // ---------------------------------------------------------------- biome

    @Test
    void biomeComparesWithTheBiomeAtThePosition() throws Exception {
        loadPacks("always", "{\"condition\":\"minecraft:random_chance\",\"chance\":1.0}");
        var names = packs.loot().registries().entries("minecraft:worldgen/biome");
        assertFalse(names.isEmpty());
        long seed = core.biomeZoomSeed();
        int[] q = org.domi.furnace.server.world.BiomeZoom.quart(seed, 3, -60, 3);
        int id = inRegion(() -> core.world().regionizer().ownerOf(0, 0).biomeIdAtQuart(q[0], q[1], q[2]));
        assertTrue(id >= 0, "시험 청크에 바이옴이 있어야 한다");
        String here = names.get(id);
        String other = names.stream().filter(n -> !n.equals(here)).findFirst().orElseThrow();
        assertEquals(new CommandResult(true, 1, 1), run("execute if biome 3 -60 3 " + here));
        assertEquals(new CommandResult(false, 0, 1), run("execute if biome 3 -60 3 " + other));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless biome 3 -60 3 " + other));
        assertEquals(CommandResult.NONE, run("execute if biome 3 -60 3 " + other + " run probe"));
        int before = core.world().regionCount();
        assertEquals(new CommandResult(false, 0, 1), run("execute if biome 1000000 0 1000000 " + here));
        assertEquals(before, core.world().regionCount());
        // 바닐라는 파싱 때 위치가 붙은 오류 — 명령이 실행되지 않는다
        assertEquals(CommandResult.NONE, run("execute if biome 3 -60 3 minecraft:not_a_biome"));
        assertTrue(messages.stream().anyMatch(m -> m.contains("minecraft:not_a_biome")) && messages.stream().anyMatch(m -> m.contains("<--[HERE]")), messages.toString());
        assertEquals(CommandResult.NONE, run("execute if biome 3 -60 3 #minecraft:not_a_tag run probe"));
        assertTrue(messages.stream().anyMatch(m -> m.contains("minecraft:not_a_tag")), messages.toString());
    }

    // ---------------------------------------------------------------- predicate

    /** 조건은 팀·효과·NBT 까지 본다(사본이 그 값을 빠뜨리지 않는다). */
    @Test
    void predicateSeesTeamAndNbtOfTheEntity() throws Exception {
        loadPacks("red", "{\"condition\":\"minecraft:entity_properties\",\"entity\":\"this\",\"predicate\":{\"team\":\"red\",\"nbt\":\"{Tags:[a]}\"}}");
        run("team add red");
        run("team join red @e[type=cow]");
        assertEquals(1, run("execute as @e[type=cow] if predicate test:red run probe").callbacks());
    }

    @Test
    void predicateEvaluatesRegisteredAndInlineConditions() throws Exception {
        loadPacks("always", "{\"condition\":\"minecraft:random_chance\",\"chance\":1.0}");
        assertEquals(new CommandResult(true, 1, 1), run("execute if predicate test:always"));
        assertEquals(new CommandResult(false, 0, 1), run("execute unless predicate test:always"));
        assertEquals(new CommandResult(true, 1, 1), run("execute if predicate {condition:\"minecraft:inverted\",term:{condition:\"minecraft:random_chance\",chance:0.0}}"));
        assertEquals(CommandResult.NONE, run("execute if predicate {condition:\"minecraft:random_chance\",chance:0.0} run probe"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if predicate test:missing"));
        // 소스 엔티티는 this_entity: entity_properties 의 type 으로 판정
        String isCow = "{condition:\"minecraft:entity_properties\",entity:\"this\",predicate:{type:\"minecraft:cow\"}}";
        assertEquals(2, run("execute as @e[type=cow] if predicate " + isCow + " run probe").callbacks());
        assertEquals(CommandResult.NONE, run("execute as @e[type=cow] unless predicate " + isCow + " run probe"));
    }

    @Test
    void predicateLocationConditionsReadBiomeAndBlockInTheOwningRegion() throws Exception {
        loadPacks("always", "{\"condition\":\"minecraft:random_chance\",\"chance\":1.0}");
        set(3, -60, 3, "minecraft:stone");
        var names = packs.loot().registries().entries("minecraft:worldgen/biome");
        int[] q = org.domi.furnace.server.world.BiomeZoom.quart(core.biomeZoomSeed(), 3, -60, 3);
        String here = names.get(inRegion(() -> core.world().regionizer().ownerOf(0, 0).biomeIdAtQuart(q[0], q[1], q[2])));
        String other = names.stream().filter(n -> !n.equals(here)).findFirst().orElseThrow();
        String inBiome = "{condition:\"minecraft:location_check\",predicate:{biomes:\"%s\"}}";
        String isStone = "{condition:\"minecraft:location_check\",predicate:{block:{blocks:\"minecraft:stone\"}}}";
        assertEquals(new CommandResult(true, 1, 1), run("execute positioned 3.5 -60 3.5 if predicate " + inBiome.formatted(here)));
        assertEquals(new CommandResult(false, 0, 1), run("execute positioned 3.5 -60 3.5 if predicate " + inBiome.formatted(other)));
        assertEquals(new CommandResult(true, 1, 1), run("execute positioned 3.5 -60 3.5 unless predicate " + inBiome.formatted(other)));
        assertEquals(new CommandResult(false, 0, 1), run("execute positioned 3.5 -60 3.5 unless predicate " + inBiome.formatted(here)));
        assertEquals(new CommandResult(true, 1, 1), run("execute positioned 3.5 -60 3.5 if predicate " + isStone));
        assertEquals(new CommandResult(false, 0, 1), run("execute positioned 3.5 -59 3.5 if predicate " + isStone));
        assertEquals(new CommandResult(true, 1, 1), run("execute positioned 3.5 -59 3.5 unless predicate " + isStone));
        // 주인 region 이 없는 곳은 region 을 만들지 않고 위치 조건이 거짓
        int before = core.world().regionCount();
        assertEquals(new CommandResult(false, 0, 1), run("execute positioned 1000000.5 -60 1000000.5 if predicate " + isStone));
        assertEquals(before, core.world().regionCount());
        // this_entity 의 위치 조건(entity_properties.location)도 같은 경로
        String cowHere = "{condition:\"minecraft:entity_properties\",entity:\"this\",predicate:{location:{block:{blocks:\"minecraft:stone\"}}}}";
        inRegion(() -> cows[0].moveTo(3.5, -60, 3.5, 0, 0));
        assertEquals(1, run("execute as @e[tag=a] at @s if predicate " + cowHere + " run probe").callbacks());
    }

    // ---------------------------------------------------------------- items

    @Test
    void itemsEntitySumsMatchingSlots() {
        assertEquals(1, run("item replace entity @e[tag=a] weapon.mainhand with minecraft:stone 5").callbacks());
        assertEquals(new CommandResult(true, 5, 1), run("execute if items entity @e[tag=a] weapon.mainhand minecraft:stone"));
        assertEquals(List.of("Test passed. Count: 5"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute if items entity @e[tag=a] weapon.mainhand minecraft:dirt"));
        assertEquals(new CommandResult(false, 0, 1), run("execute unless items entity @e[tag=a] weapon.mainhand minecraft:stone"));
        assertEquals(List.of("Test failed. Count: 5"), messages);
        assertEquals(new CommandResult(true, 1, 1), run("execute unless items entity @e[tag=b] weapon.mainhand minecraft:stone"));
        assertEquals(1, run("execute as @e[type=cow] if items entity @s weapon.mainhand minecraft:stone run probe").callbacks());
        // 대상이 없으면 오류(getEntities)
        assertEquals(new CommandResult(false, 0, 1), run("execute if items entity @e[tag=none] weapon.mainhand *"));
        assertEquals(List.of("No entity was found"), messages);
    }

    @Test
    void itemsBlockCountsChestSlotsAndUnpacksLootTable() throws Exception {
        loadPacks("always", "{\"condition\":\"minecraft:random_chance\",\"chance\":1.0}");
        assertEquals(1, run("setblock 5 -60 5 minecraft:chest").callbacks());
        assertEquals(1, run("item replace block 5 -60 5 container.0 with minecraft:stone 3").callbacks());
        assertEquals(1, run("item replace block 5 -60 5 container.4 with minecraft:stone 4").callbacks());
        assertEquals(new CommandResult(true, 7, 1), run("execute if items block 5 -60 5 container.* minecraft:stone"));
        assertEquals(new CommandResult(true, 3, 1), run("execute if items block 5 -60 5 container.0 minecraft:stone"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if items block 5 -60 5 container.1 minecraft:stone"));
        assertEquals(new CommandResult(false, 0, 1), run("execute if items block 5 -60 5 container.0 minecraft:dirt"));
        assertEquals(new CommandResult(false, 0, 1), run("execute unless items block 5 -60 5 container.0 minecraft:stone"));
        assertEquals(List.of("Test failed. Count: 3"), messages);
        // 범위 밖 칸(상자는 27칸)은 건너뛴다
        assertEquals(new CommandResult(true, 7, 1), run("execute if items block 5 -60 5 container.* minecraft:stone"));
        // 전리품 표가 걸린 상자: 조회가 풀어서 센다
        run("setblock 12 -60 5 minecraft:chest");
        inRegion(() -> ((org.domi.furnace.server.block.entity.ContainerBlockEntity) column.blockEntityAt(12, -60, 5)).lootTable = "test:chest");
        assertEquals(new CommandResult(true, 5, 1), run("execute if items block 12 -60 5 container.* minecraft:stone"));
    }

    @Test
    void blocksComparesBlockEntitiesByTypeAndContents() {
        run("setblock 5 -60 5 minecraft:chest");
        run("setblock 9 -60 5 minecraft:chest");
        run("item replace block 5 -60 5 container.2 with minecraft:stone 3");
        run("item replace block 9 -60 5 container.2 with minecraft:stone 3");
        // 좌표가 다른 같은 내용의 상자 둘은 일치해야 한다(id·x·y·z 는 비교하지 않는다)
        assertEquals(new CommandResult(true, 1, 1), run("execute if blocks 5 -60 5 5 -60 5 9 -60 5 all"));
        run("item replace block 9 -60 5 container.2 with minecraft:stone 4");
        assertEquals(CommandResult.NONE, run("execute if blocks 5 -60 5 5 -60 5 9 -60 5 all run probe"));
        assertEquals(new CommandResult(true, 1, 1), run("execute unless blocks 5 -60 5 5 -60 5 9 -60 5 all"));
        // 블록 엔티티가 없는 쪽과는 불일치
        run("setblock 9 -60 5 minecraft:chest");
        run("item replace block 9 -60 5 container.2 with minecraft:stone 3");
        run("setblock 5 -60 5 minecraft:stone");
        run("setblock 9 -60 5 minecraft:stone");
        assertEquals(new CommandResult(true, 1, 1), run("execute if blocks 5 -60 5 5 -60 5 9 -60 5 all"));
    }

    @Test
    void itemsBlockRequiresAContainer() {
        set(5, -60, 5, "minecraft:stone");
        int before = core.world().regionCount();
        assertEquals(new CommandResult(false, 0, 1), run("execute if items block 5 -60 5 container.0 *"));
        assertEquals(List.of("Source position 5, -60, 5 is not a container"), messages);
        assertEquals(new CommandResult(false, 0, 1), run("execute if items block 1000000 0 1000000 container.0 *"));
        assertEquals(before, core.world().regionCount());
    }
}
