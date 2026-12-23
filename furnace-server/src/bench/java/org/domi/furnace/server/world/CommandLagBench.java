// 명령 블록·#tick 함수가 많은 월드(맵·미니게임 서버)의 렉 장면. 엔티티를 깔아 두고 같은 명령을 여러 번 돌린 시간을 잰다.
//   ./gradlew -PskipOracle=true :furnace-server:bench --tests '*CommandLagBench*' -Dfurnace.bench.entities=2000 -Dfurnace.bench.commands=100
// 명령 블록 길: region 스레드가 명령 블록을 직접 틱하고 결과를 기다린다(실제 명령 블록과 같다).
package org.domi.furnace.server.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.bench.BenchReport;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.CommandBlockEntity;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.Test;

class CommandLagBench {
    /** 맵·미니게임에서 흔한 줄. */
    private static final String[] COMMANDS = {
            "gamerule doFireTick", "execute if entity @e[type=armor_stand,distance=..5]", "execute if entity @e[type=armor_stand,tag=none]", "execute if entity @e[type=pig,limit=1,sort=nearest]",
            "execute if entity @e[distance=..5]", "execute if entity @e[x=0,y=-60,z=0,dx=3,dy=3,dz=3]", "execute if entity @e[tag=hit]", "execute if entity @e[scores={t=1..}]",
            "execute if entity @e[type=armor_stand,nbt={Marker:1b}]", "scoreboard players add #x t 1", "scoreboard players add @e[type=pig,distance=..20] t 1",
            "tag @e[type=pig,distance=..20] add hit", "execute as @e[type=pig,distance=..20] at @s if block ~ ~-1 ~ air", "data get block 0 -61 0", "fill 0 -60 0 5 -58 5 air",
            "execute as @e[type=pig] store result score @s t run data get entity @s Health", "particle flame 0 -58 0 1 1 1 0 10", "effect give @e[type=pig,distance=..20] speed 1 0 true", "tp @e[type=armor_stand,distance=..5] ~ ~ ~"};

    @Test
    void run() throws Exception {
        go(Integer.getInteger("furnace.bench.entities", 2000), Integer.getInteger("furnace.bench.commands", 50));
    }

    public static void main(String[] a) throws Exception {
        go(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
        System.exit(0);
    }

    static void go(int entities, int times) throws Exception {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        Path tmp = Files.createTempDirectory("cmdlag");
        Files.writeString(tmp.resolve("server.properties"), "enable-command-block=true\n");
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ServerCore core = TestServers.core(tmp, sched);
        core.world().setRegistries(BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        ChunkPos c0 = new ChunkPos(0, 0);
        core.world().submitAtChunk(c0, r -> {
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) r.chunkAtBlocking(new ChunkPos(x, z));
            Random rnd = new Random(1);
            for (int i = 0; i < entities; i++) {
                var e = Entities.create(r.level(), i % 4 == 0 ? "minecraft:pig" : "minecraft:armor_stand");
                e.moveTo(rnd.nextInt(128) - 64 + 0.5, -60, rnd.nextInt(128) - 64 + 0.5, 0, 0);
                r.level().addFreshEntity(e);
            }
            for (int i = 0; i < BATCH; i++) r.level().setBlock(new Pos(1 + i * 2, -55, 1), B.defaultState("minecraft:command_block"), 2);
            return null;
        }).get(60, TimeUnit.SECONDS);
        block(core, "scoreboard objectives add t dummy", 1);
        String only = System.getProperty("furnace.bench.only", "");
        for (String cmd : COMMANDS) {
            if (!cmd.matches(".*(" + only + ").*")) continue;
            block(core, cmd, 40);   // 데우기
            long[] r = block(core, cmd, times);
            System.out.printf("CMDLAG e=%d %-70s %8.1fus finish %8.1fus ok=%d late=%d%n", entities, cmd, r[0] / 1e3 / times, r[3] / 1e3 / times, r[1], r[2]);
            BenchReport.of("CommandLagBench").variant(cmd.replaceAll("[^a-z]+", "-")).scene("e" + entities).put("us_per_command", r[0] / 1e3 / times).write();
        }
        core.plugins().close();
        sched.close();
    }

    /** 한 region 작업에서 이어서 도는 명령 블록 수(한 틱의 기다림 예산 20ms 를 넘지 않을 만큼). */
    private static final int BATCH = 5;

    /** 같은 명령을 times 번: {region 이 기다린 ns, 마지막 성공 횟수, 그 틱 안에 못 끝낸 수, 모두 끝날 때까지 ns}. */
    private static long[] block(ServerCore core, String cmd, int times) throws Exception {
        long[] out = new long[4];
        for (int done = 0; done < times; done += BATCH) {
            long began = System.nanoTime();
            CommandDrainGate.newGlobalTick();   // 이 벤치에는 전역 틱이 없다 — 묶음 하나를 한 틱으로 친다
            var bes = core.world().submitAtChunk(new ChunkPos(0, 0), r -> {
                var level = r.level();
                var list = new java.util.ArrayList<CommandBlockEntity>();
                for (int i = 0; i < BATCH; i++) {
                    var b = (CommandBlockEntity) level.getBlockEntity(new Pos(1 + i * 2, -55, 1));
                    list.add(b);
                    b.logic().setCommand(cmd);
                    b.logic().setUpdateLastExecution(false);
                    b.logic().setLastExecution(-1L);
                    long t0 = System.nanoTime();
                    var p = b.logic().performCommand(level, l -> { });
                    out[0] += System.nanoTime() - t0;
                    if (p != org.domi.furnace.server.block.entity.BaseCommandBlock.Performed.RAN) out[2]++;
                }
                return list;
            }).get(120, TimeUnit.SECONDS);
            long giveUp = System.nanoTime() + 5_000_000_000L, nextTick = System.nanoTime() + 50_000_000L;
            for (var b : bes) while (b.logic().isRunning()) {
                long now = System.nanoTime();
                if (now > giveUp) throw new IllegalStateException("the command never finished: " + cmd);
                if (now > nextTick) {
                    CommandDrainGate.newGlobalTick();
                    nextTick += 50_000_000L;
                }
                Thread.sleep(0, 200_000);
            }
            out[3] += System.nanoTime() - began;
            out[1] = bes.get(0).logic().successCount();
        }
        return out;
    }
}
