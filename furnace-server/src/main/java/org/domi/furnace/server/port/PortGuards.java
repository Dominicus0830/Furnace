// 이식 다리 소유 검사(설계 docs/roadmap/port-bridge-2026-11-27.md 6장) — 생성 구현(server.port.gen)의 모든 공개 메서드가 처음 부르는 곳.
// 호환 계층 NmsOwner 의 칸 주인 규칙을 바꾸지 않고 서버 쪽으로 옮긴 것이다.
package org.domi.furnace.server.port;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.plugin.WorldHandle;
import org.domi.furnace.server.sched.GlobalThread;
import org.domi.furnace.server.sched.RegionThread;
import org.domi.furnace.server.world.CommandDrainGate;
import org.domi.furnace.server.world.Region;
import org.domi.furnace.server.world.RegionBorrow;
import org.domi.furnace.server.world.Regionizer;

/**
 * 검사 종류별 규칙.
 * <ul>
 *   <li>{@code pure} — 검사 없음({@link #pure()} 는 빈 호출: 생성 구현의 "첫 호출은 PortGuards" 규칙을 바이트코드로 보게 한다).</li>
 *   <li>{@code any} — 검사 없음({@link #any()}): 받는 쪽이 모든 스레드에서 읽어도 되는 값(level 받는 쪽의 서버 월드·월드 서비스)일 때만 명세가 받는다.</li>
 *   <li>{@code pos} — 그 칸의 주인 region 스레드(전역 빌림 포함)면 바로. 틱 스레드(전역·region)는 다른 region 을 기다리면 교착이라
 *       {@link ThreadOwnershipException}. 틱 스레드가 아니면 주인에게 넘겨 최대 {@value #WAIT_SECONDS}초 기다리고, 받은 쪽에서 주인이
 *       바뀌었으면(나뉨·합침) 한 번 더 보낸다. 그래도 아니면 {@link PortRefused}.</li>
 * </ul>
 */
public final class PortGuards {

    /** 기다리는 상한(초) — 호환 NmsOwner 와 같다. */
    public static final long WAIT_SECONDS = 10;

    /** 넘긴 작업을 받은 스레드가 주인이 아니었다. */
    private static final Object MOVED = new Object();

    private PortGuards() {}

    /** check=pure: 검사 없음. */
    public static void pure() {}

    /** check=any: 받는 쪽 객체가 스스로 스레드 안전(서버 월드 시계·날씨 등) — 검사 없음. 생성 구현의 "첫 호출은 PortGuards" 표지. */
    public static void any() {}

    /**
     * check=pos 빠른 길: 지금 스레드가 칸 (x, z) 의 주인 region 스레드면(전역 빌림 구간이면 빌려서라도) 그 region 레벨 — 바닐라 무작위 틱이 블록에 넘기는
     * 것과 같은 객체. 아니면(다른 region·로드 안 된 곳) null. 주인이면 region 을 한 번만 찾는다.
     */
    /** 월드 가로 ±3천만 밖(바닐라 LevelReader 의 -30000000 <= x,z < 30000000 검사 밖)인가. 받는 쪽이 이 서버 월드 손잡이인지는 먼저 확인한다. 아무 스레드. */
    public static boolean outsideWorld(World world, String what, int x, int z) {
        handle(world, what);
        return x < -30000000 || z < -30000000 || x >= 30000000 || z >= 30000000;
    }

    public static BlockLevel ownedLevel(World world, int x, int z) {
        org.domi.furnace.server.world.World w = handle(world, "port").handle();
        int cx = x >> 4, cz = z >> 4;
        Region r = w.regionizer().ownerOf(cx, cz);
        if (r == null) return null;
        if (!r.isOwnerThread()) {
            if (!RegionBorrow.claimChunk(w, cx, cz)) return null;
            r = w.regionizer().ownerOf(cx, cz);   // 빌리는 사이 나뉘었을 수 있다(드문 길) — claimChunk 가 지금 주인을 빌렸다
            if (r == null) return null;
        }
        w.syncMirrorIfPending(r, cx, cz);   // WorldHandle.ownedRegion 과 같다: 플러그인이 NMS 거울에 쓴 것이 기다리면 먼저 맞춘다
        return r.level();
    }

    /** check=pos 의 느린 길: 주인이 아닌 스레드에서 task 를 주인 region 에서 그 레벨로 돌린 값. task 는 주인 스레드에서만 불린다. */
    public static <T> T atPos(World world, int x, int y, int z, String what, Function<BlockLevel, T> task) {
        WorldHandle h = handle(world, what);
        if (isTickThread()) {
            if (h.handle().regionizer().ownerOf(x >> 4, z >> 4) == null) {
                throw new ThreadOwnershipException(what + ": the block at " + x + ", " + y + ", " + z + " is not loaded (no region owns it) - a region or global"
                        + " thread cannot load it and wait; load the chunk first (current thread: " + Thread.currentThread().getName() + ")");
            }
            throw new ThreadOwnershipException(what + ": the block at " + x + ", " + y + ", " + z + " belongs to another region - a region or global"
                    + " thread cannot wait for another region (deadlock); call it on its owning region (current thread: " + Thread.currentThread().getName() + ")");
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            Supplier<Object> wrapped = () -> {
                BlockLevel lv = ownedLevel(h, x, z);
                return lv != null ? task.apply(lv) : MOVED;
            };
            Object r = await(submit(h, x, y, z, wrapped), what, x, y, z);
            if (r != MOVED) {
                @SuppressWarnings("unchecked") T t = (T) r;
                return t;
            }
        }
        throw new PortRefused(what, "the owning region of the block at " + x + ", " + y + ", " + z + " changed twice while waiting");
    }

    /**
     * check=entity: 그 엔티티의 주인 스레드면 바로 task, 틱 스레드(전역·다른 region)면 교착을 피해 {@link ThreadOwnershipException}
     * (호환 NmsEntityOwner 와 같은 규칙), 틱 스레드가 아니면 주인 region 에 넘겨 최대 {@value #WAIT_SECONDS}초 기다린다. 엔티티를 따라가는 대기열을 쓰므로
     * 기다리는 사이 다른 region 으로 옮겨 가도 따라간다(Internals#withEntity). 플레이어·월드 밖·남의 핸들은 거절(PortRefused) — 정직하게 못 한다고 한다.
     */
    public static <T> T onEntity(org.domi.furnace.api.entity.Entity handle, String what, Function<org.domi.furnace.server.entity.Entity, T> task) {
        java.util.Objects.requireNonNull(handle, "entity");
        if (handle instanceof org.domi.furnace.server.plugin.PlayerHandle) {
            throw new PortRefused(what, "the receiver is a player - player lines use kind=player (PortGuards.onPlayer)");
        }
        if (!(handle instanceof org.domi.furnace.server.plugin.EntityHandle)) {
            throw new PortRefused(what, "not an entity of this Furnace server (a detached or foreign handle): " + handle);
        }
        // 월드에서 빠진(죽은) 몹: Paper 는 NMS 객체가 남아 마지막 값으로 답한다 — 소유 스레드가 없으니 그 객체로 바로 돌린다
        var gone = ((org.domi.furnace.server.plugin.EntityHandle) handle).removedServerEntity();
        if (gone != null) return task.apply(gone);
        var internals = org.domi.furnace.server.plugin.PluginHost.currentInternals();
        if (handle.isOwnedByCurrentThread()) return task.apply(internals.entityNow(handle, org.domi.furnace.server.entity.Entity.class));
        return awaitOwner(handle, "entity", what, org.domi.furnace.server.entity.Entity.class, task);
    }

    /**
     * {@code detached=read|write} 줄: 월드 밖 엔티티(NMS 로 만들고 아직 안 넣은 것)면 그 엔티티의 샌드박스 서버 엔티티로 돌린다. record 면 넣을 때 새 서버 엔티티에
     * 다시 돌도록 적는다. 월드의 엔티티는 {@link #onEntity} 그대로.
     */
    public static <T> T onEntityOrDetached(org.domi.furnace.api.entity.Entity handle, String what, boolean record, Function<org.domi.furnace.server.entity.Entity, T> task) {
        if (handle instanceof org.domi.furnace.api.internal.ChunkInternals.DetachedPortReceiver d) {
            return d.portCall(what, record, e -> task.apply((org.domi.furnace.server.entity.Entity) e));
        }
        return onEntity(handle, what, task);
    }

    /**
     * kind=player(check=entity·menu): 그 플레이어 주인 region 스레드면 바로, 아니면 {@link #onEntity} 와 같은 규칙(틱 스레드는 거절, 아니면 넘겨 기다림 —
     * 플레이어 대기열이라 기다리는 사이 다른 region 으로 옮겨 가도 따라간다). 끊긴 플레이어: Paper 는 ServerPlayer 객체가 남아 마지막 값으로 답한다 — 소유
     * 스레드가 없으니 그 객체로 바로 돌린다(월드에서 빠진 몹과 같다). 메뉴 잠금은 생성 몸통이 주인 스레드에 온 뒤에 잡는다.
     */
    public static <T> T onPlayer(org.domi.furnace.api.entity.Player handle, String what, Function<org.domi.furnace.server.entity.Player, T> task) {
        java.util.Objects.requireNonNull(handle, "player");
        if (!(handle instanceof org.domi.furnace.server.plugin.PlayerHandle ph)) {
            throw new PortRefused(what, "not a player of this Furnace server (a detached or foreign handle): " + handle);
        }
        org.domi.furnace.server.entity.Player p = ph.handle();
        if (p.isDisconnected()) return task.apply(p);
        RegionBorrow.claim(() -> p.ownerRegion);   // 전역 빌림 구간이면 그 플레이어의 region 을 빌린다(Internals#entityNow 와 같다)
        if (p.isOnOwnerThread()) return task.apply(p);
        return awaitOwner(handle, "player " + p.name(), what, org.domi.furnace.server.entity.Player.class, task);
    }

    /**
     * 주인이 아닌 스레드: 틱 스레드면 교착을 피해 거절, 메뉴 잠금을 쥔 스레드도 거절(설계 6.1 R1 — 잠근 채 다른 스레드를 기다리면 그 스레드가 이 잠금을
     * 기다릴 수 있다), 아니면 주인 대기열에 넘겨 최대 {@value #WAIT_SECONDS}초 기다린다.
     */
    private static <H, T> T awaitOwner(org.domi.furnace.api.entity.Entity handle, String who, String what, Class<H> type, Function<H, T> task) {
        if (isTickThread()) {
            throw new ThreadOwnershipException(what + ": " + who + " " + handle.uniqueId() + " belongs to another region - a region or global thread cannot wait for another region"
                    + " (deadlock); call it on its owning region (current thread: " + Thread.currentThread().getName() + ")");
        }
        if (org.domi.furnace.server.menu.MenuLock.anyHeldByCurrentThread()) {
            throw new ThreadOwnershipException(what + ": this thread holds a player's menu lock and cannot wait for the owning region of " + who + " " + handle.uniqueId()
                    + " (that region may be waiting for the same lock); schedule it on its own scheduler (current thread: "
                    + Thread.currentThread().getName() + ")");
        }
        var internals = org.domi.furnace.server.plugin.PluginHost.currentInternals();
        CompletableFuture<T> f;
        CommandDrainGate.enterScope();   // 기다리는 왕복이 명령 배수 예산을 쓴다(atPos 와 같다)
        try {
            f = internals.withEntity(handle, type, task);
        } finally {
            CommandDrainGate.exitScope();
        }
        try {
            return f.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new PortRefused(what, "interrupted while waiting for the owning region of " + who + " " + handle.uniqueId());
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException re) throw re;
            if (ex.getCause() instanceof Error e) throw e;
            throw new PortRefused(what, "failed on the owning region thread (" + who + " " + handle.uniqueId() + "): " + ex.getCause());
        } catch (TimeoutException ex) {
            throw new PortRefused(what, "the owning region did not answer within " + WAIT_SECONDS + " seconds (" + who + " " + handle.uniqueId() + ")");
        }
    }

    /**
     * check=menu: 그 플레이어의 열린 창(번호가 같은 것)에 task 를 메뉴 잠금 안에서 돌린다(설계 6.1).
     * <ul>
     *   <li><b>R1</b> 잠금을 쥔 채 다른 스레드를 기다리지 않는다. 블록에 매이지 않은 창은 지금 스레드에서 바로 잠그고 돈다. 블록에 매인 창(상자·제작대)은
     *       그 칸의 주인 region 스레드에서 잠그고 돈다 — 지금 스레드가 주인이면 바로, 틱 스레드(전역·다른 region)면 교착을 피해 {@link ThreadOwnershipException},
     *       틱 스레드가 아니면 잠금 없이 그 region 에 넘기고 최대 {@value #WAIT_SECONDS}초 기다린다(서버 클릭 처리의 runOnBlockRegion 과 같은 순서:
     *       region 스레드 위에서 메뉴 잠금).</li>
     *   <li><b>R2</b> 다른 플레이어 잠금을 겹쳐 잡는 조건은 {@code MenuLock.hold()} 가 본다.</li>
     *   <li>그 사이 창이 닫히거나 바뀌었으면, 블록 매인 창의 청크가 내려갔으면 {@link PortRefused}(정직하게 — 서버 클릭 처리처럼 닫지는 않는다).</li>
     * </ul>
     */
    public static <T> T onMenu(org.domi.furnace.api.entity.Player handle, int containerId, String what,
                               Function<org.domi.furnace.server.menu.AbstractContainerMenu, T> task) {
        java.util.Objects.requireNonNull(handle, "player");
        if (!(handle instanceof org.domi.furnace.server.plugin.PlayerHandle ph)) {
            throw new PortRefused(what, "not a player of this Furnace server: " + handle);
        }
        var p = ph.handle();
        if (p.isDetached() || p.inventoryHost() == null) throw new PortRefused(what, "the player is not connected: " + p.name());
        var first = openMenu(p, containerId, what);
        int[] bp = first.containerBlockPos();
        if (bp == null) {
            try (var held = p.menuLock().hold()) {
                var menu = openMenu(p, containerId, what);
                return menu instanceof PluginDrivenMenu d ? d.fromPort(what, () -> task.apply(menu)) : task.apply(menu);
            }
        }
        var world = ph.serverWorldNow();
        if (world == null) throw new PortRefused(what, "the world of " + p.name() + " is not loaded");
        int cx = bp[0] >> 4, cz = bp[2] >> 4;
        var owner = world.regionizer().ownerOf(cx, cz);
        if (owner != null && owner.isOwnerThread()) return onBlockRegion(owner, p, containerId, bp, what, task);
        if (isTickThread()) {
            throw new ThreadOwnershipException(what + ": the window of " + p.name() + " belongs to the block at " + bp[0] + ", " + bp[1] + ", " + bp[2]
                    + ", which another region owns - a region or global thread cannot wait for another region (deadlock); call it on that region (current thread: "
                    + Thread.currentThread().getName() + ")");
        }
        CompletableFuture<Object> f = new CompletableFuture<>();
        CommandDrainGate.enterScope();   // 기다리는 왕복이 명령 배수 예산을 쓴다(atPos 와 같다)
        try {
            world.runAt(bp[0], bp[2], region -> {
                try {
                    f.complete(onBlockRegion(region, p, containerId, bp, what, task));
                } catch (Throwable t) {
                    f.completeExceptionally(t);
                }
            });
        } finally {
            CommandDrainGate.exitScope();
        }
        try {
            @SuppressWarnings("unchecked") T t = (T) f.get(WAIT_SECONDS, TimeUnit.SECONDS);
            return t;
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new PortRefused(what, "interrupted while waiting for the region of the window of " + p.name());
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException re) throw re;
            if (ex.getCause() instanceof Error e) throw e;
            throw new PortRefused(what, "failed on the region thread of the window of " + p.name() + ": " + ex.getCause());
        } catch (TimeoutException ex) {
            throw new PortRefused(what, "the region of the window of " + p.name() + " did not answer within " + WAIT_SECONDS + " seconds");
        }
    }

    /** 블록 매인 창: 그 칸의 주인 region 스레드에서 메뉴 잠금을 잡고(R1) 창이 그대로·청크가 올라와 있을 때만 task 를 문맥 안에서 돌린다. */
    private static <T> T onBlockRegion(Region region, org.domi.furnace.server.entity.Player p, int containerId, int[] bp, String what,
                                       Function<org.domi.furnace.server.menu.AbstractContainerMenu, T> task) {
        try (var held = p.menuLock().hold()) {
            var m = openMenu(p, containerId, what);
            if (!region.chunkLoaded(org.domi.furnace.server.world.ChunkPos.ofBlock(bp[0], bp[2]))) {
                throw new PortRefused(what, "the chunk of the block of this window is not loaded (" + bp[0] + ", " + bp[1] + ", " + bp[2] + ")");
            }
            Object[] out = new Object[1];
            org.domi.furnace.server.world.MenuBlockContext.runIn(region, () -> out[0] = task.apply(m));
            @SuppressWarnings("unchecked") T t = (T) out[0];
            return t;
        }
    }

    /** 그 플레이어의 열린 창(번호가 같은 것). 인벤토리 창(0)은 다른 창이 열려 있어도 있다. 닫혔거나 바뀌었으면 PortRefused. */
    private static org.domi.furnace.server.menu.AbstractContainerMenu openMenu(org.domi.furnace.server.entity.Player p, int containerId, String what) {
        if (containerId < -1) {   // 플러그인이 NMS 로 만든 창의 짝 열쇠(PluginMenus) — 붙이기 전·닫힌 뒤에도 그 창
            var paired = PluginMenus.byKey(p, containerId);
            if (paired == null) throw new PortRefused(what, "the plugin-made window of " + p.name() + " is gone");
            return paired;
        }
        var m = containerId == 0 ? p.inventoryMenu() : p.containerMenu();
        if (m == null || m.containerId != containerId) throw new PortRefused(what, "the window " + containerId + " of " + p.name() + " is no longer open");
        return m;
    }

    /**
     * 엔티티 인자(check=pos·entity 줄, 설계 port-kinds K5): 이 줄은 이미 그 칸(받는 쪽 엔티티)의 주인 region 스레드에서 돈다. 인자 엔티티가 다른 region 에
     * 있으면 빌려서 쓴다(RegionBorrow — 빌려 주기로 교착 없이, PR 751). 빌리지 못하면(풀 수 없는 서로 기다림) {@link ThreadOwnershipException}. 월드에서
     * 빠진(죽은) 몹·끊긴 플레이어는 마지막 값 그대로 그 객체를 쓴다({@link #onEntity} 와 같다). 월드 밖·남의 핸들은 거절(PortRefused).
     * <p>서버 메서드가 받는 형식(Entity·Mob·Targetable·Rider·Player…)은 생성기가 모른다 — 빈 가변 인자 {@code want} 의 배열 형식이 호출 자리에서 추론된
     * 그 형식이다(javac 가 {@code new T[0]} 을 만든다). 플레이어를 받지 못하는 서버 메서드에 플레이어가 오면 PortRefused(바닐라는 받는다 — 정직한 거절).
     */
    /** {@link #entityArg} + 줄의 {@code null=<n>} 표지(바닐라가 null 을 받는 인자): null 은 그대로 null. */
    @SafeVarargs
    public static <T> T entityArgOrNull(org.domi.furnace.api.entity.Entity handle, String what, T... want) {
        return handle == null ? null : entityArg(handle, what, want);
    }

    @SafeVarargs
    public static <T> T entityArg(org.domi.furnace.api.entity.Entity handle, String what, T... want) {
        java.util.Objects.requireNonNull(handle, "entity");
        Class<?> type = want.getClass().getComponentType();
        Object v;
        if (handle instanceof org.domi.furnace.server.plugin.PlayerHandle ph) {
            org.domi.furnace.server.entity.Player p = ph.handle();
            if (type == org.domi.furnace.server.menu.MenuPlayer.class) {
                v = menuPlayerArg(p, what);   // 창 줄: 연결의 MenuPlayer(메뉴 잠금이 지킨다 — region 소유가 아니다)
            } else {
                if (!p.isDisconnected()) {
                    RegionBorrow.claim(() -> p.ownerRegion);   // 다른 region 의 플레이어면 빌린다(틱 스레드·전역 빌림 구간)
                    if (!p.isOnOwnerThread()) throw notOwnerArg(what, "player " + p.name(), handle);
                }
                v = p;
            }
        } else if (handle instanceof org.domi.furnace.server.plugin.EntityHandle eh) {
            var gone = eh.removedServerEntity();
            if (gone != null) v = gone;
            else {
                if (!handle.isOwnedByCurrentThread()) throw notOwnerArg(what, "entity", handle);   // 소유 검사가 빌린다(RegionBorrow.claimChunk)
                v = org.domi.furnace.server.plugin.PluginHost.currentInternals().entityNow(handle, org.domi.furnace.server.entity.Entity.class);
            }
        } else {
            throw new PortRefused(what, "not an entity of this Furnace server (a detached or foreign handle): " + handle);
        }
        if (!type.isInstance(v)) {
            throw new PortRefused(what, "this server method takes a " + type.getSimpleName() + " here, not a " + v.getClass().getSimpleName()
                    + (v instanceof org.domi.furnace.server.entity.Player ? " (players are not accepted by this line yet)" : ""));
        }
        @SuppressWarnings("unchecked") T t = (T) v;
        return t;
    }

    /**
     * 창 줄의 플레이어 인자(서버 메서드가 {@code MenuPlayer} 를 받는다): 그 플레이어 연결의 MenuPlayer. 창 주인이면 이미 쥔 메뉴 잠금 안이다. 다른 플레이어여도
     * Paper 처럼 된다 — 그 플레이어의 메뉴 잠금을 이 줄이 끝날 때까지 쥔다({@link #argScope}, 잡는 규칙은 MenuLock R2: 바로 잡히면 통과, 기다려야 하면 두 플레이어가
     * 이 스레드 region 에 있어야 하고 아니면 ThreadOwnershipException). 접속이 끊긴 플레이어는 거절(연결이 없어 MenuPlayer 가 없다).
     */
    static org.domi.furnace.server.menu.MenuPlayer menuPlayerArg(org.domi.furnace.server.entity.Player p, String what) {
        var host = p.inventoryHost();
        var mp = host == null ? null : host.menuPlayer();
        if (mp == null || p.isDisconnected()) throw new PortRefused(what, "the player " + p.name() + " is not connected (no menu player)");
        if (!p.menuLock().isHeldByCurrentThread()) {
            ArgLocks scope = ARG_LOCKS.get();
            if (scope.depth == 0) throw new IllegalStateException(what + ": a menu player argument outside PortGuards.argScope (generator bug)");
            scope.held.push(p.menuLock().hold());
        }
        return mp;
    }

    /** 인자 바꾸기가 잡은 메뉴 잠금(다른 플레이어)을 줄이 끝날 때 푸는 구간. 생성 몸통이 엔티티 인자가 있는 줄을 감싼다. */
    public static ArgScope argScope() {
        ArgLocks s = ARG_LOCKS.get();
        s.depth++;
        s.marks.push(s.held.size());
        return s.scope;
    }

    private static final ThreadLocal<ArgLocks> ARG_LOCKS = ThreadLocal.withInitial(ArgLocks::new);

    private static final class ArgLocks {
        int depth;
        final java.util.ArrayDeque<org.domi.furnace.server.menu.MenuLock.Held> held = new java.util.ArrayDeque<>();
        final java.util.ArrayDeque<Integer> marks = new java.util.ArrayDeque<>();
        final ArgScope scope = new ArgScope(this);
    }

    /** {@link #argScope} 의 손잡이 — 닫으면 이 구간에서 잡은 잠금을 잡은 반대 순서로 푼다. */
    public static final class ArgScope implements AutoCloseable {
        private final ArgLocks s;

        private ArgScope(ArgLocks s) { this.s = s; }

        @Override
        public void close() {
            int mark = s.marks.pop();
            s.depth--;
            while (s.held.size() > mark) s.held.pop().close();
        }
    }

    private static ThreadOwnershipException notOwnerArg(String what, String who, org.domi.furnace.api.entity.Entity handle) {
        return new ThreadOwnershipException(what + ": " + who + " " + handle.uniqueId() + " belongs to another region that this thread could not borrow"
                + " (the regions wait for each other while holding a lock); call it on that entity's own scheduler (current thread: " + Thread.currentThread().getName() + ")");
    }

    /** 전역·region 틱 스레드인가(서로 기다리면 교착인 스레드). */
    static boolean isTickThread() {
        return GlobalThread.isGlobalThread() || RegionThread.isRegionThread() || Regionizer.isRegionWorkerThread();
    }

    private static CompletableFuture<Object> submit(WorldHandle h, int x, int y, int z, Supplier<Object> task) {
        CommandDrainGate.enterScope();   // ChunkInternalsImpl.submitAwaited 와 같다 — 기다리는 왕복이 명령 배수 예산을 쓴다
        try {
            return h.scheduler(new BlockPos(x, y, z)).submit(task);
        } finally {
            CommandDrainGate.exitScope();
        }
    }

    private static Object await(CompletableFuture<Object> f, String what, int x, int y, int z) {
        try {
            return f.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new PortRefused(what, "interrupted while waiting for the owning region of the block at " + x + ", " + y + ", " + z);
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException re) throw re;
            if (ex.getCause() instanceof Error e) throw e;
            throw new PortRefused(what, "failed on the owning region thread (the block at " + x + ", " + y + ", " + z + "): " + ex.getCause());
        } catch (TimeoutException ex) {
            throw new PortRefused(what, "the owning region did not answer within " + WAIT_SECONDS + " seconds (the block at " + x + ", " + y + ", " + z + ")");
        }
    }

    /** 서버가 만든 월드 손잡이. 아니면 PortRefused. */
    static WorldHandle handle(World w, String what) {
        if (w instanceof WorldHandle wh) return wh;
        throw new PortRefused(what, "not a world of this Furnace server: " + w);
    }
}
