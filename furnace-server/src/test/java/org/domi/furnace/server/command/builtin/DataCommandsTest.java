// NBT 경로 파싱·연산, SNBT 명령 파서 오류 키, /data storage 각 모드, storage 파일 왕복, 엔티티 접근자(플레이어 쓰기 금지).
package org.domi.furnace.server.command.builtin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.arguments.NbtPathArgument;
import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.item.Snbt;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtTags;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.CommandStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataCommandsTest {

    @TempDir Path tmp;

    private static NbtCompound nbt(String s) throws CommandSyntaxException { return (NbtCompound) NbtTags.thaw(TagParser.parseTag(s)); }

    private static String key(CommandSyntaxException e) { return e.getRawMessage().translationKey(); }

    private static String w(Object tag) { return Snbt.write(NbtTags.freeze(NbtTags.copy(tag))); }

    // ------------------------------------------------------------------ 파서

    @Test
    void tagParserUsesVanillaErrorKeys() {
        // 1.21.8: 리스트는 종류를 섞을 수 있고, [B; …] 는 접미사 없는 수를 바이트로 읽는다
        assertDoesNotThrow(() -> TagParser.parseTag("{a:[1,2b],b:[B;1,2]}"));
        assertEquals("argument.literal.incorrect", key(assertThrows(CommandSyntaxException.class, () -> TagParser.parseTag("{a:[X;1]}"))));
        assertEquals("snbt.parser.expected_unquoted_string", key(assertThrows(CommandSyntaxException.class, () -> TagParser.parseTag("{a:}"))));
        assertEquals("argument.nbt.trailing", key(assertThrows(CommandSyntaxException.class, () -> TagParser.parseTag("{} x"))));
        assertEquals("argument.nbt.expected.compound", key(assertThrows(CommandSyntaxException.class, () -> TagParser.parseTag("[1]"))));
        assertDoesNotThrow(() -> TagParser.parseTag("{a:[B;1b,2b],b:[I;1,2],c:[L;3L],d:1.5f,e:true}"));
    }

    @Test
    void pathParsing() throws Exception {
        var arg = NbtPathArgument.nbtPath();
        StringReader r = new StringReader("a.b[0].\"c d\"[{x:1b}].e{y:2}[] rest");
        assertEquals("a.b[0].\"c d\"[{x:1b}].e{y:2}[]", arg.parse(r).asString());
        assertEquals(" rest", r.getRemaining());
        assertEquals("{a:1}.b", NbtPathArgument.of("{a:1}.b").asString());
        assertEquals("arguments.nbtpath.node.invalid", key(assertThrows(CommandSyntaxException.class, () -> NbtPathArgument.of("a.{b:1}"))));
        assertEquals("arguments.nbtpath.node.invalid", key(assertThrows(CommandSyntaxException.class, () -> NbtPathArgument.of("a..b"))));
    }

    @Test
    void pathOperations() throws Exception {
        NbtCompound root = nbt("{list:[{id:1},{id:2},{id:1,x:5}],arr:[I;1,2,3],s:\"hi\",n:{m:3b}}");
        assertEquals(2, NbtPathArgument.of("list[{id:1}]").countMatching(root));
        assertEquals(3, NbtPathArgument.of("list[]").countMatching(root));
        assertEquals("3", w(NbtPathArgument.of("arr[-1]").get(root).get(0)));
        assertEquals("3b", w(NbtPathArgument.of("n.m").get(root).get(0)));
        var e = assertThrows(CommandSyntaxException.class, () -> NbtPathArgument.of("n.q.z").get(root));
        assertEquals("arguments.nbtpath.nothing_found", key(e));
        assertEquals("n.q", ((org.domi.furnace.api.text.Content.Translatable) e.getRawMessage().content()).args().get(0).toString());

        // set: 없는 부모는 만든다
        assertEquals(1, NbtPathArgument.of("a.b.c").set(root, 7));
        assertEquals("7", w(NbtPathArgument.of("a.b.c").get(root).get(0)));
        assertEquals(0, NbtPathArgument.of("a.b.c").set(root, 7), "같은 값이면 바뀐 것이 없다");
        // 필터 set 은 맞는 원소 모두
        assertEquals(2, NbtPathArgument.of("list[{id:1}].x").set(root, 9));
        // insert(배열): 정수 배열 끝에 끼운다
        assertEquals(1, NbtPathArgument.of("arr").insert(-1, root, List.of((Object) 4)));
        assertEquals("[I;1,2,3,4]", w(NbtPathArgument.of("arr").get(root).get(0)));
        // insert 대상이 리스트가 아니면 expected_list, 잘못된 위치는 invalid_index
        assertEquals("commands.data.modify.expected_list",
                key(assertThrows(CommandSyntaxException.class, () -> NbtPathArgument.of("s").insert(0, root, List.of((Object) 1)))));
        assertEquals("commands.data.modify.invalid_index",
                key(assertThrows(CommandSyntaxException.class, () -> NbtPathArgument.of("arr").insert(99, root, List.of((Object) 1)))));
        // 1.21.8: 종류가 달라도 끼워진다
        assertEquals(1, NbtPathArgument.of("list").insert(0, root, List.of((Object) "x")));
        // remove
        assertEquals(1, NbtPathArgument.of("list[0]").remove(root));
        assertEquals(2, NbtPathArgument.of("list[{id:1}]").remove(root));
        assertEquals(1, NbtPathArgument.of("list").countMatching(root));
        assertEquals(1, NbtPathArgument.of("list[]").remove(root));
        // 빈 리스트는 종류가 풀려 다른 종류를 받는다
        assertEquals(1, NbtPathArgument.of("list").insert(0, root, List.of((Object) "x")));
        assertEquals("[\"x\"]", w(NbtPathArgument.of("list").get(root).get(0)));
    }

    // ------------------------------------------------------------------ /data storage

    @Test
    void dataStorageCommands() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched);
            List<String> out = new ArrayList<>();
            core.addConsoleListener(t -> out.add(t.getString()));
            var src = CommandSource.console(core);
            java.util.function.Function<String, String> run = cmd -> {
                out.clear();
                core.commands().performPrefixedCommandAsync(src, cmd).join();
                return String.join("\n", out);
            };
            assertTrue(run.apply("data merge storage test:a {x:1,y:{z:\"s\"}}").contains("Modified storage test:a"));
            assertTrue(run.apply("data merge storage test:a {x:1}").contains("Nothing changed"));
            assertTrue(run.apply("data get storage test:a y.z").contains("Storage test:a has the following contents: \"s\""));
            assertTrue(run.apply("data get storage test:a x 2.5").contains("2.50"));
            run.apply("data modify storage test:a list set value [1,2]");
            run.apply("data modify storage test:a list append value 3");
            run.apply("data modify storage test:a list prepend from storage test:a x");
            run.apply("data modify storage test:a list insert 1 value 9");
            run.apply("data modify storage test:a str set string storage test:a y.z");
            run.apply("data modify storage test:a sub set string storage test:a list[0] 0 1");
            run.apply("data modify storage test:a y merge value {w:2b}");
            NbtCompound c = core.world().commandStorage().get("test:a");
            assertEquals("{list:[1,9,1,2,3],str:\"s\",sub:\"1\",x:1,y:{w:2b,z:\"s\"}}", Snbt.write(c));
            assertTrue(run.apply("data modify storage test:a y merge value 1").contains("Expected an object"));
            assertTrue(run.apply("data modify storage test:a q set string storage test:a y").contains("Expected a value"));
            assertTrue(run.apply("data modify storage test:a q set string storage test:a str 3").contains("Invalid substring"));
            assertTrue(run.apply("data get storage test:a list[]").contains("single NBT value"));
            assertTrue(run.apply("data remove storage test:a list[0]").contains("Modified"));
            assertTrue(run.apply("data remove storage test:a nope").contains("Nothing changed"));
            assertTrue(run.apply("data get storage test:a nope").contains("Found no elements matching nope"));

            // 저장 왕복: data/command_storage_test.dat
            core.world().commandStorage().saveIfDirty();
            Path f = tmp.resolve("data").resolve("command_storage_test.dat");
            if (Files.exists(f)) {
                NbtCompound root;
                try (var in = Files.newInputStream(f)) { root = NbtIo.readGzip(in); }
                assertTrue(root.getCompound("data").getCompound("contents").contains("a"));
            }
        } finally {
            sched.close();
        }
    }

    @Test
    void storageFileRoundTrip() throws Exception {
        Path data = tmp.resolve("world").resolve("data");
        CommandStorage s = new CommandStorage(data);
        s.set("foo:bar", TagParser.parseTag("{a:[I;1,2],b:\"c\"}"));
        s.set("foo:empty", new NbtCompound());
        s.saveIfDirty();
        Path f = data.resolve("command_storage_foo.dat");
        assertTrue(Files.exists(f));
        NbtCompound root;
        try (var in = Files.newInputStream(f)) { root = NbtIo.readGzip(in); }
        assertEquals(org.domi.furnace.api.GameVersion.DATA_VERSION, root.getInt("DataVersion"));
        assertEquals("{bar:{a:[I;1,2],b:\"c\"}}", Snbt.write(root.getCompound("data").getCompound("contents")));
        CommandStorage again = new CommandStorage(data);
        assertEquals("{a:[I;1,2],b:\"c\"}", Snbt.write(again.get("foo:bar")));
        assertEquals("{}", Snbt.write(again.get("foo:none")));
        // 빈 compound 는 지운다
        again.set("foo:bar", new NbtCompound());
        assertTrue(again.keys().isEmpty());
    }

    // ------------------------------------------------------------------ 엔티티 접근자

    @Test
    void entityAccessorKeepsUuidAndRejectsPlayers() throws Exception {
        var level = new BlockPlacementTest.TestLevel();
        var cow = new Cow(level, level.nextEntityId());
        UUID id = cow.uuid();
        var a = new DataCommands.EntityAccessor(cow);
        NbtCompound data = a.getData();
        data.putIntArray("UUID", new int[] {1, 2, 3, 4});
        data.putBoolean("NoGravity", true);
        a.setData(data);
        assertEquals(id, cow.uuid(), "UUID 는 되돌린다");
        assertTrue(cow.isNoGravity());

        var p = new Player(5, UUID.randomUUID(), "Steve", new ConcurrentEmbeddedChannel());
        var pa = new DataCommands.EntityAccessor(p);
        assertEquals("commands.data.entity.invalid", key(assertThrows(CommandSyntaxException.class, () -> pa.setData(new NbtCompound()))));
    }

    @Test
    void readingPlayerDataDoesNotCorruptLiveShoulderTag() throws Exception {
        // 봇 시험(2026-11-03): /data get entity @s 뒤 어깨 앵무새의 int[] 가 제자리에서 NbtArray 로 바뀌어 플레이어 저장이 실패했다
        var p = new Player(5, UUID.randomUUID(), "Steve", new EmbeddedChannel());
        var in = new NbtCompound();
        var parrot = new NbtCompound();
        parrot.putString("id", "minecraft:parrot");
        parrot.putIntArray("Owner", new int[] {1, 2, 3, 4});
        in.putCompound("ShoulderEntityLeft", parrot);
        org.domi.furnace.server.entity.PlayerShoulders.load(p, in);

        NbtCompound data = new DataCommands.EntityAccessor(p).getData();
        assertTrue(((NbtCompound) data.tags().get("ShoulderEntityLeft")).tags().get("Owner") instanceof org.domi.furnace.server.net.io.nbt.NbtArray,
                "돌려준 트리는 경로 연산용으로 풀려 있다");
        assertInstanceOf(int[].class, p.shoulderLeft().tags().get("Owner"), "살아 있는 어깨 태그는 그대로");
        NbtCompound snap = org.domi.furnace.server.entity.PlayerData.snapshotNbt(p);
        assertDoesNotThrow(() -> NbtIo.writeGzip(new java.io.ByteArrayOutputStream(), snap, ""), "저장 직렬화가 성공해야 한다");

        ((NbtCompound) snap.tags().get("ShoulderEntityLeft")).putString("id", "minecraft:cow");
        assertEquals("minecraft:parrot", p.shoulderLeft().tags().get("id"), "저장본은 복사본이다");
    }

    // ------------------------------------------------------------------ 동시성·새 파서 경로

    @Test
    void concurrentStorageAppendsKeepEveryUpdate() throws Exception {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched);
            var src = CommandSource.console(core).withSilent();
            int threads = 8, each = 50;
            var pool = java.util.concurrent.Executors.newFixedThreadPool(threads);
            var start = new java.util.concurrent.CountDownLatch(1);
            List<java.util.concurrent.Future<?>> fs = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                fs.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < each; i++) core.commands().performPrefixedCommandAsync(src, "data modify storage t:c l append value 1").join();
                    return null;
                }));
            }
            start.countDown();
            for (var f : fs) f.get();
            pool.shutdown();
            assertEquals(threads * each, core.world().commandStorage().get("t:c").getList("l").size());
        } finally {
            sched.close();
        }
    }

    @Test
    void setblockAndFillLoadBlockEntityNbtAndClearOldContents() throws Exception {
        // 봇 시험(2026-11-03): /setblock chest{Items:[…]} 가 빈 상자를 놓았다(BlockInput.place 의 loadWithComponents 누락)
        installItems();
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        try {
            ServerCore core = TestServers.core(tmp, sched);
            core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                    org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
            var c00 = new org.domi.furnace.server.world.ChunkPos(0, 0);
            core.world().submitAtChunk(c00, r -> r.chunkAtBlocking(c00)).get(30, java.util.concurrent.TimeUnit.SECONDS);
            var src = CommandSource.console(core).withSilent();
            core.commands().performPrefixedCommandAsync(src, "setblock 1 -60 1 chest{Items:[{Slot:3b,id:\"minecraft:diamond\",count:5}]}").join();
            core.commands().performPrefixedCommandAsync(src, "fill 2 -60 1 3 -60 1 barrel{Items:[{Slot:0b,id:\"minecraft:stone\",count:1}]}").join();
            Object[] out = core.world().submitAtChunk(c00, r -> {
                var level = r.level();
                var chest = (org.domi.furnace.server.block.entity.ContainerBlockEntity) level.getBlockEntity(new org.domi.furnace.server.block.Pos(1, -60, 1));
                var barrel = (org.domi.furnace.server.block.entity.ContainerBlockEntity) level.getBlockEntity(new org.domi.furnace.server.block.Pos(3, -60, 1));
                return new Object[] {chest.items[3].count(), barrel.items[0].count()};
            }).get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(5, out[0], "상자 3번 칸에 다이아몬드 5개");
            assertEquals(1, out[1], "fill 도 칸마다 NBT 를 불러온다");

            // 내용물이 든 상자를 다른 블록으로 바꾸면 쏟지 않는다(Clearable.tryClear)
            core.commands().performPrefixedCommandAsync(src, "setblock 1 -60 1 stone").join();
            int items = core.world().submitAtChunk(c00, r -> r.level().getEntities(null,
                    new org.domi.furnace.server.entity.AABB(-5, -64, -5, 8, -50, 8), e -> e instanceof org.domi.furnace.server.entity.ItemEntity).size())
                    .get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(0, items, "바꾼 상자의 내용물이 바닥에 떨어지지 않는다");
        } finally {
            sched.close();
        }
    }

    private static void installItems() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        org.domi.furnace.server.item.ItemContext.installTags(org.domi.furnace.server.net.registry.TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt"));
    }

    @Test
    void giveComponentsUseVanillaTagParser() throws Exception {
        installItems();
        var arg = org.domi.furnace.server.command.arguments.ItemArgument.item();
        var e = assertThrows(CommandSyntaxException.class, () -> arg.parse(new StringReader("stone[custom_data={a:[I;1L]}]")));
        assertEquals("snbt.parser.invalid_array_element_type", key(e));
        var stack = arg.parse(new StringReader("stone[custom_data={a:true}]")).createItemStack(1, false);
        Object data = org.domi.furnace.server.command.arguments.ItemArgument.componentValue(stack, "minecraft:custom_data");
        assertEquals("{a:1b}", Snbt.write(data));
    }

    @Test
    void setblockNbtUsesVanillaTagParser() throws Exception {
        var arg = org.domi.furnace.server.command.arguments.BlockStateArgument.block();
        var e = assertThrows(CommandSyntaxException.class, () -> arg.parse(new StringReader("chest{a:[I;1L]}")));
        assertEquals("snbt.parser.invalid_array_element_type", key(e));
        assertEquals("{a:1b}", Snbt.write(arg.parse(new StringReader("chest{a:true}")).nbt()));
    }

    @Test
    void summonNbtUsesVanillaTagParser() throws Exception {
        var arg = org.domi.furnace.server.command.arguments.CompoundTagArgument.compoundTag();
        var e = assertThrows(CommandSyntaxException.class, () -> arg.parse(new StringReader("{a:[I;1L]}")));
        assertEquals("snbt.parser.invalid_array_element_type", key(e));
        assertEquals("{a:1b}", Snbt.write(arg.parse(new StringReader("{a:true}"))));
    }

    @Test
    void deepNestingAtCommandLengthLimitDoesNotOverflow() {
        // 채팅 명령 최대 길이(32767) 안에서 가장 깊은 중첩: '[' 만 늘어놓은 입력
        String deep = "[".repeat(32000);
        assertThrows(CommandSyntaxException.class, () -> org.domi.furnace.server.command.arguments.TagParser.parseAsArgument(new StringReader(deep)));
    }
}
