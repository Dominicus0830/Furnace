// 바닐라 ServerStatsCounter — 플레이어 한 명의 통계(world/stats/<uuid>.json). 종류(stat_type)별로 값 이름 → 횟수.
// 값은 int 로 포화 덧셈하고, 바뀐 것만 모아 두었다가 클라이언트가 요청하면(client_command REQUEST_STATS) award_stats 로 보낸다.
package org.domi.furnace.server.stats;

import org.domi.furnace.server.datafix.DataUpgrade;
import org.domi.furnace.server.world.anvil.UnsupportedDataVersionException;
import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.AwardStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.stats.ServerStatsCounter")
public final class PlayerStats {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    /** 통계 하나: 종류(minecraft:crafted …)와 그 값(minecraft:stick …). */
    public record Stat(String type, String value) { }

    /** 값을 찾을 레지스트리(바닐라 StatType.getRegistry). */
    private static String registryOf(String type) {
        return switch (type) {
            case "minecraft:mined" -> "minecraft:block";
            case "minecraft:crafted", "minecraft:used", "minecraft:broken", "minecraft:picked_up", "minecraft:dropped" -> "minecraft:item";
            case "minecraft:killed", "minecraft:killed_by" -> "minecraft:entity_type";
            case "minecraft:custom" -> "minecraft:custom_stat";
            default -> null;
        };
    }

    /** 통계 하나의 값. 표에 들어 있다는 것은 레지스트리에 있는 통계임을 이미 확인했다는 뜻이다 — 플레이어마다 틱에 여러 번 늘어서 그때마다 다시 확인하지 않는다. */
    private static final class Count {
        int value;
        /** {@link #dirty} 에 이미 있다. */
        boolean dirty;

        Count(int value) { this.value = value; }
    }

    private final Map<Stat, Count> values = new LinkedHashMap<>();
    private final Set<Stat> dirty = new LinkedHashSet<>();
    private final Path file;
    /** 플러그인 저장 백엔드(점검 묶음 마 2부). null 이면 바닐라 파일. */
    private final org.domi.furnace.server.entity.PlayerStorages.Bound backend;
    private final UUID uuid;
    /** 백엔드에서 읽지 못했다 — 이번 접속 동안 저장하지 않는다(빈 통계로 백엔드의 것을 덮지 않게). */
    private volatile boolean loadFailed;

    public PlayerStats(Path worldDir, UUID uuid) {
        this.file = worldDir.resolve("stats").resolve(uuid + ".json");
        this.backend = org.domi.furnace.server.entity.PlayerStorages.of(worldDir);
        this.uuid = uuid;
        load();
        forced().forEach(this::put);
    }

    private static volatile String forcedText = "";
    private static volatile Map<Stat, Integer> forcedValues = Map.of();

    /** furnace.properties stats.forced-stats("이름=값,…"): 이 값으로 고정하고 늘리지 않는다(Paper forced-stats). */
    private static Map<Stat, Integer> forced() {
        String text = org.domi.furnace.server.config.PaperSettings.current().forcedStats();
        if (text.equals(forcedText)) return forcedValues;
        Map<Stat, Integer> out = new LinkedHashMap<>();
        for (String part : text.split(",")) {
            int eq = part.indexOf('=');
            if (eq < 0) continue;
            Stat s = parse(part.substring(0, eq).strip());
            if (s == null || !valid(s)) continue;
            try {
                out.put(s, Integer.parseInt(part.substring(eq + 1).strip()));
            } catch (NumberFormatException notNumber) {
                log.warn("Invalid value in stats.forced-stats: {}", part.strip());
            }
        }
        forcedValues = out;
        forcedText = text;
        return out;
    }

    /**
     * 서버 안쪽의 통계 이름을 해석한다: "minecraft:interact_with_loom"(커스텀), "minecraft:crafted:minecraft:stick"(종류:값).
     * 모르는 통계는 null.
     */
    private static final java.util.concurrent.ConcurrentHashMap<String, Stat> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public static Stat parse(String name) { return CACHE.computeIfAbsent(name, PlayerStats::parse0); }

    private static Stat parse0(String name) {
        if (name.startsWith("minecraft:")) {
            String rest = name.substring(10);
            int c = rest.indexOf(':');
            if (c > 0) {
                String type = "minecraft:" + rest.substring(0, c);
                if (registryOf(type) != null && !type.equals("minecraft:custom")) {
                    String v = rest.substring(c + 1);
                    return new Stat(type, v.indexOf(':') < 0 ? "minecraft:" + v : v);
                }
            }
        }
        return new Stat("minecraft:custom", name);
    }

    /** 그 종류의 레지스트리에 값이 있는 통계인가(점수판 통계 기준 검사). */
    public static boolean isValid(Stat s) { return valid(s); }

    /** {@code minecraft:custom} 통계 전부(바닐라는 {@code Stats} 초기화 때 만든다). */
    public static List<Stat> customStats() {
        List<Stat> out = new java.util.ArrayList<>();
        String registry = registryOf("minecraft:custom");
        for (int i = 0; ItemContext.installed() && i < ItemContext.size(registry); i++) {
            out.add(new Stat("minecraft:custom", ItemContext.name(registry, i)));
        }
        return out;
    }

    private static boolean valid(Stat s) {
        String reg = registryOf(s.type());
        return reg != null && ItemContext.installed() && ItemContext.id(reg, s.value()) != null;
    }

    private Count put(Stat s, int value) {
        Count c = values.get(s);
        if (c == null) values.put(s, c = new Count(value));
        else c.value = value;
        return c;
    }

    private void touched(Stat s, Count c) {
        if (c.dirty) return;
        c.dirty = true;
        dirty.add(s);
    }

    public synchronized int get(Stat s) {
        Count c = values.get(s);
        return c == null ? 0 : c.value;
    }

    public synchronized int get(String name) { return get(parse(name)); }

    /** 바닐라 increment: 포화 덧셈(int 최댓값). 모르는 통계는 무시한다. */
    public synchronized void increment(String name, int amount) {
        Stat s = parse(name);
        Count c = values.get(s);
        if (c == null && !valid(s) || forced().containsKey(s)) return;
        if (c == null) c = put(s, 0);
        c.value = (int) Math.min((long) c.value + amount, Integer.MAX_VALUE);
        touched(s, c);
    }

    public synchronized void set(String name, int value) {
        Stat s = parse(name);
        if (!valid(s) || forced().containsKey(s)) return;
        touched(s, put(s, value));
    }

    /** 값이 있는 통계 전부(서버 안쪽 이름 → 값, 들어간 순서). */
    public synchronized Map<String, Integer> all() {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (var e : values.entrySet()) {
            Stat s = e.getKey();
            out.put(nameOf(s), e.getValue().value);
        }
        return out;
    }

    private static String nameOf(Stat s) { return "minecraft:custom".equals(s.type()) ? s.value() : s.type() + ":" + s.value(); }

    /** 클라이언트에 아직 안 보낸(바뀐) 통계 이름(바뀐 순서). */
    public synchronized java.util.List<String> dirtyNames() {
        java.util.List<String> out = new java.util.ArrayList<>(dirty.size());
        for (Stat s : dirty) out.add(nameOf(s));
        return out;
    }

    /** 바닐라 {@code dirty.add}: 모르는 통계는 무시. */
    public synchronized void markDirty(String name) {
        Stat s = parse(name);
        if (valid(s)) dirty.add(s);
    }

    /** 바닐라 {@code dirty.clear}. */
    public synchronized void clearDirty() {
        for (Stat s : dirty) {
            Count c = values.get(s);
            if (c != null) c.dirty = false;
        }
        dirty.clear();
    }

    /** 바닐라 markAllDirty(접속할 때). */
    public synchronized void markAllDirty() { values.forEach(this::touched); }

    /** 바닐라 sendStats: 바뀐 것만 모아 award_stats 패킷으로(비웠으면 빈 패킷도 보낸다). */
    public synchronized AwardStats takeDirtyPacket() {
        Map<Stat, Integer> m = new LinkedHashMap<>();
        for (Stat s : dirty) m.put(s, get(s));
        clearDirty();
        return new AwardStats(m);
    }

    // ------------------------------------------------------------------ 파일

    private Reader openReader() throws IOException {
        if (backend == null) return Files.isRegularFile(file) ? Files.newBufferedReader(file, StandardCharsets.UTF_8) : null;
        byte[] bytes;
        try {
            bytes = backend.read(org.domi.furnace.api.storage.PlayerStorage.Kind.STATS, uuid);
        } catch (org.domi.furnace.server.world.anvil.StorageBackendException e) {
            loadFailed = true;
            log.error(org.domi.furnace.server.i18n.Lang.t("storage.player-stats-not-loaded", "stats", uuid), e);
            return null;
        }
        return bytes == null ? null : new java.io.StringReader(new String(bytes, StandardCharsets.UTF_8));
    }

    private void load() {
        Reader opened;
        try {
            opened = openReader();
        } catch (IOException e) {
            log.error("Couldn't read statistics file {}", file, e);
            return;
        }
        if (opened == null) return;
        try (Reader r = opened) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            root = DataUpgrade.upgrade(DataUpgrade.Kind.STATS, root, DataUpgrade.versionOf(root, DataUpgrade.Kind.STATS), "stats " + uuid);
            if (!root.has("stats")) return;
            for (var t : root.getAsJsonObject("stats").entrySet()) {
                if (!t.getValue().isJsonObject()) continue;   // 바닐라는 객체가 아닌 것을 말없이 넘긴다
                String type = fullName(t.getKey());
                if (type == null || registryOf(type) == null) {
                    log.warn("Invalid statistic type in {}: Don't know what {} is", file, t.getKey());
                    continue;
                }
                for (var v : t.getValue().getAsJsonObject().entrySet()) {
                    if (!v.getValue().isJsonPrimitive() || !v.getValue().getAsJsonPrimitive().isNumber()) continue;
                    String value = fullName(v.getKey());
                    Stat st = value == null ? null : new Stat(type, value);
                    if (st == null || !valid(st)) {
                        log.warn("Invalid statistic in {}: Don't know what {} is", file, v.getKey());
                        continue;
                    }
                    put(st, v.getValue().getAsInt());
                }
            }
        } catch (UnsupportedDataVersionException e) {
            loadFailed = true;   // 옛 판 통계를 올리지 못했다 — 파일을 그대로 둔다
            log.error(e.getMessage(), e.getCause());
        } catch (IOException | RuntimeException e) {
            log.error("Couldn't read statistics file {}", file, e);
        }
    }

    /** 바닐라 ResourceLocation.tryParse: 이름공간이 없으면 minecraft, 못 읽으면 null. */
    private static String fullName(String name) {
        var id = org.domi.furnace.server.data.ResourceId.tryParse(name);
        return id == null ? null : id.toString();
    }

    public synchronized void save() {
        if (org.domi.furnace.server.config.PaperSettings.current().disableStatSaving()) return;
        Map<String, JsonObject> byType = new LinkedHashMap<>();
        for (var e : values.entrySet()) {
            byType.computeIfAbsent(e.getKey().type(), k -> new JsonObject()).addProperty(e.getKey().value(), e.getValue().value);
        }
        JsonObject stats = new JsonObject();
        for (var e : byType.entrySet()) stats.add(e.getKey(), e.getValue());
        JsonObject root = new JsonObject();
        root.add("stats", stats);
        root.addProperty("DataVersion", GameVersion.DATA_VERSION);
        if (loadFailed) return;   // 읽지 못한 통계를 빈 것으로 덮지 않는다
        if (backend != null) {
            try {
                backend.write(org.domi.furnace.api.storage.PlayerStorage.Kind.STATS, uuid, root.toString().getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                log.error("Couldn't save stats", e);
            }
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Couldn't save stats", e);
        }
    }

    /** award_stats 패킷의 (종류 번호, 값 번호). 번호를 모르면 null. */
    public static int[] ids(Stat s) {
        Integer type = ItemContext.id("minecraft:stat_type", s.type());
        String reg = registryOf(s.type());
        Integer value = reg == null ? null : ItemContext.id(reg, s.value());
        return type == null || value == null ? null : new int[]{type, value};
    }
}
