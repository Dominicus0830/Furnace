// 바닐라 GameRules(1.21.1, 51종) — 타입·기본값·범위·값이 바뀔 때의 동작. 이름 순서(TreeMap)로 나열된다.
// 월드마다 한 벌이다(Paper: ServerLevel 마다 자기 level.dat). 주 월드의 네더·엔드는 바닐라처럼 주 오버월드 것을 따르다가
// 플러그인이 월드 하나만 바꾼 규칙만 갈라진다(derive).
package org.domi.furnace.server.world;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.GameRules")
public final class GameRules {

    private static final Logger log = LoggerFactory.getLogger(GameRules.class);

    public enum Type { BOOLEAN, INTEGER }

    /** 규칙 정의. min/max 는 정수 규칙의 명령 인자 범위(spawnChunkRadius 만 0..32). */
    public record Rule(String name, Type type, int defaultValue, int min, int max) {
        public boolean isBoolean() { return type == Type.BOOLEAN; }
    }

    public static final Map<String, Rule> RULES;

    static {
        Map<String, Rule> m = new TreeMap<>();
        String[] bools = {"doFireTick:1", "mobGriefing:1", "keepInventory:0", "doMobSpawning:1", "doMobLoot:1",
                "projectilesCanBreakBlocks:1", "doTileDrops:1", "doEntityDrops:1", "commandBlockOutput:1", "naturalRegeneration:1",
                "doDaylightCycle:1", "logAdminCommands:1", "showDeathMessages:1", "sendCommandFeedback:1", "reducedDebugInfo:0",
                "spectatorsGenerateChunks:1", "disableElytraMovementCheck:0", "disablePlayerMovementCheck:0", "doWeatherCycle:1", "doLimitedCrafting:0",
                "announceAdvancements:1", "disableRaids:0", "doInsomnia:1", "doImmediateRespawn:0", "drowningDamage:1",
                "fallDamage:1", "fireDamage:1", "freezeDamage:1", "doPatrolSpawning:1", "doTraderSpawning:1", "doWardenSpawning:1",
                "forgiveDeadPlayers:1", "universalAnger:0", "blockExplosionDropDecay:1", "mobExplosionDropDecay:1",
                "tntExplosionDropDecay:0", "waterSourceConversion:1", "lavaSourceConversion:0", "globalSoundEvents:1",
                "doVinesSpread:1", "enderPearlsVanishOnDeath:1", "disablePlayerMovementCheck:0"};
        for (String b : bools) {
            String[] kv = b.split(":");
            m.put(kv[0], new Rule(kv[0], Type.BOOLEAN, Integer.parseInt(kv[1]), 0, 1));
        }
        int[][] ints = {};
        Object[][] intRules = {{"randomTickSpeed", 3}, {"spawnRadius", 10}, {"maxEntityCramming", 24},
                {"maxCommandChainLength", 65536}, {"maxCommandForkCount", 65536}, {"commandModificationBlockLimit", 32768},
                {"playersNetherPortalDefaultDelay", 80}, {"playersNetherPortalCreativeDelay", 0}, {"playersSleepingPercentage", 100},
                {"snowAccumulationHeight", 1}};
        for (Object[] r : intRules) m.put((String) r[0], new Rule((String) r[0], Type.INTEGER, (Integer) r[1], Integer.MIN_VALUE, Integer.MAX_VALUE));
        m.put("spawnChunkRadius", new Rule("spawnChunkRadius", Type.INTEGER, 2, 0, 32));
        if (ints.length != 0) throw new IllegalStateException();
        RULES = java.util.Collections.unmodifiableMap(m);
    }

    /** 실험 기능이 만든 규칙(바닐라 GameRules 의 requiredFeatures). 값은 늘 들고 있고, 그 기능을 켠 월드에서만 보이고 저장한다. */
    public static final Rule MINECART_MAX_SPEED = new Rule("minecartMaxSpeed", Type.INTEGER, 8, 1, 1000);

    public static boolean minecartMaxSpeedAvailable() {
        return org.domi.furnace.server.data.FeatureFlags.isEnabled(org.domi.furnace.server.data.FeatureFlags.MINECART_IMPROVEMENTS);
    }

    private final Map<String, Integer> values = new ConcurrentHashMap<>();
    private volatile BiConsumer<Rule, Integer> listener = (r, v) -> {};
    /** 플러그인 규칙(이름 "namespace:이름") → 정의·주인. 바닐라 규칙 이름에는 ':' 가 없다. */
    private final Map<String, Rule> custom = new ConcurrentHashMap<>();
    private final Map<String, String> customOwner = new ConcurrentHashMap<>();
    /** level.dat 에 있었지만 아직 등록되지 않은(또는 주인이 꺼진) 플러그인 규칙 값 — 저장할 때 그대로 남긴다. */
    private final Map<String, String> dormant = new ConcurrentHashMap<>();
    /** 따르는 규칙(주 오버월드 것). null 이면 스스로 모든 값을 가진다. 아니면 values·dormant 에는 갈라진 규칙만 있다. */
    private final GameRules parent;
    /** 이 규칙을 따르는 것들(주 월드의 네더·엔드). */
    private final java.util.List<GameRules> followers = new java.util.concurrent.CopyOnWriteArrayList<>();

    public GameRules() {
        this((GameRules) null);
        for (Rule r : RULES.values()) values.put(r.name(), r.defaultValue());
        values.put(MINECART_MAX_SPEED.name(), MINECART_MAX_SPEED.defaultValue());
    }

    private GameRules(GameRules parent) { this.parent = parent; }

    /** 이 규칙을 따르는 다른 차원의 규칙. separated = 이미 갈라진 규칙(level.dat 문자열 값, 없으면 빈 표). */
    public GameRules derive(Map<String, String> separated) {
        if (parent != null) throw new IllegalStateException("already following");
        GameRules g = new GameRules(this);
        g.load(separated);
        g.adoptCustom(this);
        followers.add(g);
        return g;
    }

    /** level.dat 의 문자열 값에서(바닐라: 불리언 Boolean.parseBoolean, 정수 실패 시 경고 후 0). */
    public static GameRules fromStrings(Map<String, String> saved) {
        GameRules g = new GameRules();
        g.load(saved);
        return g;
    }

    private void load(Map<String, String> saved) {
        for (var e : saved.entrySet()) {
            Rule r = e.getKey().equals(MINECART_MAX_SPEED.name()) ? MINECART_MAX_SPEED : RULES.get(e.getKey());
            if (r == null) {
                if (e.getKey().indexOf(':') > 0) dormant.put(e.getKey(), e.getValue());   // 플러그인 규칙(등록되면 이 값으로 시작)
                continue;
            }
            values.put(r.name(), parse(r, e.getValue()));
        }
    }

    private static int parse(Rule r, String v) { return r.isBoolean() ? (Boolean.parseBoolean(v) ? 1 : 0) : parseInt(v); }

    private static int parseInt(String s) {
        if (!s.isEmpty()) {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                log.warn("Failed to parse integer {}", s);
            }
        }
        return 0;
    }

    /** 모든 규칙의 지금 값(level.dat GameRules). */
    public Map<String, String> toStrings() {
        Map<String, String> out = new TreeMap<>();
        for (Rule r : RULES.values()) out.put(r.name(), serialize(r, raw(r.name())));
        if (minecartMaxSpeedAvailable()) out.put(MINECART_MAX_SPEED.name(), serialize(MINECART_MAX_SPEED, raw(MINECART_MAX_SPEED.name())));
        if (parent != null) out.putAll(parent.dormant);
        out.putAll(dormant);
        for (Rule r : custom.values()) out.put(r.name(), serialize(r, raw(r.name())));
        return out;
    }

    /** 따르는 것과 갈라진 규칙만(저장용). 스스로 값을 가진 규칙이면 {@link #toStrings()}. */
    public Map<String, String> separated() {
        if (parent == null) return toStrings();
        Map<String, String> out = new TreeMap<>(dormant);
        for (var e : values.entrySet()) {
            Rule r = rule(e.getKey());
            if (r != null) out.put(r.name(), serialize(r, e.getValue()));
        }
        return out;
    }

    public static String serialize(Rule r, int v) { return r.isBoolean() ? Boolean.toString(v != 0) : Integer.toString(v); }

    public void onChange(BiConsumer<Rule, Integer> l) { this.listener = l; }

    public boolean getBoolean(String name) { return raw(name) != 0; }

    public int getInt(String name) { return raw(name); }

    public int raw(String name) {
        Integer v = values.get(name);
        if (v != null) return v;
        return parent != null ? parent.raw(name) : 0;
    }

    /** 이 규칙 값을 source 에서 읽고 있는가(source 자신이거나, source 를 따르면서 그 규칙이 갈라지지 않았다). */
    public boolean reads(GameRules source, String name) {
        return this == source || parent == source && !values.containsKey(name);
    }

    /** 바닐라 또는 플러그인 규칙(없으면 null). */
    public Rule rule(String name) {
        Rule r = RULES.get(name);
        if (r == null && name.equals(MINECART_MAX_SPEED.name()) && minecartMaxSpeedAvailable()) return MINECART_MAX_SPEED;
        return r != null ? r : custom.get(name);
    }

    /** 플러그인 규칙들(이름 순). */
    public java.util.List<Rule> customRules() {
        java.util.List<Rule> l = new java.util.ArrayList<>(custom.values());
        l.sort(java.util.Comparator.comparing(Rule::name));
        return l;
    }

    /** 그 규칙의 주인(플러그인 이름, 바닐라면 null). */
    public String owner(String name) { return customOwner.get(name); }

    /**
     * 플러그인 규칙을 더한다. 저장된 값이 있으면 그 값(바닐라와 같은 해석), 없으면 기본값으로 시작한다.
     * 이름은 "namespace:이름"(영문·숫자·_). 이미 있으면 IllegalArgumentException.
     */
    public synchronized void register(String owner, Rule rule) {
        String n = rule.name();
        int colon = n.indexOf(':');
        if (colon <= 0 || !n.substring(colon + 1).matches("[A-Za-z0-9_]+") || !n.substring(0, colon).matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("a plugin rule name must be namespace:name (letters, digits, _): " + n);
        }
        if (RULES.containsKey(n) || custom.containsKey(n)) throw new IllegalArgumentException("game rule already exists: " + n);
        String saved = dormant.remove(n);
        if (saved != null) values.put(n, parse(rule, saved));
        else if (parent == null) values.put(n, rule.defaultValue());
        custom.put(n, rule);
        customOwner.put(n, owner);
    }

    /** from 에 등록된 플러그인 규칙을 이 월드에도 단다(이미 있는 것은 그대로) — 규칙 종류는 서버에 하나, 값은 월드마다. */
    public synchronized void adoptCustom(GameRules from) {
        for (Rule r : from.customRules()) {
            String owner = from.owner(r.name());
            if (owner != null && !custom.containsKey(r.name())) register(owner, r);
        }
    }

    /** 그 주인의 규칙을 뺀다. 값은 저장용으로 남는다(다시 등록하면 그 값). 뺀 규칙 목록. */
    public synchronized java.util.List<Rule> unregisterOwner(String owner) {
        java.util.List<Rule> out = new java.util.ArrayList<>();
        for (var e : java.util.List.copyOf(customOwner.entrySet())) {
            if (!e.getValue().equals(owner)) continue;
            Rule r = custom.remove(e.getKey());
            customOwner.remove(e.getKey());
            Integer v = values.remove(e.getKey());
            if (r != null) {
                if (v != null || parent == null) dormant.put(r.name(), serialize(r, v == null ? r.defaultValue() : v));
                out.add(r);
            }
        }
        return out;
    }

    private Rule require(String name) {
        Rule r = rule(name);
        if (r == null) throw new IllegalArgumentException(name);
        return r;
    }

    /** /gamerule(바닐라): 이 월드가 읽는 값을 바꾼다. 따르는 중인 규칙이면 따르는 쪽(함께 쓰는 값)이 바뀐다. */
    public void set(String name, int value) {
        Rule r = require(name);
        if (parent != null && !values.containsKey(name)) {
            parent.set(name, value);
            return;
        }
        values.put(name, value);
        listener.accept(r, value);
    }

    /**
     * 플러그인이 월드 하나의 규칙을 바꾼다(Paper CraftWorld#setGameRule): 이 월드만 바뀐다. 따르던 규칙은 갈라지고(따르는 쪽과 값이 같아지면 다시
     * 따른다), 이 규칙을 따르던 월드는 옛 값으로 갈라진다.
     */
    public void setOnly(String name, int value) {
        Rule r = require(name);
        synchronized (parent != null ? parent.followers : followers) {
            if (parent != null) {
                if (parent.raw(name) == value) values.remove(name);
                else values.put(name, value);
            } else {
                int old = raw(name);
                if (old != value) for (GameRules f : followers) f.values.putIfAbsent(name, old);
                values.put(name, value);
            }
        }
        listener.accept(r, value);
    }

    /** 이 월드의 규칙을 value 로 하고 갈라져 있었으면 다시 따르게 한다(모든 월드를 한 값으로 — 따르는 쪽을 먼저 바꾼 뒤 부른다). */
    public void rejoin(String name, int value) {
        Rule r = require(name);
        if (parent == null) set(name, value);
        else if (values.remove(name) != null) listener.accept(r, value);
    }
}
