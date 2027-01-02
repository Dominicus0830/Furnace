package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.domi.furnace.api.internal.port.PlayerFilePort;
import org.domi.furnace.api.internal.port.PortBridges;
import org.domi.furnace.compat.thread.PrimaryThread;

/**
 * 플레이어 저장 파일({@code PlayerList.playerIo} — Paper {@link PlayerDataStorage})을 서버 저장({@link PlayerFilePort})에 잇는다
 * (설계 docs/compat/offline-players-2026-12-22.md).
 *
 * <p><b>자리</b>: Paper 플러그인은 "접속하지 않은 것을 보고 → 읽고 → 고치고 → 쓴다"를 주 스레드 한 구간에서 하므로 그 사이 그 플레이어가 들어오지 못한다.
 * 여기서는 그 구간({@link PrimaryThread} 의 가장 바깥 표시) 동안 서버의 자리를 쥔다 — {@link #lookup} 이 "없다"를 보여 주기 직전에 보는 자리를,
 * 파일을 읽거나 쓸 때 고치는 자리를. 같은 구간 동안 플러그인 창의 클릭·닫기와 접속 이벤트도 끼지 않는다({@link PlayerFilePort#windows}). 그런 플러그인의
 * 동기 이벤트 처리기 하나도 한 구간이다({@link PrimaryThread#section}, {@link #usedBy}). 구간 밖(비동기 작업)에서는 Paper 에서도 지켜 주는 것이 없으므로 파일 일 하나 동안만 쥔다.
 *
 * <p><b>쓰기</b>: 월드 밖 플레이어 객체가 모르는 키(통계 밖의 플러그인·새 판 값)를 지우지 않게, 읽은 직후의 저장 꼴과 견주어 달라진 키만 지금 파일에
 * 옮긴다. 읽은 적 없는 객체는 Paper 처럼 만든 것을 통째로 쓴다.
 */
public final class NmsPlayerFiles {

    private NmsPlayerFiles() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    /**
     * 이 서버에 저장 파일을 직접 다루는 플러그인이 있는가. 그 전에는 접속자 찾기({@link #lookup})가 자리를 잡지 않는다 — 플러그인 코드를 잇는
     * {@link NmsLinker} 가 {@link PlayerDataStorage} 를 쓰는 곳을 보면 켠다(리플렉션으로만 닿는 플러그인은 {@link #playerIo} 를 처음 읽을 때).
     */
    private static volatile boolean armed;

    static void arm() { armed = true; }

    /** 저장 파일을 직접 다루는 플러그인의 이름들. */
    private static final java.util.Set<String> USERS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static void arm(String plugin) {
        if (plugin != null) USERS.add(plugin);
        arm();
    }

    /** 저장 파일을 직접 다루는 플러그인인가. 그 플러그인의 동기 이벤트 처리기 하나는 자리를 쥐는 구간이 된다(다른 플러그인의 처리기는 자리를 기다리지 않는다). */
    public static boolean usedBy(String plugin) { return armed && USERS.contains(plugin); }

    public static PlayerFilePort port() { return PortBridges.get(PlayerFilePort.class); }

    private static volatile PlayerDataStorage storage;

    /** 필드 리다이렉트 {@code PlayerList.playerIo}: 서버 하나에 같은 객체. */
    public static PlayerDataStorage playerIo(PlayerList self) {
        arm();
        PlayerDataStorage s = storage;
        java.io.File dir = port().playerDir();
        if (s == null || !s.getPlayerDir().equals(dir)) {
            synchronized (NmsPlayerFiles.class) {
                s = storage;
                if (s == null || !s.getPlayerDir().equals(dir)) storage = s = new PlayerDataStorage(ShimCtor.carrying(dir));
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ 자리

    /** 지금 구간이 쥔 자리들. 이 객체가 고치는 자리의 주인이다. */
    private static final class Holds {
        final Map<Object, PlayerFilePort.Hold> watching = new HashMap<>(4);
        final Map<UUID, PlayerFilePort.Hold> editing = new HashMap<>(4);
        /** 플러그인 창들의 자리 — 파일 자리보다 먼저 잡고 나중에 놓는다. */
        PlayerFilePort.Hold windows;

        void release() {
            HOLDS.remove();
            try {
                watching.values().forEach(PlayerFilePort.Hold::release);
                editing.values().forEach(PlayerFilePort.Hold::release);
            } finally {
                if (windows != null) windows.release();
            }
        }
    }

    private static final ThreadLocal<Holds> HOLDS = new ThreadLocal<>();

    /** 지금 구간의 자리들(구간이 끝나면 놓는다). 표시된 구간 밖이면 null. */
    private static Holds holds() {
        Holds h = HOLDS.get();
        if (h != null) return h;
        h = new Holds();
        if (!PrimaryThread.atEnd(h::release)) return null;
        HOLDS.set(h);
        h.windows = port().windows();
        return h;
    }

    /** 접속자 찾기. 없다고 답할 때는 이 구간이 끝날 때까지 그 플레이어가 들어오지 못하게 한다(파일을 다루는 플러그인이 있을 때만). */
    public static org.bukkit.entity.Player lookup(UUID id, Supplier<org.bukkit.entity.Player> look) { return lookup(id, () -> port().watch(id), look); }

    /** {@link #lookup(UUID, Supplier)} 의 이름 판(대소문자 무시). */
    public static org.bukkit.entity.Player lookup(String name, Supplier<org.bukkit.entity.Player> look) {
        return lookup(name.toLowerCase(java.util.Locale.ROOT), () -> port().watchName(name), look);
    }

    private static org.bukkit.entity.Player lookup(Object key, Supplier<PlayerFilePort.Hold> watch, Supplier<org.bukkit.entity.Player> look) {
        var found = look.get();
        if (found != null || !armed) return found;
        Holds mine = holds();
        if (mine == null || mine.watching.containsKey(key)) return null;
        PlayerFilePort.Hold hold = watch.get();
        found = look.get();   // 자리를 잡는 사이 들어왔을 수 있다
        if (hold == null) return found;
        if (found != null) hold.release();
        else mine.watching.put(key, hold);
        return found;
    }

    /** 구간 밖에서 파일 일 하나가 쥔 자리의 주인 — 쓰기 안의 읽기(플러그인이 저장 메서드를 재정의해 파일을 다시 읽는다)가 제 자리를 기다리지 않게. */
    private static final ThreadLocal<Object> ALONE = new ThreadLocal<>();

    /** 고치는 자리를 쥔 채 task. 표시된 구간이면 구간 끝까지 쥐고, 아니면 이 일 동안만. */
    static <T> T editing(UUID id, Supplier<T> task) {
        Holds mine = holds();
        if (mine != null) {
            if (!mine.editing.containsKey(id)) mine.editing.put(id, port().edit(id, mine));
            return task.get();
        }
        Object outer = ALONE.get(), self = outer != null ? outer : new Object();
        PlayerFilePort.Hold once = port().edit(id, self);
        ALONE.set(self);
        try {
            return task.get();
        } finally {
            if (outer == null) ALONE.remove();
            once.release();
        }
    }

    // ------------------------------------------------------------------ PlayerDataStorage

    /** CraftBukkit {@code getPlayerData(uuid)}: 파일의 태그(없거나 못 읽으면 null). */
    public static CompoundTag read(String uuid) {
        UUID id;
        try {
            id = UUID.fromString(uuid);
        } catch (IllegalArgumentException notUuid) {   // Paper 는 그 이름의 파일을 찾는다 — 있을 수 없다
            return null;
        }
        arm();
        return editing(id, () -> {
            var root = port().read(id);
            return root == null ? null : CompoundTag.fromFurnace(root);
        });
    }

    /** Paper {@code load(name, uuid)}: 파일의 태그(없거나 못 읽으면 빈 값). 온라인 모드에서 파일이 없으면 그 이름의 오프라인 UUID 파일을 본다. */
    public static Optional<CompoundTag> load(String name, String uuid) {
        UUID id;
        try {
            id = UUID.fromString(uuid);
        } catch (IllegalArgumentException notUuid) {   // Paper 는 그 이름의 파일을 찾는다 — 있을 수 없다
            return Optional.empty();
        }
        arm();
        return editing(id, () -> read(name, id));
    }

    private static Optional<CompoundTag> read(String name, UUID id) {
        var root = port().read(id);
        if (root == null && org.bukkit.Bukkit.getOnlineMode()) {
            // Paper 는 읽은 뒤 파일 이름을 .offline-read 로 바꾼다 — 여기서는 보기만으로 파일이 사라지지 않게 그대로 둔다
            UUID offline = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (!offline.equals(id)) root = port().read(offline);
            if (root != null) LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.player-file-offline-uuid", name));
        }
        return root == null ? Optional.empty() : Optional.of(CompoundTag.fromFurnace(root));
    }

    /** Paper {@code load(player)}: 읽어서 {@code player.load(tag)}. 접속한 플레이어의 객체면 서버의 다시 읽기({@code CraftPlayer#loadData}). */
    public static Optional<CompoundTag> load(Player player) {
        arm();
        UUID id = player.getUUID();
        return editing(id, () -> {
            Optional<CompoundTag> tag = read(player.getName().getString(), id);
            if (tag.isEmpty()) return tag;
            if (!player.furnaceOutsideWorld()) {
                await(connected(player).loadData(), "PlayerDataStorage#load");
                return tag;
            }
            player.furnaceLoad(tag.get());
            player.furnaceFileBase(player.furnaceSaveTag());
            return tag;
        });
    }

    /** Paper {@code save(player)}: {@code player.saveWithoutId} 의 태그를 파일에 쓴다. 자리를 못 잡거나 파일이 다른 판이면 던진다(옛 내용으로 덮지 않는다). */
    public static void save(Player player) {
        arm();
        if (org.spigotmc.SpigotConfig.disablePlayerDataSaving) return;
        if (!player.furnaceOutsideWorld()) {
            await(connected(player).saveData(), "PlayerDataStorage#save");
            return;
        }
        UUID id = player.getUUID();
        editing(id, () -> {
            CompoundTag base = player.furnaceFileBase();
            CompoundTag now = player.furnaceSaveWithoutId(new CompoundTag());
            port().write(id, file -> (base == null || file == null ? now : merge(base, now, CompoundTag.fromFurnace(file))).furnace());
            player.furnaceFileBase(player.furnaceSaveTag());
            return null;
        });
    }

    /** base → now 에서 달라진 키만 file 에 옮긴다. 묶음끼리는 안쪽 키마다(bukkit·Paper 묶음의 다른 플러그인 키가 남는다). */
    static CompoundTag merge(CompoundTag base, CompoundTag now, CompoundTag file) {
        CompoundTag out = file.copy();
        for (String k : base.keySet()) if (!now.contains(k)) out.remove(k);
        for (String k : now.keySet()) {
            Tag n = now.get(k), b = base.get(k);
            if (n.equals(b)) continue;
            if (n instanceof CompoundTag nc && b instanceof CompoundTag bc && out.get(k) instanceof CompoundTag fc) out.put(k, merge(bc, nc, fc));
            else out.put(k, n.copy());
        }
        return out;
    }

    private static org.domi.furnace.api.entity.Player connected(Player player) {
        return (org.domi.furnace.api.entity.Player) player.getBukkitEntity().furnaceHandle();
    }

    private static void await(java.util.concurrent.CompletableFuture<?> f, String what) {
        try {
            f.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(what, e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(what, e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException(what + " did not finish in time", e);
        }
    }
}
