// 필드 리다이렉트 접근자 비용(설계 docs/roadmap/shell-refs-and-field-redirect-2026-11-27.md 4.5, PR C). 수동 실행:
//   ./gradlew -PskipOracle=true :furnace-compat-paper:compatSceneBench --tests '*FieldRedirectBench*' [-Dfurnace.bench.redirect.ops=20000000]
// 표준 출력 FIELDREDIRECT 줄: 경우마다 ns/op(다섯 번 가운데 가장 빠른 것)와 bytes/op. 월드에 있는 돼지(LivingEntity shim)의 주인 region 스레드에서 잰다.
//   direct        — 평범한 객체의 int 필드 GETFIELD(Paper 에서 플러그인이 hurtTime 을 읽는 꼴)
//   accessor      — 생성 접근자와 같은 꼴: null 검사 → NmsEntityOwner.read(self, 이름) → 대상 정적 메서드(여기서는 같은 int 필드를 돌려주는 대역)
//   accessor-pure — 소유 검사 없는 접근자(pure·read=any·port 줄)
// 대상(서버 값 읽기) 비용은 줄을 쓰는 PR(E)이 잰다 — 여기서는 연결기가 더하는 몫(정적 호출 + 소유 검사)만 본다. 목표: accessor ≤ direct 의 3배.
// 소유 검사 인라인(검토 권장): 같은 명령에 환경 변수 JAVA_TOOL_OPTIONS="-XX:+UnlockDiagnosticVMOptions -XX:+PrintCompilation -XX:+PrintInlining" 를 주고
// 출력에서 NmsEntityOwner::check·Entity::furnaceHandleOrNull·isOwnedByCurrentThread 줄이 "inline (hot)" 인지 본다.
package org.domi.furnace.compat.nms;

import java.lang.management.ManagementFactory;
import net.minecraft.world.entity.LivingEntity;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

class FieldRedirectBench {

    static volatile long sink;

    /** Paper 의 평범한 필드 대역. */
    static final class Plain {
        int hurtTime = 3;
    }

    /** 대상 대역(서버 값 읽기 자리) — 접근자 꼴만 잰다. */
    static int target(LivingEntity self) { return PLAIN.hurtTime; }

    static final Plain PLAIN = new Plain();

    /** 생성 접근자(ShimGenerator.fieldRedirects)와 같은 몸통. */
    static int accessor(LivingEntity self) {
        if (self == null) throw new NullPointerException("Cannot read field \"hurtTime\" because the object is null");
        NmsEntityOwner.read(self, "LivingEntity#hurtTime");
        return target(self);
    }

    static int accessorPure(LivingEntity self) {
        if (self == null) throw new NullPointerException("Cannot read field \"hurtTime\" because the object is null");
        return target(self);
    }

    @Test
    void bench() {
        int ops = Integer.getInteger("furnace.bench.redirect.ops", 20_000_000);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer tp = server.join("Bench");
            server.tick(3);
            var loc = tp.player().location();
            var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            var bukkit = Compat.player(tp.player());
            LivingEntity[] e = new LivingEntity[2];
            for (int k = 0; k < 2; k++) {
                int kk = k;
                var pig = server.onRegion(at, () -> (org.bukkit.craftbukkit.entity.CraftEntity) ((CraftWorld) bukkit.getWorld()).spawnEntity(
                        new org.bukkit.Location(bukkit.getWorld(), at.x() + 3.5 + kk, at.y() + 1, at.z() + 3.5), org.bukkit.entity.EntityType.PIG));
                e[k] = (LivingEntity) pig.getHandle();
            }
            Plain[] plains = {new Plain(), new Plain()};
            server.onRegion(at, () -> {
                // 경우마다 따로 고리(람다 하나를 돌려 쓰면 호출 자리가 다형이 되어 인라인이 깨져 견줄 수 없다)
                report("direct", ops, n -> direct(plains, n));
                report("accessor", ops, n -> accessorLoop(e, n));
                report("accessor-pure", ops, n -> pureLoop(e, n));
                return null;
            });
        }
    }

    static long direct(Plain[] p, int n) {
        long acc = 0;
        for (int i = 0; i < n; i++) acc += p[i & 1].hurtTime;
        return acc;
    }

    static long accessorLoop(LivingEntity[] e, int n) {
        long acc = 0;
        for (int i = 0; i < n; i++) acc += accessor(e[i & 1]);
        return acc;
    }

    static long pureLoop(LivingEntity[] e, int n) {
        long acc = 0;
        for (int i = 0; i < n; i++) acc += accessorPure(e[i & 1]);
        return acc;
    }

    static void report(String name, int ops, java.util.function.IntToLongFunction loop) {
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        double best = Double.MAX_VALUE, bytes = 0;
        for (int round = 0; round < 6; round++) {
            long a0 = mx.getThreadAllocatedBytes(tid), t0 = System.nanoTime();
            long acc = loop.applyAsLong(ops);
            long t1 = System.nanoTime(), a1 = mx.getThreadAllocatedBytes(tid);
            sink += acc;
            if (round == 0) continue;   // 첫 판은 예열
            best = Math.min(best, (t1 - t0) / (double) ops);
            bytes = (a1 - a0) / (double) ops;
        }
        System.out.printf("FIELDREDIRECT %-14s ns/op=%.2f bytes/op=%.2f%n", name, best, bytes);
    }
}
