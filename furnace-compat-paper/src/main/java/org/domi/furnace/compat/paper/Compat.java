// Furnace 객체 ↔ Bukkit 객체 변환 입구. 서버(Furnace 인스턴스)마다 따로 캐시를 둔다 — 시험처럼 서버를 여러 번 띄워도 낡은 핸들이 남지 않는다.
package org.domi.furnace.compat.paper;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.plugin.SimpleServicesManager;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.command.LegacyCommands;
import org.domi.furnace.compat.sched.LegacyScheduler;

public final class Compat {

    /** 플레이어 표를 훑어 접속이 끝난 것을 걷는 최소 문턱. 훑은 뒤에는 (남은 수 × 2) 로 올려 놓침마다 O(N) 이 되지 않게 한다. */
    private static final int PRUNE_AT = 1024;

    private static volatile State state;

    private Compat() {}

    /** 키(UUID)를 아는 약한 참조 — 회수 큐에서 나온 것으로 표 칸을 바로 찾는다. 동일성 비교({@code remove(key, ref)})를 쓰므로 equals 는 그대로. */
    private static final class EntityRef extends WeakReference<CraftEntity> {
        final UUID key;

        EntityRef(UUID key, CraftEntity referent, java.lang.ref.ReferenceQueue<CraftEntity> queue) {
            super(referent, queue);
            this.key = key;
        }
    }

    private static final class State {
        final Furnace furnace;
        final ConcurrentHashMap<String, CraftWorld> worlds = new ConcurrentHashMap<>();
        /**
         * 살아 있는 임시 월드(T-203 — NMS ServerLevel 생성자가 만든 것, 차원 키 furnace:scratch/n). 서버 월드 목록에 없어 따로 찾는다.
         * 약한 참조: 플러그인이 닫지 않고 버린 레벨은 GC 가 거두고 그때 닫는다(ServerLevel 의 Cleaner — Paper 에서도 버린 레벨은 GC 가 거둔다).
         */
        final ConcurrentHashMap<String, java.lang.ref.WeakReference<CraftWorld>> scratch = new ConcurrentHashMap<>();
        final ConcurrentHashMap<UUID, CraftPlayer> players = new ConcurrentHashMap<>();
        /**
         * 로그인·구성 단계의 플레이어(PlayerLoginEvent 가 받은 객체). 아직 접속자가 아니다 — 같은 UUID 의 접속자가 있어도 그 CraftPlayer 를 {@link #players} 에서
         * 밀어내지 않게 따로 두고, 월드에 들어오면 옮긴다.
         */
        final ConcurrentHashMap<org.domi.furnace.api.entity.Player, CraftPlayer> entering = new ConcurrentHashMap<>();
        /**
         * 월드에 없는 플레이어(NMS 로 만든 ServerPlayer — T-212, 접속이 끝났거나 새 접속에 밀려난 플레이어)의 CraftPlayer. 접속이 끊긴 것으로 보여 {@link #players} 정리에 지워지므로 따로 둔다.
         * 그 ServerPlayer 를 만든 플러그인이 놓으면 함께 사라지게 키·값 모두 약하게 든다(CraftPlayer 가 핸들을 쥐어 값이 강하면 키가 안 사라진다).
         */
        final java.util.Map<org.domi.furnace.api.entity.Player, java.lang.ref.WeakReference<CraftPlayer>> detached =
                java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
        /** Bukkit 에 보이는 월드(차원 키). null 이면 모두 보인다 — {@link Compat#hideWorldsForStartup}. 서버마다 따로(시험이 서버를 다시 띄워도 새지 않게). */
        volatile List<String> visibleWorlds;
        /** 감출 때 이미 있던 월드(기본 차원·데이터 팩 차원) — Paper 가 loadWorld0 에서 만드는 몫. 그 뒤에 올라온 월드는 추가 월드. */
        volatile List<String> startupWorlds = List.of();
        /** WorldInitEvent 를 보냈고 아직 WorldLoadEvent 를 보내지 않은 시작 월드(그 사이가 아니면 null). */
        volatile List<String> initializedWorlds;
        /** 감춘 사이 올라와 WorldLoadEvent 때 한 번 드러낼 추가 월드. */
        volatile List<String> extraWorlds = List.of();
        /** 다음에 플레이어 표를 훑는 크기 문턱(T-073) — 훑은 뒤 남은 수의 2배(최소 {@link #PRUNE_AT}). 경쟁해도 정리 시점만 달라질 뿐이라 volatile 만. */
        volatile int playerPruneAt = PRUNE_AT;
        /** 플레이어가 아닌 엔티티(H6: 같은 엔티티는 같은 CraftEntity → 같은 getHandle()). 서버 엔티티와 플러그인이 모두 놓으면 놓는다. */
        final ConcurrentHashMap<UUID, EntityRef> entities = new ConcurrentHashMap<>();
        /** 회수된 CraftEntity 의 {@link EntityRef} 가 오는 큐 — 놓칠 때 죽은 키만 걷는다(T-073: 살아 있는 감싸개가 많아도 전체를 훑지 않는다). */
        final java.lang.ref.ReferenceQueue<CraftEntity> entityQueue = new java.lang.ref.ReferenceQueue<>();

        /** 회수된 엔티티 감싸개의 표 칸을 걷는다 — 그 칸이 아직 그 참조일 때만(그 사이 새 감싸개로 바뀌었으면 건드리지 않는다). */
        void drainEntityQueue() {
            java.lang.ref.Reference<? extends CraftEntity> dead;
            while ((dead = entityQueue.poll()) != null) {
                EntityRef r = (EntityRef) dead;
                entities.remove(r.key, r);
            }
        }
        /** Bukkit 메타데이터(메모리에만, 서버마다 따로 — Paper 처럼 엔티티는 UUID·플레이어는 이름·월드는 UID·블록은 칸으로 가른다). */
        final org.bukkit.craftbukkit.metadata.EntityMetadataStore entityMetadata = new org.bukkit.craftbukkit.metadata.EntityMetadataStore();
        final org.bukkit.craftbukkit.metadata.PlayerMetadataStore playerMetadata = new org.bukkit.craftbukkit.metadata.PlayerMetadataStore();
        final org.bukkit.craftbukkit.metadata.WorldMetadataStore worldMetadata = new org.bukkit.craftbukkit.metadata.WorldMetadataStore();
        final org.bukkit.craftbukkit.metadata.BlockMetadataStore blockMetadata = new org.bukkit.craftbukkit.metadata.BlockMetadataStore();
        // 옛 스케줄러·명령·서비스는 쓰는 플러그인이 있을 때 처음 만든다(박동 하나를 전역에 걸기 때문)
        private volatile LegacyScheduler scheduler;
        private volatile org.domi.furnace.compat.sched.PaperSchedulers paperSchedulers;
        private volatile LegacyCommands commands;
        private volatile SimpleCommandMap commandMap;
        /** 서버가 직접 올리는 명령(commands.yml 별칭)의 주인. 서버마다 하나 — 정적에 두면 시험이 서버를 여럿 띄울 때 첫 서버를 붙잡는다. */
        private volatile BukkitPluginAdapter serverCommandOwner;

        synchronized BukkitPluginAdapter serverCommandOwner(java.util.function.Supplier<BukkitPluginAdapter> make) {
            if (serverCommandOwner == null) serverCommandOwner = make.get();
            return serverCommandOwner;
        }
        private volatile SimpleServicesManager services;
        private volatile CompatMessenger messenger;
        @SuppressWarnings("removal")
        private volatile org.bukkit.plugin.SimplePluginManager pluginManager;

        /** 상태 번호 → Material. 읽을 때 채운다(값이 정해져 있어 겹쳐 채워도 같다). 청크 다리가 없는 서버(시험용)면 chunks 가 null 이고 쓰지 않는다. */
        final Material[] materials;
        final org.domi.furnace.api.internal.ChunkInternals chunks;

        State(Furnace furnace) {
            this.furnace = furnace;
            org.domi.furnace.api.internal.ChunkInternals bridge = null;
            Material[] table = null;
            try {
                bridge = furnace.internals().chunks();
                table = new Material[furnace.blockTypes().stateCount()];
            } catch (UnsupportedOperationException noBridge) {
                bridge = null;
            }
            chunks = bridge;
            materials = table;
            installPermissionOverride(furnace, this);
        }

        synchronized LegacyScheduler scheduler() {
            // 월드를 감춘 시작 단계(onLoad·STARTUP·스폰 청크 준비) 동안은 Bukkit 예약 작업이 돌지 않는다(Paper 는 시작이 끝난 첫 틱부터)
            if (scheduler == null) scheduler = new LegacyScheduler(furnace, () -> visibleWorlds != null);
            return scheduler;
        }

        synchronized org.domi.furnace.compat.sched.PaperSchedulers paperSchedulers() {
            if (paperSchedulers == null) paperSchedulers = new org.domi.furnace.compat.sched.PaperSchedulers(furnace);
            return paperSchedulers;
        }

        synchronized LegacyCommands commands() {
            if (commands == null) commands = new LegacyCommands(furnace);
            return commands;
        }

        synchronized SimpleCommandMap commandMap() {
            if (commandMap == null) commandMap = new SimpleCommandMap(CraftServer.INSTANCE);
            return commandMap;
        }

        synchronized SimpleServicesManager services() {
            if (services == null) services = new SimpleServicesManager();
            return services;
        }

        @SuppressWarnings("removal")
        synchronized org.bukkit.plugin.SimplePluginManager pluginManager() {
            if (pluginManager == null) pluginManager = new org.bukkit.plugin.SimplePluginManager(CraftServer.INSTANCE, commandMap());
            return pluginManager;
        }

        synchronized CompatMessenger messenger() {
            if (messenger == null) messenger = new CompatMessenger(furnace);
            return messenger;
        }

        void close() {
            org.domi.furnace.compat.sched.PaperSchedulers ps = paperSchedulers;
            if (ps != null) {
                try {
                    ps.close();
                } catch (RuntimeException ignored) {
                    // 이미 닫혔을 수 있다
                }
            }
            LegacyScheduler sc = scheduler;
            if (sc != null) {
                try {
                    sc.close();
                } catch (RuntimeException ignored) {
                    // 이미 멈춘 서버의 박동이라 닫을 것이 없을 수 있다
                }
            }
        }
    }

    private static State state() {
        Furnace f = Furnace.server();
        State s = state;
        if (s == null || s.furnace != f) {
            synchronized (Compat.class) {
                s = state;
                if (s == null || s.furnace != f) {
                    if (s != null) s.close();   // 다른 서버로 바뀌었다(시험처럼 서버를 다시 띄움) — 옛 박동을 닫는다
                    state = s = new State(f);
                    CraftServer.INSTANCE.getCommandMap();   // Paper 의 CraftServer.commandMap 필드를 새 서버의 지도로(리플렉션으로 읽는 플러그인용)
                }
            }
        }
        return s;
    }

    /**
     * 서버 종료 중 플러그인이 모두 꺼진 뒤: 옛 Bukkit 비동기 작업이 끝나기를 최대 {@code maxMillis} 기다리고(Paper Wait-for-Async-Tasks-during-shutdown),
     * 비동기 풀을 닫는다. 옛 스케줄러를 쓴 적이 없으면(아직 안 만들었으면) 아무것도 안 한다.
     */
    public static void awaitAsyncTasksAtShutdown(Furnace server, long maxMillis) {
        State s = state;
        if (s == null || s.furnace != server) return;
        LegacyScheduler sc = s.scheduler;
        if (sc == null) {
            s.close();   // Paper 스케줄러 넷만 쓴 서버: 기다릴 옛 비동기 작업은 없다(Paper 도 FoliaAsyncScheduler 를 종료 때 기다리지 않는다) — 풀만 닫는다
            return;
        }
        try {
            sc.awaitAsyncWorkers(maxMillis);
        } finally {
            s.close();
        }
    }

    /**
     * 개발 모드 핫 리로드: 방금 끈 플러그인의 옛 Bukkit 비동기 작업이 끝나기를 최대 {@code maxMillis} 기다린다(남으면 Nag). 풀은 닫지 않는다.
     * 옛 스케줄러를 쓴 적이 없으면 아무것도 안 한다.
     */
    public static void awaitPluginAsyncTasks(Furnace server, java.util.Collection<org.domi.furnace.api.plugin.FurnacePlugin> plugins, long maxMillis) {
        State s = state;
        if (s == null || s.furnace != server) return;
        LegacyScheduler sc = s.scheduler;
        if (sc != null) sc.awaitAsyncWorkers(plugins, maxMillis);
        // Paper CraftServer.reload 처럼 메타데이터를 뗀다 — 값이 그 플러그인의 객체면 약한 표여도 옛 클래스로더가 영영 남는다
        for (var p : plugins) {
            if (!(p instanceof BukkitPluginAdapter a) || a.javaPlugin() == null) continue;
            s.entityMetadata.removeAll(a.javaPlugin());
            s.playerMetadata.removeAll(a.javaPlugin());
            s.worldMetadata.removeAll(a.javaPlugin());
            s.blockMetadata.removeAll(a.javaPlugin());
        }
    }

    /** 호환 모듈 전용 — 지금 떠 있는 Furnace 서버. */
    public static Furnace furnace() { return state().furnace; }

    /** 지금 서버의 옛 스케줄러(BukkitScheduler 의 바닥). */
    public static LegacyScheduler scheduler() { return state().scheduler(); }

    /** 지금 서버의 Paper 스케줄러 넷(getAsyncScheduler 등의 바닥). */
    static org.domi.furnace.compat.sched.PaperSchedulers paperSchedulers() { return state().paperSchedulers(); }

    /** 지금 서버의 옛 명령 지도(명령 트리에 붙이는 바닥). */
    static LegacyCommands commands() { return state().commands(); }

    /** 지금 서버의 Bukkit 명령 지도. */
    public static SimpleCommandMap commandMap() { return state().commandMap(); }

    static BukkitPluginAdapter serverCommandOwner(java.util.function.Supplier<BukkitPluginAdapter> make) { return state().serverCommandOwner(make); }

    /** 지금 서버의 서비스 지도. */
    public static SimpleServicesManager services() { return state().services(); }

    /** 지금 서버의 Bukkit 플러그인 관리자(Bukkit.getPluginManager()). */
    @SuppressWarnings("removal")
    public static org.bukkit.plugin.SimplePluginManager pluginManager() { return state().pluginManager(); }

    /** 지금 서버의 플러그인 메신저. */
    public static CompatMessenger messenger() { return state().messenger(); }

    /** 지금 서버의 엔티티 메타데이터(CraftServer#getEntityMetadata). */
    public static org.bukkit.craftbukkit.metadata.EntityMetadataStore entityMetadata() { return state().entityMetadata; }

    /** 지금 서버의 플레이어 메타데이터(CraftServer#getPlayerMetadata). */
    public static org.bukkit.craftbukkit.metadata.PlayerMetadataStore playerMetadata() { return state().playerMetadata; }

    /** 지금 서버의 월드 메타데이터(CraftServer#getWorldMetadata). */
    public static org.bukkit.craftbukkit.metadata.WorldMetadataStore worldMetadata() { return state().worldMetadata; }

    /** 지금 서버의 블록 메타데이터(CraftWorld#getBlockMetadata 를 월드 UID 로 합친 것). */
    public static org.bukkit.craftbukkit.metadata.BlockMetadataStore blockMetadata() { return state().blockMetadata; }

    // ------------------------------------------------------------------ 월드

    /** 차원 키(minecraft:overworld)로. 없으면 null. */
    public static World world(String dimension) {
        if (dimension == null) return null;
        State s = state();
        CraftWorld sc = scratchOf(s, dimension);
        if (sc != null) return sc;
        CraftWorld w = s.worlds.get(dimension);
        org.domi.furnace.api.world.World fw = s.furnace.world(dimension);
        if (fw == null) {
            s.worlds.remove(dimension);
            return null;
        }
        if (w == null || w.furnaceHandle() != fw) {
            CraftWorld made = w = new CraftWorld(fw);
            s.worlds.put(dimension, w);
            // 내린 월드를 붙들지 않는다 — 다음에 그 이름을 물을 때까지 서버 월드(생성기·청크, 하나에 수십 MB)가 통째로 남았다
            s.furnace.internals().whenUnloaded(fw, () -> {
                s.worlds.remove(dimension, made);
                s.blockMetadata.worldUnloaded(made);
            });
        }
        return w;
    }

    public static World world(org.domi.furnace.api.world.World w) { return w == null ? null : world(w.dimension()); }

    /** 차원 키의 Furnace 월드(임시 월드 포함 — {@link #world(String)} 와 같은 범위). 없으면 null. */
    public static org.domi.furnace.api.world.World furnaceWorld(String dimension) {
        if (dimension == null) return null;
        State s = state();
        CraftWorld sc = scratchOf(s, dimension);
        return sc != null ? sc.furnaceHandle() : s.furnace.world(dimension);
    }

    private static CraftWorld scratchOf(State s, String dimension) {
        var ref = s.scratch.get(dimension);
        return ref == null ? null : ref.get();
    }

    /** 임시 월드를 차원 키로 찾을 수 있게 한다(T-203). 월드 목록·이름 찾기에는 나오지 않는다. */
    public static void scratchOpened(CraftWorld w) { state().scratch.put(w.furnaceHandle().dimension(), new java.lang.ref.WeakReference<>(w)); }

    /** 닫은(또는 GC 가 거둔) 임시 월드를 뗀다. */
    public static void scratchClosed(String dimension) { state().scratch.remove(dimension); }

    /**
     * 월드 이름(world, world_nether)으로, 대소문자 무시(Paper CraftServer#getWorld 는 소문자로 찾는다 — 서버는 대소문자만 다른 두 월드를 막는다).
     * 없으면 null. load: STARTUP 플러그인을 켜는 동안 아직 안 보이는 월드도 null.
     */
    public static World worldNamed(String name) {
        org.domi.furnace.api.world.World w = state().furnace.worldNamed(name);
        if (w == null) {
            for (var c : state().furnace.worlds()) {
                if (c.name().equalsIgnoreCase(name)) {
                    w = c;
                    break;
                }
            }
        }
        return w == null || !worldVisible(w.dimension()) ? null : world(w);
    }

    // ------------------------------------------------------------------ load: STARTUP 단계의 월드 보이기

    /*
     * Paper 는 모든 플러그인의 onLoad 와 load: STARTUP 플러그인의 onEnable 을 월드를 만들기 전에 부르므로 그동안 Bukkit.getWorlds() 가
     * 비어 있고, 그 뒤 월드를 하나씩 목록에 넣으면서 WorldInitEvent 를 보낸다(Paper "Put world into worldlist before initing the world").
     * Furnace 는 월드가 이미 돌고 있으니 그 단계 동안 Bukkit 쪽에서만 감춘다.
     */

    /** 이 차원의 월드가 지금 Bukkit 에 보이는가. */
    public static boolean worldVisible(String dimension) {
        List<String> v = state().visibleWorlds;
        return v == null || v.contains(dimension);
    }

    /** 플러그인 onLoad·STARTUP onEnable 단계라 월드를 감춘 중인가. */
    public static boolean startupWorldsPending() { return state().visibleWorlds != null; }

    /** 서버 시작에서 플러그인 onLoad 직전 — 월드를 감추고, 지금 있는 월드를 Paper 가 처음 만드는 몫으로 기억한다. */
    static void hideWorldsForStartup(org.domi.furnace.api.Furnace server) {
        State st = state();
        List<String> dims = new ArrayList<>();
        for (var w : server.worlds()) dims.add(w.dimension());
        st.startupWorlds = List.copyOf(dims);
        st.visibleWorlds = List.of();
    }

    /**
     * Paper MinecraftServer.initWorld 몫 — load: STARTUP 플러그인을 다 켠 뒤, 서버가 기본 월드의 처음 스폰을 찾고 스폰 청크를 만들기 전:
     * 처음 만드는 몫의 월드마다 목록에 넣고 WorldInitEvent(처리기가 생성 문맥을 바꿔 끼웠으면 서버 생성에 잇는다 — 스폰 청크부터 그 생성기로).
     * 받는 것은 그때 처리기를 단 플러그인(onLoad 에서 단 것과 STARTUP 플러그인)뿐이다(Paper 와 같다). 한 번만 돈다.
     */
    static void initWorldsAfterStartup(org.domi.furnace.api.Furnace server) {
        State st = state();
        if (st.visibleWorlds == null || st.initializedWorlds != null) return;
        List<String> first = st.startupWorlds;
        List<String> extra = new ArrayList<>();
        for (var w : server.worlds()) if (!first.contains(w.dimension())) extra.add(w.dimension());
        st.initializedWorlds = first;
        st.extraWorlds = extra;
        List<String> shown = new java.util.concurrent.CopyOnWriteArrayList<>();
        st.visibleWorlds = shown;
        try {
            for (String d : first) {
                shown.add(d);
                World w = world(d);
                if (w != null) {
                    org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.WorldInitEvent(w));
                    org.domi.furnace.compat.nms.NmsGeneratorSwap.afterWorldInit(w);   // 처리기가 생성 문맥을 바꿔 끼웠으면 서버 생성에 잇는다
                }
            }
        } finally {
            st.visibleWorlds = null;
            st.startupWorlds = List.of();
        }
    }

    /**
     * Paper MinecraftServer.loadWorld0 의 뒤 몫 — 스폰 청크를 만든 뒤(prepareLevels) 월드마다 WorldLoadEvent. 아직 {@link #initWorldsAfterStartup}
     * 이 돌지 않았으면 먼저 돌린다. Furnace 는 이 월드들의 Furnace WorldLoadEvent 를 보내지 않으므로 Bukkit 이벤트를 여기서 직접 부른다.
     * 감춘 사이 올라온 추가 월드(worlds.autoload)는 그 뒤 WorldInitEvent·WorldLoadEvent 를 한 번 보낸다(감춘 동안의 Furnace 이벤트는 넘기지 않았다).
     */
    static void revealWorldsAfterStartup(org.domi.furnace.api.Furnace server) {
        initWorldsAfterStartup(server);
        State st = state();
        List<String> first = st.initializedWorlds;
        if (first == null) return;
        List<String> extra = st.extraWorlds;
        st.initializedWorlds = null;
        st.extraWorlds = List.of();
        for (String d : first) {
            World w = world(d);
            if (w != null) org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.WorldLoadEvent(w));
        }
        for (String d : extra) {   // 감춘 사이 올라온 추가 월드: Furnace WorldInitEvent·WorldLoadEvent 를 넘기지 않았으니 여기서 한 번(Paper 순서)
            World w = world(d);
            if (w == null) continue;
            org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.WorldInitEvent(w));
            org.domi.furnace.compat.nms.NmsGeneratorSwap.afterWorldInit(w);
            org.bukkit.Bukkit.getPluginManager().callEvent(new org.bukkit.event.world.WorldLoadEvent(w));
        }
    }

    // ------------------------------------------------------------------ 위치·블록

    public static org.bukkit.Location location(org.domi.furnace.api.world.Location l) {
        if (l == null) return null;
        return new org.bukkit.Location(world(l.world()), l.x(), l.y(), l.z(), l.yaw(), l.pitch());
    }

    public static org.domi.furnace.api.world.Location location(org.bukkit.Location l) {
        if (l == null) return null;
        World w = l.getWorld();
        if (w == null) throw new IllegalArgumentException("a Location without a world cannot be converted: " + l);
        return new org.domi.furnace.api.world.Location(dimension(w), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    /** Bukkit 월드의 차원 키. */
    public static String dimension(World w) {
        if (w instanceof CraftWorld c) return c.furnaceHandle().dimension();
        org.domi.furnace.api.world.World f = state().furnace.worldNamed(w.getName());
        if (f == null) throw new IllegalArgumentException("world unknown to Furnace: " + w.getName());
        return f.dimension();
    }

    public static Block block(String dimension, BlockPos pos) { return org.bukkit.craftbukkit.block.CraftBlock.of(dimension, pos); }

    /**
     * 이 스레드가 이미 가진 칸의 Material — 손잡이·스냅샷을 거치지 않고 상태 번호로 바로. 모르면(다른 스레드 것, 안 올라온 청크, Bukkit 에 없는 블록) null 이고
     * 부르는 쪽이 {@code Block#data} 로 간다.
     */
    public static Material ownedMaterial(String dimension, org.domi.furnace.api.world.BlockPos pos) {
        State s = state();
        if (s.chunks == null) return null;
        org.domi.furnace.api.world.World w = s.furnace.world(dimension);
        int id = w == null ? -1 : s.chunks.ownedBlockState(w, pos.x(), pos.y(), pos.z());
        if (id < 0 || id >= s.materials.length) return null;
        Material m = s.materials[id];
        if (m == null) {
            var data = s.furnace.blockTypes().byStateId(id).orElse(null);
            if (data == null) return null;
            s.materials[id] = m = material(data.type());
        }
        return m;
    }

    /** minecraft:stone → STONE. 모르는 종류(플러그인 블록)는 AIR 가 아니라 null 이 아닌 값을 줄 수 없어 UnsupportedFeature. */
    public static Material material(String blockType) {
        if (blockType == null) throw new UnsupportedFeature("Material null", "no block type");   // 옛 길(matchMaterial(null) == null)과 같은 예외
        Material m = MATERIALS.get(blockType);
        if (m != null) return m;
        m = Material.matchMaterial(blockType);
        if (m == null) throw new UnsupportedFeature("Material " + blockType, "block is not in the Bukkit Material enum (data pack or plugin block)");
        // 정식 키(minecraft:stone)로 찾은 것만 담는다 — 없는 종류는 지금처럼 부를 때마다 예외이고, matchMaterial 이 받아주는 다른 철자("STONE" 등)는 담지 않아
        // 플러그인이 만든 임의 문자열로 표가 자라지 않는다. 서버가 상태 번호별로 같은 BlockData(같은 type 문자열)를 주므로 키 해시가 이미 계산돼 있다.
        if (blockType.equals(m.getKey().toString())) MATERIALS.putIfAbsent(blockType, m);
        return m;
    }

    /** 블록 종류 키 → Material. 정식 키만 담으므로 Material 수(블록 약 1100개)를 넘지 않는다. */
    private static final java.util.concurrent.ConcurrentHashMap<String, Material> MATERIALS = new java.util.concurrent.ConcurrentHashMap<>(2048);

    // ------------------------------------------------------------------ 엔티티·플레이어

    public static org.bukkit.entity.Player player(org.domi.furnace.api.entity.Player p) {
        if (p == null) return null;
        State s = state();
        if (!p.isOnline()) {   // 월드에 없는 플레이어면 그것을 만든 CraftPlayer(그 getHandle 이 플러그인의 ServerPlayer 객체)
            CraftPlayer d = detachedOf(s, p);
            if (d != null) return d;
            if (s.detached.containsKey(p)) return afterGone(s, p);
        }
        CraftPlayer c = s.players.get(p.uniqueId());
        if (c != null && c.furnaceHandle() == p) return c;
        CraftPlayer early = entering(s, p);
        if (early != null) return early;
        if (c != null && !p.isOnline() && c.furnaceHandle().isOnline()) return afterGone(s, p);   // 다시 들어온 사람의 객체를 옛 접속의 늦은 이벤트가 밀어내지 않게
        int size = s.players.size();
        if (size > s.playerPruneAt) {
            s.players.values().removeIf(x -> {
                if (x.furnaceHandle().isOnline()) return false;
                x.retire();
                return true;
            });
            // 훑어도 안 줄면(접속 중인 것이 많음) 다음 훑기를 2배 크기로 미룬다 — 놓칠 때마다 O(N) 이 되지 않게(분할 상환)
            s.playerPruneAt = Math.max(PRUNE_AT, s.players.size() * 2);
        } else if (size <= PRUNE_AT && s.playerPruneAt != PRUNE_AT) {
            s.playerPruneAt = PRUNE_AT;
        }
        // 새 객체는 표 밖에서 만든다 — CraftPlayer 생성은 권한 계산(플러그인 권한 객체 만들기, 접속자 순회)을 부르므로 표의 칸 잠금 안에서 하면
        // "Recursive update" 가 나거나 두 스레드가 서로의 칸을 기다린다. 두 스레드가 동시에 와도 putIfAbsent·replace 로 하나만 남기고 진 쪽은 걷는다.
        CraftPlayer fresh = null;
        while (true) {
            CraftPlayer cur = s.players.get(p.uniqueId());
            if (cur != null && cur.furnaceHandle() == p) {
                if (fresh != null && fresh != cur) {   // 동시에 만든 쪽이 먼저 올렸다
                    fresh.retire();
                    // 진 쪽은 이긴 쪽과 equals 가 같아(같은 UUID·핸들) 생성자의 clearPermissions·retire 가 이긴 쪽의 구독 칸을 지웠을 수 있다 — 이긴 객체 키로 다시 건다
                    cur.recalculatePermissions();
                }
                return cur;
            }
            // 플러그인이 만들어 접속시킨 플레이어(placeNewPlayer)는 플러그인의 CraftPlayer 가 그대로 손잡이다(Paper). 표에 없을 때만 찾으므로 빠른 길은 그대로다
            CraftPlayer made = fresh == null ? detachedOf(s, p) : null;
            if (fresh == null) fresh = made != null ? made : create(p);
            if (cur == null) {
                if (s.players.putIfAbsent(p.uniqueId(), fresh) != null) continue;
            } else if (s.players.replace(p.uniqueId(), cur, fresh)) {
                replacedBy(s, cur);
            } else {
                continue;
            }
            if (made != null) made.recalculatePermissions();   // 월드 밖에서 만든 객체 — 접속자로서 다시 계산한다
            releaseWhenGone(s, p);
            return fresh;
        }
    }

    /** 접속이 끝나면 표가 놓는다 — 붙들고 있으면 나간 사람의 서버 플레이어(발전 과제·인벤토리 …)가 표를 훑을 때까지 통째로 남는다. */
    private static void releaseWhenGone(State s, org.domi.furnace.api.entity.Player p) {
        s.furnace.internals().whenGone(p, () -> release(s, p));
    }

    /** 접속이 끝난 플레이어의 CraftPlayer 를 약하게만 든다: 플러그인이 아직 들고 있으면 늘 그 객체이고, 아무도 안 들면 거둬진다. */
    private static void release(State s, org.domi.furnace.api.entity.Player p) {
        CraftPlayer c = s.players.get(p.uniqueId());
        if (c == null || c.furnaceHandle() != p) return;
        s.detached.put(p, new java.lang.ref.WeakReference<>(c));   // 표에서 빼기 전에 — 그 사이 물어도 같은 객체
        s.players.remove(p.uniqueId(), c);
    }

    /** 접속이 끝나 거둬진 CraftPlayer 를 다시 만든다(핸들만 들고 있던 플러그인이 물었다) — 표에 올리지 않고 약하게 든다. */
    private static CraftPlayer afterGone(State s, org.domi.furnace.api.entity.Player p) {
        CraftPlayer fresh = create(p);
        fresh.clearPermissionState();   // 퇴장한 플레이어는 권한 구독이 없다(Paper disconnect)
        synchronized (s.detached) {
            CraftPlayer cur = detachedOf(s, p);
            if (cur != null) return cur;
            s.detached.put(p, new java.lang.ref.WeakReference<>(fresh));
            return fresh;
        }
    }

    /** 로그인·구성 단계 플레이어의 CraftPlayer(처음이면 만든다). 월드에 들어왔으면 그 객체를 접속자 표로 옮겨 준다. 둘 다 아니면 null. */
    private static CraftPlayer entering(State s, org.domi.furnace.api.entity.Player p) {
        CraftPlayer c = s.entering.isEmpty() ? null : s.entering.get(p);
        if (!isEntering(p)) {
            if (c == null) return null;
            if (c.peekHandle() instanceof net.minecraft.server.level.ServerPlayer sp) sp.furnaceEntered();
            CraftPlayer old = s.players.put(p.uniqueId(), c);
            if (old != null && old != c) replacedBy(s, old);
            s.entering.remove(p, c);
            releaseWhenGone(s, p);
            return c;
        }
        if (c != null) return c;
        forgetGoneEntering();
        org.domi.furnace.compat.nms.ServerChannels.install();   // 월드에 들어갈 때 entered 가 불리게
        CraftPlayer fresh = create(p);
        CraftPlayer won = s.entering.putIfAbsent(p, fresh);
        if (won == null) return fresh;
        fresh.retire();
        won.recalculatePermissions();   // player 와 같은 까닭 — 진 쪽이 이긴 쪽의 구독 칸을 지웠을 수 있다
        return won;
    }

    /** 옛 접속의 객체가 표에서 밀려났다: 권한 구독·거울을 걷는다(새 객체는 다른 핸들이라 영향 없다). */
    private static void replacedBy(State s, CraftPlayer old) {
        old.retire();
        s.detached.put(old.furnaceHandle(), new java.lang.ref.WeakReference<>(old));
    }

    /** 로그인 단계에서 만든 플레이어가 월드에 들어간다(첫 플레이 패킷 전) — 그 객체를 접속자 표로 옮기고 NMS 연결을 단다. */
    public static void entered(org.domi.furnace.api.entity.Player p) {
        State s = state;
        if (s != null && !s.entering.isEmpty()) entering(s, p);
    }

    /** 로그인·구성 단계의 플레이어인가. */
    public static boolean isEntering(org.domi.furnace.api.entity.Player p) {
        try {
            return org.domi.furnace.compat.CompatInternals.get().lifecycle().isEntering(p);
        } catch (UnsupportedOperationException e) {
            return false;   // 접속 단계가 없는 서버(시험용 가짜 등)
        }
    }

    /** 월드에 들어오기 전에 끊긴 접속의 CraftPlayer 를 걷는다. */
    static void forgetGoneEntering() {
        State s = state;
        if (s == null || s.entering.isEmpty()) return;
        s.entering.forEach((p, c) -> {
            if (!p.isOnline() && s.entering.remove(p, c)) c.retire();
        });
    }

    /**
     * 호환 모듈 전용(T-212): NMS 로 만든 ServerPlayer 의 서버 플레이어(월드에 없는 것)를 감싼다. 같은 핸들은 늘 이 CraftPlayer 로 돌아온다
     * ({@link #player} — 이벤트의 플레이어 칸도 이것).
     */
    public static CraftPlayer detachedPlayer(org.domi.furnace.api.entity.Player p) {
        State s = state();
        CraftPlayer c = create(p);
        s.detached.put(p, new java.lang.ref.WeakReference<>(c));
        return c;
    }

    /** 호환 모듈 전용: NMS 로 만든 {@code Player}(접속한 플레이어가 아닌 사람 모양 객체)의 서버 플레이어를 감싼다. 표에 올리지 않는다(이벤트에 나오지 않는다). */
    public static org.bukkit.craftbukkit.entity.CraftHumanEntity detachedHuman(org.domi.furnace.api.entity.Player p) {
        return new org.bukkit.craftbukkit.entity.CraftHumanEntity(p);
    }

    /** 호환 모듈 전용: 플러그인이 만든 CraftPlayer 하위 객체를 그 월드 밖 플레이어의 CraftPlayer 로 삼는다(앞서 {@link #detachedPlayer} 가 만든 것 대신). */
    public static void adoptDetachedPlayer(CraftPlayer c) {
        state().detached.put(c.furnaceHandle(), new java.lang.ref.WeakReference<>(c));
    }

    /**
     * 호환 모듈 전용(T-212): 그 UUID·그 차원 키의, NMS 로 만든 월드에 없는 플레이어의 CraftPlayer(없으면 null). 투사체의 쏜 쪽 찾기 —
     * Paper {@code Projectile#getOwner} 는 쏜 객체를 들고 있어 가짜 플레이어도 돌려준다. FAWE 는 월드마다 같은 UUID 의 가짜를 하나씩 만든다.
     */
    public static CraftPlayer detachedPlayer(java.util.UUID id, String dimension) {
        State s = state();
        if (s.detached.isEmpty()) return null;
        synchronized (s.detached) {
            for (var e : s.detached.entrySet()) {
                var p = e.getKey();
                if (p == null || !p.uniqueId().equals(id) || !p.location().world().equals(dimension)) continue;
                CraftPlayer c = e.getValue().get();
                if (c != null) return c;
            }
        }
        return null;
    }

    private static CraftPlayer detachedOf(State s, org.domi.furnace.api.entity.Player p) {
        if (s.detached.isEmpty()) return null;
        var r = s.detached.get(p);
        return r != null ? r.get() : null;
    }

    /** 이 스레드가 CraftPlayer 를 만드는 중인 핸들들(생성 중 권한 계산이 같은 플레이어를 다시 감싸지 않게). 겹쳐 만드는 일이 드물어 작은 목록이면 된다. */
    private static final ThreadLocal<java.util.ArrayList<org.domi.furnace.api.entity.Player>> CREATING = new ThreadLocal<>();

    private static CraftPlayer create(org.domi.furnace.api.entity.Player p) {
        java.util.ArrayList<org.domi.furnace.api.entity.Player> creating = CREATING.get();
        if (creating == null) CREATING.set(creating = new java.util.ArrayList<>(2));
        for (var c : creating) {
            if (c == p) throw new IllegalStateException("the same player cannot be wrapped again while a CraftPlayer is being created: " + p.name());
        }
        creating.add(p);
        try {
            return new CraftPlayer(p);
        } finally {
            creating.remove(creating.size() - 1);
            if (creating.isEmpty()) CREATING.remove();
        }
    }

    /**
     * 접속자의 CraftPlayer 들(권한 구독자 보충용). 생성 밖(플러그인이 부를 때)에는 접속자 전원을 감싼다 — Paper 에서는 접속자 전원이 CraftPlayer 를 가져
     * 구독 목록에 모두 든다. 이 스레드가 CraftPlayer 를 만드는 중(권한 계산)에는 이미 감싼 것만 본다: Paper 는 새 플레이어의 CraftPlayer 를 접속자 목록에 넣기
     * 전에 만들므로 그 플레이어는 목록에 없고, 안 감싼 접속자는 Bukkit 권한 상태가 없어 다시 계산할 것이 없으며 감쌀 때 올라간 노드로 처음부터 계산한다.
     * 생성 중에도 전원을 감싸면 첫 감싸기가 접속자 수만큼 중첩된다(재계산 N², 스택 깊이 N).
     */
    public static java.util.List<org.bukkit.entity.Player> onlinePlayersSettled() {
        boolean creating = CREATING.get() != null;
        java.util.ArrayList<org.bukkit.entity.Player> out = new java.util.ArrayList<>();
        for (org.domi.furnace.api.entity.Player p : furnace().onlinePlayers()) {
            org.bukkit.entity.Player c = creating ? existingPlayer(p) : player(p);
            if (c != null) out.add(c);
        }
        return out;
    }

    /** 로그인이 거부된 접속의 CraftPlayer 를 표에서 꺼내 권한 구독·거울을 걷는다(그 접속 것일 때만 — 같은 UUID 의 다른 접속은 두고). */
    static void forgetDenied(org.domi.furnace.api.entity.Player p) {
        State s = state;
        if (s == null || p == null) return;
        CraftPlayer early = s.entering.remove(p);
        if (early != null) early.retire();
        s.players.computeIfPresent(p.uniqueId(), (k, cur) -> {
            if (cur.furnaceHandle() != p) return cur;
            cur.retire();
            return null;
        });
    }

    /**
     * 접속이 끝났다 — NMS 연결의 가상 채널을 닫아 패킷 라이브러리가 자기 처리기를 걷게 하고, Paper(PlayerList.remove → CraftPlayer.disconnect)처럼
     * Bukkit 권한 계산·구독을 걷는다. 퇴장 정리 구독({@link EventBridge#watchQuit})이 Bukkit 퇴장 처리기들 맨 뒤에 있어, 처리기들은 권한을 아직 본다.
     */
    static void disconnected(org.domi.furnace.api.entity.Player p) {
        CraftPlayer c = existingPlayer(p);
        if (c == null) return;
        c.disconnected();
        c.clearPermissionState();
    }

    /**
     * 이미 감싼 CraftPlayer 만 준다(새로 만들지 않는다) — 권한 판정 경로에서 부르므로 CraftPlayer 생성(권한 계산)으로 되돌아가지 않게.
     * 접속이 바뀐(핸들이 다른) 옛 객체는 null.
     */
    static CraftPlayer existingPlayer(org.domi.furnace.api.entity.Player p) {
        State s = state;
        if (s == null) return null;
        CraftPlayer c = s.players.get(p.uniqueId());
        if (c != null && c.furnaceHandle() == p) return c;
        if (!s.entering.isEmpty() && (c = s.entering.get(p)) != null) return c;
        return p.isOnline() ? null : detachedOf(s, p);
    }

    /**
     * 권한 플러그인(LuckPerms 등)이 {@code CraftHumanEntity.perm} 을 자기 PermissibleBase 하위 클래스로 바꿔 끼웠으면, Furnace 의 권한 판정
     * (Furnace 플러그인·Furnace 명령이 묻는 것)도 그 객체에 맡긴다 — Bukkit 서버에서 모든 hasPermission 이 그 객체로 가는 것과 같게.
     * 바꿔 끼우지 않았으면(정확히 PermissibleBase) 맡지 않는다. 그때는 Bukkit PermissibleBase 가 거꾸로 Furnace 판정에 묻는다.
     */
    private static void installPermissionOverride(Furnace furnace, State owner) {
        org.domi.furnace.api.permission.PermissionManager pm;
        try {
            pm = furnace.permissions();
            pm.setOverride(new org.domi.furnace.api.permission.PermissionOverride() {
                /** 안전망: 끼운 객체가 어떤 길로든 다시 Furnace 판정에 묻으면 그 안쪽은 맡지 않는다(재귀 고리 끊기, PR #210 검토 R1). */
                private final ThreadLocal<Boolean> inside = new ThreadLocal<>();

                @Override
                public Boolean hasPermission(org.domi.furnace.api.permission.Permissible subject, String node) {
                    org.bukkit.permissions.PermissibleBase pb = injected(subject);
                    if (pb == null) return null;
                    inside.set(Boolean.TRUE);
                    try { return pb.hasPermission(node); } finally { inside.remove(); }
                }

                @Override
                public Boolean isPermissionSet(org.domi.furnace.api.permission.Permissible subject, String node) {
                    org.bukkit.permissions.PermissibleBase pb = injected(subject);
                    if (pb == null) return null;
                    inside.set(Boolean.TRUE);
                    try { return pb.isPermissionSet(node); } finally { inside.remove(); }
                }

                private org.bukkit.permissions.PermissibleBase injected(org.domi.furnace.api.permission.Permissible subject) {
                    if (inside.get() != null || state != owner || !(subject instanceof org.domi.furnace.api.entity.Player p)) return null;
                    CraftPlayer c = existingPlayer(p);
                    if (c == null) return null;
                    org.bukkit.permissions.PermissibleBase pb = c.permissible();
                    return pb == null || pb.getClass() == org.bukkit.permissions.PermissibleBase.class ? null : pb;
                }
            });
        } catch (UnsupportedOperationException e) {
            // 권한 판정을 넘겨받지 못하는 서버(시험용 가짜 등) — Bukkit 쪽 PermissibleBase 만 바뀐다
        }
    }

    /** 시험용 — 엔티티 감싸개 표의 칸 수(회수됐어도 아직 안 걷은 칸 포함). */
    static int entityCacheSize() { return state().entities.size(); }

    /** 시험용 — 플레이어 감싸개 표의 칸 수. */
    static int playerCacheSize() { return state().players.size(); }

    /** 시험용 — 다음에 플레이어 표를 훑는 크기 문턱. */
    static int playerPruneAt() { return state().playerPruneAt; }

    /** UUID 조회가 소유 region 의 답을 기다리는 한도(ms) — 틱 스레드가 아닌 쪽만 기다린다. */
    private static final long UUID_LOOKUP_WAIT_MILLIS = Long.getLong("furnace.compat.entityLookupWaitMillis", 1_000L);

    /**
     * 그 월드에서 UUID 로 엔티티·플레이어를 찾는다(Paper ServerLevel#getEntity(UUID) / World#getEntity(UUID) 자리, T-040b). 결과는 그 순간 월드에 무엇이
     * 있는가와 부른 스레드로만 정해진다 — 전에 감싼 적이 있는가(약한 캐시)에는 기대지 않는다:
     *  - 틱 스레드(region·전역 빌림 구간): 그 엔티티를 가진 region 에서 부르면 찾는다. 다른 region 에 있으면 null — 서버 자신의 투사체 주인 찾기
     *    (ChunkLevel.getTargetableByUuid)도 다른 region 은 보지 않으므로 게임 판정과 같은 답이다.
     *  - 그 밖의 스레드(비동기 작업 등): 소유 region 의 답을 잠깐 기다린다(한도 넘으면 null).
     * 플레이어는 어느 스레드에서나 찾는다.
     */
    public static org.bukkit.entity.Entity entityByUuid(org.domi.furnace.api.world.World w, UUID id) {
        if (w == null || id == null) return null;
        java.util.Optional<org.domi.furnace.api.entity.Entity> found;
        try {
            found = w.entityByUuidNow(id);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            if (org.domi.furnace.compat.thread.PrimaryThread.isPrimary() || org.domi.furnace.api.Furnace.server().scheduler().isTickThread()) return null;
            try {
                found = w.entityByUuid(id).get(UUID_LOOKUP_WAIT_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return null;
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException late) {
                return null;
            }
        }
        return found.map(Compat::entity).orElse(null);
    }

    /** 이미 만들어 둔 그 UUID 의 Bukkit 엔티티(플레이어 아닌 것만, 없으면 null). 새로 만들지 않는다 — 어느 스레드나 된다. */
    public static CraftEntity cachedEntity(UUID id) {
        EntityRef ref = state().entities.get(id);
        return ref == null ? null : ref.get();
    }

    public static org.bukkit.entity.Entity entity(org.domi.furnace.api.entity.Entity e) {
        if (e == null) return null;
        if (e instanceof org.domi.furnace.api.entity.Player p) return player(p);
        if (e instanceof org.domi.furnace.compat.nms.DetachedEntityHandle d && d.stillDetached()) return (org.bukkit.entity.Entity) d.bukkitEntity();   // 월드 밖에서 만든 그 객체
        State s = state();
        Class<? extends CraftEntity> kind = craftClass(e);
        EntityRef ref = s.entities.get(e.uniqueId());
        CraftEntity c = ref == null ? null : ref.get();
        if (c != null && c.getClass() == kind) {
            c.furnaceHandle(e);   // 같은 엔티티의 새 스냅샷(옛 것이면 버린다)
            e.retainPluginView(c);
            return c;
        }
        s.drainEntityQueue();   // 회수된 감싸개의 칸만 걷는다 — 크기와 무관하게 O(회수된 수)
        // 없거나 지워졌을 때만 원자적으로 새로 만든다 — 동시에 처음 감싸도 CraftEntity(=getHandle 정체성)가 하나다
        CraftEntity[] out = new CraftEntity[1];
        s.entities.compute(e.uniqueId(), (k, r) -> {
            CraftEntity cur = r == null ? null : r.get();
            if (cur != null && cur.getClass() == kind) {
                cur.furnaceHandle(e);
                out[0] = cur;
                return r;
            }
            out[0] = newCraft(kind, e);
            return new EntityRef(k, out[0], s.entityQueue);
        });
        // FAWE 처럼 감싸개를 약하게만 쥐는 플러그인이 있다 — 표도 약해서, 붙잡지 않으면 GC 한 번에 엔티티가 사라진 것으로 보인다
        e.retainPluginView(out[0]);
        return out[0];
    }

    /**
     * 아직 월드에 없는 엔티티(EntityType#create)의 Bukkit 엔티티(NMS 엔티티 shim 의 getBukkitEntity). Paper 와 같은 종류별 Craft 클래스를 고르되 UUID 표에는
     * 넣지 않는다 — 월드 밖 엔티티는 월드에서 찾아지지 않는다. 넣을 때 {@link #bindEntity} 가 표에 올린다.
     */
    public static CraftEntity detachedEntity(org.domi.furnace.api.entity.Entity handle) {
        return newCraft(craftClass(handle), handle);
    }

    /**
     * 월드 밖에서 만든 Bukkit 엔티티를 넣을 서버 엔티티에 묶는다(스폰 이벤트 전 — Paper 는 같은 객체라 이벤트의 getEntity() 가 플러그인이 쥔 그 객체다).
     * 같은 UUID 의 표 칸을 이 객체로 예약하고 핸들을 서버 핸들로 바꾼다. 핸들의 UUID 가 다르면 IllegalStateException(세션과 넣은 엔티티가 어긋남).
     */
    public static Object bindEntity(CraftEntity c, org.domi.furnace.api.entity.Entity fresh) {
        State s = state();
        s.drainEntityQueue();
        if (!c.furnaceHandle().uniqueId().equals(fresh.uniqueId())) {
            throw new IllegalStateException("the entity added to the world has another UUID than the one made before: " + fresh.uniqueId() + " != " + c.furnaceHandle().uniqueId());
        }
        c.furnaceHandle(fresh);
        fresh.retainPluginView(c);
        Object[] previous = new Object[1];
        s.entities.compute(fresh.uniqueId(), (k, r) -> {
            previous[0] = r;
            return new EntityRef(k, c, s.entityQueue);
        });
        return previous[0];
    }

    /**
     * {@link #bindEntity} 를 되돌린다(넣기가 취소·실패했을 때): 표 칸이 아직 이 객체의 것이면 묶기 전 칸으로 돌린다(없었으면 비운다) — 월드에 없는 엔티티가
     * 표에 남아 {@code Bukkit.getEntity(uuid)} 가 찾아 주거나, 같은 UUID 로 이미 월드에 있던 엔티티의 칸을 잃지 않게. 그 사이 다른 객체가 차지했으면 건드리지 않는다.
     */
    public static void unbindEntity(CraftEntity c, UUID id, Object previous) {
        State s = state();
        s.entities.compute(id, (k, r) -> {
            CraftEntity cur = r == null ? null : r.get();
            if (cur != c) return r;
            return (EntityRef) previous;
        });
    }

    /** 이 핸들을 감쌀 CraftEntity 종류 — Bukkit 이 따로 형을 두는 종류(갑옷 거치대·돼지)는 그 형, 나머지는 살아 있는지로. */
    private static Class<? extends CraftEntity> craftClass(org.domi.furnace.api.entity.Entity e) {
        Class<? extends CraftEntity> generated = CompatEntityKinds.kindOf(e);   // Paper 와 같은 종류별 형(instanceof Villager·Minecart 등)
        if (generated != null) return generated;
        if (!(e instanceof org.domi.furnace.api.entity.LivingEntity)) {
            if ("minecraft:item".equals(e.type())) return org.bukkit.craftbukkit.entity.CraftItem.class;
            return org.bukkit.craftbukkit.entity.CraftProjectile.TYPES.contains(e.type()) ? org.bukkit.craftbukkit.entity.CraftProjectile.class : CraftEntity.class;
        }
        return switch (e.type()) {
            case "minecraft:armor_stand" -> org.bukkit.craftbukkit.entity.CraftArmorStand.class;
            case "minecraft:pig" -> e instanceof org.domi.furnace.api.entity.Mob ? org.bukkit.craftbukkit.entity.CraftPig.class : CraftLivingEntity.class;
            default -> CraftLivingEntity.class;
        };
    }

    private static CraftEntity newCraft(Class<? extends CraftEntity> kind, org.domi.furnace.api.entity.Entity e) {
        CraftEntity generated = CompatEntityKinds.create(e);
        if (generated != null && generated.getClass() == kind) return generated;
        if (kind == CraftEntity.class) return new CraftEntity(e);
        if (kind == org.bukkit.craftbukkit.entity.CraftItem.class) return new org.bukkit.craftbukkit.entity.CraftItem(e);
        if (kind == org.bukkit.craftbukkit.entity.CraftProjectile.class) return new org.bukkit.craftbukkit.entity.CraftProjectile(e);
        var living = (org.domi.furnace.api.entity.LivingEntity) e;
        if (kind == org.bukkit.craftbukkit.entity.CraftArmorStand.class) return new org.bukkit.craftbukkit.entity.CraftArmorStand(living);
        if (kind == org.bukkit.craftbukkit.entity.CraftPig.class) return new org.bukkit.craftbukkit.entity.CraftPig((org.domi.furnace.api.entity.Mob) e);
        return new CraftLivingEntity(living);
    }

    /** 서버 콘솔 발신자 하나(Paper 처럼 TerminalConsoleCommandSender — T-264). */
    public static final org.bukkit.craftbukkit.command.CraftConsoleCommandSender CONSOLE = new com.destroystokyo.paper.console.TerminalConsoleCommandSender();

    public static org.bukkit.command.CommandSender sender(org.domi.furnace.api.command.CommandSender s) {
        if (s == null) return null;
        if (s instanceof org.domi.furnace.api.entity.Player p) return player(p);
        if (s == state().furnace.console()) return CONSOLE;
        if (s instanceof org.domi.furnace.api.command.RemoteConsoleSender r) return new org.bukkit.craftbukkit.command.CraftRemoteConsoleCommandSender(r);
        return new CompatSender(s);
    }

    /** Bukkit 발신자 → Furnace 발신자. */
    public static org.domi.furnace.api.command.CommandSender furnaceSender(org.bukkit.command.CommandSender s) {
        Objects.requireNonNull(s, "sender");
        if (s instanceof CraftPlayer p) return p.furnaceHandle();
        if (s instanceof org.bukkit.craftbukkit.command.CraftConsoleCommandSender) return state().furnace.console();
        if (s instanceof org.bukkit.craftbukkit.command.CraftRemoteConsoleCommandSender r) return r.furnaceHandle();
        if (s instanceof io.papermc.paper.commands.FeedbackForwardingSender f) return f.furnaceHandle();
        if (s instanceof CompatSender c) return c.handle();
        if (s instanceof CraftEntity e && e.furnaceHandle() instanceof org.domi.furnace.api.command.CommandSender cs) return cs;
        throw new IllegalArgumentException("CommandSender implementation unknown to Furnace: " + s.getClass().getName());
    }

    // ------------------------------------------------------------------ 글

    private static final LegacyTextSerializer LEGACY = LegacyTextSerializer.section();

    /** Text → § 서식 문자열(null 이면 null). */
    public static String legacy(Text t) { return t == null ? null : LEGACY.serialize(t); }

    /** § 서식 문자열 → Text(null 이면 null). */
    public static Text text(String legacy) { return legacy == null ? null : LEGACY.deserialize(legacy); }

    // Paper 1.21.1: CraftPlayer.sendMessage(String) 는 CraftChatMessage.fromString 을 써서 글 속 주소를 클릭하면 열리는 링크로 만든다.
    // CraftBukkit 고유 패턴: 대소문자 무시, 끝의 문장부호(. ? ! , ; :)는 링크에서 뺀다, 포트·경로·쿼리는 공백/줄바꿈/§ 전까지, 스킴이 없으면 http:// 를 붙인다.
    // (Paper 의 broadcastMessage 는 legacySection().deserialize 라 링크가 없다 — Spigot 만 링크. 그래서 broadcast 는 text() 를 쓴다.)
    private static final java.util.regex.Pattern CRAFT_URL = java.util.regex.Pattern.compile(
            "(?:(https?)://)?[-\\w_.]{2,}\\.[a-z]{2,4}.*?(?=[.?!,;:]?(?:[§ \\n]|$))", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final LegacyTextSerializer LEGACY_LINKS = LegacyTextSerializer.builder().character('§').hexColors().useUnusualXRepeatedCharacterHexFormat()
            .extractUrls(CRAFT_URL, org.domi.furnace.api.text.Style.empty()).urlScheme("http://").build();

    /** 플레이어에게 보이는 문자열 메시지(sendMessage) → Text: {@link #text} 와 같고 글 속 주소가 클릭 링크(OPEN_URL)가 된다(null 이면 null). */
    public static Text message(String legacy) { return legacy == null ? null : LEGACY_LINKS.deserialize(legacy); }

    /**
     * 플레이어에게 보내는 문자열 메시지의 줄 나누기. Paper(CraftChatMessage.fromString)는 줄바꿈마다 따로 보내고,
     * 서식은 다음 줄로 이어지며 빈 줄은 버린다(첫 줄은 남는다).
     */
    public static java.util.List<Text> messageLines(String legacy) {
        if (legacy.indexOf('\n') < 0) return java.util.List.of(message(legacy));
        java.util.List<Text> out = new java.util.ArrayList<>();
        String[] lines = legacy.split("\n", -1);
        String carried = "";
        for (int i = 0; i < lines.length; i++) {
            if (i == 0 || !lines[i].isEmpty()) out.add(message(carried + lines[i]));
            carried = org.bukkit.ChatColor.getLastColors(carried + lines[i]);
        }
        return out;
    }
}
