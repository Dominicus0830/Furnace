package org.domi.furnace.server.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.domi.furnace.api.config.ConfigSection;
import org.domi.furnace.server.config.PaperConfigImport.Analyzer;
import org.domi.furnace.server.config.PaperConfigImport.Kind;
import org.domi.furnace.server.config.game.GameKey;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.block.types.PortalForcer;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.i18n.Lang;

/**
 * spigot.yml·bukkit.yml·paper-world-defaults.yml 의 게임 값(몹 스폰·사라지는 시간·호퍼·성장·월드별 범위)을 furnace.yml 자리로 옮긴다.
 * 여기서는 옮길 값을 모으기만 하고, 쓰기는 {@link GameSettings#importInto} 가 한다. 바닐라(또는 전체 값)와 같은 값은 적지 않는다.
 */
final class PaperGameImport {

    private static final String SPIGOT = PaperConfigImport.SPIGOT, BUKKIT = PaperConfigImport.BUKKIT, PAPER = PaperConfigImport.PAPER_WORLD;
    private static final String SPIGOT_WORLDS = "world-settings.", SPAWNING = "entities.spawning.";

    /** bukkit.yml 의 spawn-limits 이름, ticks-per 이름, 몹 묶음. */
    private static final Object[][] BUKKIT_GROUPS = {
            {"monsters", "monster-spawns", MobCategory.MONSTER}, {"animals", "animal-spawns", MobCategory.CREATURE},
            {"water-animals", "water-spawns", MobCategory.WATER_CREATURE}, {"water-ambient", "water-ambient-spawns", MobCategory.WATER_AMBIENT},
            {"water-underground-creature", "water-underground-creature-spawns", MobCategory.UNDERGROUND_WATER_CREATURE},
            {"axolotls", "axolotl-spawns", MobCategory.AXOLOTLS}, {"ambient", "ambient-spawns", MobCategory.AMBIENT}};

    /** spigot.yml growth.&lt;이름>-modifier → 그 값이 걸리는 블록. */
    private static final String[][] GROWTH = {
            {"cactus", "cactus"}, {"cane", "sugar_cane"}, {"melon", "melon_stem"}, {"mushroom", "brown_mushroom", "red_mushroom"},
            {"pumpkin", "pumpkin_stem"},
            {"sapling", "oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling", "acacia_sapling", "dark_oak_sapling", "cherry_sapling",
                    "mangrove_propagule"},
            {"beetroot", "beetroots"}, {"carrot", "carrots"}, {"potato", "potatoes"}, {"torchflower", "torchflower_crop"}, {"wheat", "wheat"},
            {"netherwart", "nether_wart"}, {"vine", "vine"}, {"cocoa", "cocoa"}, {"bamboo", "bamboo", "bamboo_sapling"},
            {"sweetberry", "sweet_berry_bush"}, {"kelp", "kelp"}, {"twistingvines", "twisting_vines"}, {"weepingvines", "weeping_vines"},
            {"cavevines", "cave_vines"}, {"pitcherplant", "pitcher_crop"}};

    /** spigot.yml hunger.* 이름(furnace.yml 도 같다). */
    private static final String[] HUNGER = {"jump-walk-exhaustion", "jump-sprint-exhaustion", "combat-exhaustion", "regen-exhaustion",
            "swim-multiplier", "sprint-multiplier", "other-multiplier"};

    /** spigot.yml seed-&lt;이름>(furnace.yml seeds.&lt;이름>)과 Spigot 기본값(mineshaft·stronghold 는 "default"). */
    private static final String[][] SEEDS = {{"village", "10387312"}, {"desert", "14357617"}, {"igloo", "14357618"}, {"jungle", "14357619"},
            {"swamp", "14357620"}, {"monument", "10387313"}, {"shipwreck", "165745295"}, {"ocean", "14357621"}, {"outpost", "165745296"},
            {"endcity", "10387313"}, {"slime", "987234911"}, {"nether", "30084232"}, {"mansion", "10387319"}, {"fossil", "14357921"},
            {"portal", "34222645"}, {"ancientcity", "20083232"}, {"trailruins", "83469867"}, {"buriedtreasure", "10387320"},
            {"mineshaft", null}, {"stronghold", null}};

    /** paper-world-defaults.yml 의 몹 행동 칸 → furnace.yml 키. */
    private static final String[][] PAPER_MOBS = paperMobs();

    private static String[][] paperMobs() {
        List<String[]> out = new ArrayList<>();
        String b = "entities.behavior.", e = "entities.mob-effects.";
        for (String k : new String[] {"disable-creeper-lingering-effect", "disable-player-crits", "ender-dragons-death-always-places-dragon-egg",
                "piglins-guard-chests", "zombies-target-turtle-eggs", "disable-chest-cat-detection", "nerf-pigmen-from-nether-portals",
                "baby-zombie-movement-modifier", "zombie-villager-infection-chance"}) out.add(new String[] {b + k, "mobs." + k});
        for (String k : new String[] {"spiders-immune-to-poison-effect", "undead-immune-to-certain-effects"}) out.add(new String[] {e + k, "mobs." + k});
        out.add(new String[] {e + "immune-to-wither-effect.wither", "mobs.wither-immune-to-wither-effect"});
        out.add(new String[] {e + "immune-to-wither-effect.wither-skeleton", "mobs.wither-skeleton-immune-to-wither-effect"});
        for (String k : new String[] {"disable", "spawn-chance"}) out.add(new String[] {b + "pillager-patrols." + k, "pillager-patrols." + k});
        out.add(new String[] {b + "pillager-patrols.spawn-delay.ticks", "pillager-patrols.spawn-delay"});
        out.add(new String[] {b + "pillager-patrols.start.day", "pillager-patrols.start-day"});
        for (String k : new String[] {"spawn-chance-min", "spawn-chance-max", "spawn-chance-failure-increment", "spawn-day-length", "spawn-minute-length"}) {
            out.add(new String[] {SPAWNING + "wandering-trader." + k, "wandering-trader." + k});
        }
        return out.toArray(new String[0][]);
    }

    private final Analyzer a;
    /** 이미 옮기기로 한 자리(키·종류·월드) — 앞선 규칙이 이긴다. */
    private final Set<String> taken = new HashSet<>();

    private PaperGameImport(Analyzer a) { this.a = a; }

    static void rules(Analyzer a) {
        PaperGameImport g = new PaperGameImport(a);
        g.spawning();   // Paper 월드 값이 bukkit.yml 보다 먼저다(Paper 와 같은 순서)
        g.bukkit();
        g.spigot();
        g.paperRest();
    }

    // ------------------------------------------------------------------ 몹 스폰

    private void spawning() {
        for (MobCategory c : MobCategory.values()) {
            String limit = SPAWNING + "spawn-limits." + c.key(), ticks = SPAWNING + "ticks-per-spawn." + c.key();
            paperNumber(limit, GameKeys.SPAWN_LIMIT, c.key(), c.max());
            paperNumber(ticks, GameKeys.SPAWN_INTERVAL, c.key(), interval(c));
            for (String side : new String[] {"hard", "soft"}) {
                GameKey k = side.equals("hard") ? GameKeys.DESPAWN_HARD : GameKeys.DESPAWN_SOFT;
                String path = SPAWNING + "despawn-ranges." + c.key() + "." + side;
                Object v = a.val(PAPER, path);
                if (v == null) continue;
                int def = side.equals("hard") ? c.despawnDistance() : MobCategory.NO_DESPAWN_DISTANCE;
                if (isDefaultWord(v)) a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), String.valueOf(def), Lang.t("paperimport.game-default"));
                else put(PAPER, path, v, k, null, "#" + c.key(), v, def, null);
            }
        }
    }

    private static int interval(MobCategory c) { return c.isPersistent() ? 400 : 1; }

    /** Paper 의 "-1·default = 서버 값" 칸. */
    private void paperNumber(String path, GameKey k, String type, int def) {
        Object v = a.val(PAPER, path);
        if (v == null) return;
        Long n = Analyzer.asLong(v);
        if (isDefaultWord(v) || n != null && n < 0) {
            a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), String.valueOf(def), Lang.t("paperimport.game-default"));
        } else {
            put(PAPER, path, v, k, null, type, v, def, null);
        }
    }

    private void bukkit() {
        for (Object[] row : BUKKIT_GROUPS) {
            MobCategory c = (MobCategory) row[2];
            bukkitNumber("spawn-limits." + row[0], GameKeys.SPAWN_LIMIT, c.key(), c.max());
            bukkitNumber("ticks-per." + row[1], GameKeys.SPAWN_INTERVAL, c.key(), interval(c));
        }
    }

    /** bukkit.yml 의 음수는 "서버 값"이다. */
    private void bukkitNumber(String path, GameKey k, String type, int def) {
        Object v = a.val(BUKKIT, path);
        if (v == null) return;
        Long n = Analyzer.asLong(v);
        if (n != null && n < 0) a.keptDefault(BUKKIT, path, v, "furnace.yml " + k.path(), String.valueOf(def), Lang.t("paperimport.game-default"));
        else put(BUKKIT, path, v, k, null, type, v, def, null);
    }

    // ------------------------------------------------------------------ spigot.yml world-settings

    private void spigot() {
        ConfigSection d = a.docs.get(SPIGOT);
        ConfigSection ws = d == null ? null : d.getSection("world-settings");
        if (ws == null) return;
        // default 를 먼저 — 월드 값은 default 와 견준다
        if (ws.getSection("default") != null) spigotWorld("default", null);
        for (String world : ws.keys(false)) if (!world.equals("default")) spigotWorld(world, world);
    }

    private void spigotWorld(String section, String world) {
        String base = SPIGOT_WORLDS + section + ".";
        spigot(base, "item-despawn-rate", GameKeys.ITEM_DESPAWN, world, null, 6000);
        spigot(base, "arrow-despawn-rate", GameKeys.ARROW_DESPAWN, world, null, 1200);
        spigot(base, "trident-despawn-rate", GameKeys.TRIDENT_DESPAWN, world, null, 1200);
        spigot(base, "ticks-per.hopper-transfer", GameKeys.HOPPER_TRANSFER, world, null, 8);
        spigot(base, "ticks-per.hopper-check", GameKeys.HOPPER_CHECK, world, null, 1);
        spigot(base, "hopper-amount", GameKeys.HOPPER_AMOUNT, world, null, 1);
        Object range = a.val(SPIGOT, base + "mob-spawn-range");
        if (range != null) {
            Long n = Analyzer.asLong(range);
            Object v = n == null ? range : (Object) Math.clamp(n, 1L, 8L);   // 8 청크(128칸) 밖은 바닐라가 스폰하지 않는다
            put(SPIGOT, base + "mob-spawn-range", range, GameKeys.SPAWN_RANGE, world, null, v, 8, inherited("mob-spawn-range", world));
        }
        for (String[] row : GROWTH) {
            String key = "growth." + row[0] + "-modifier";
            Object v = a.val(SPIGOT, base + key);
            if (v == null) continue;
            Object up = inherited(key, world);
            for (int i = 1; i < row.length; i++) put(SPIGOT, base + key, v, GameKeys.GROWTH_SPEED, world, row[i], v, 100, up);
        }
        for (String k : HUNGER) {
            GameKey key = GameKeys.byPath("hunger." + k);
            spigot(base, "hunger." + k, key, world, null, key.defaultValue());
        }
        for (String k : new String[] {"nerf-spawner-mobs", "zombie-aggressive-towards-villager", "enable-zombie-pigmen-portal-spawns"}) {
            GameKey key = GameKeys.byPath("mobs." + k);
            spigot(base, k, key, world, null, key.defaultValue());
        }
        spigot(base, "thunder-chance", GameKeys.THUNDER_CHANCE, world, null, 100_000);
        spigot(base, "hanging-tick-frequency", GameKeys.HANGING_TICKS, world, null, 100);
        spigot(base, "wither-spawn-sound-radius", GameKeys.WITHER_SOUND_RADIUS, world, null, 0);
        spigot(base, "end-portal-sound-radius", GameKeys.PORTAL_SOUND_RADIUS, world, null, 0);
        spigot(base, "dragon-death-sound-radius", GameKeys.DRAGON_SOUND_RADIUS, world, null, 0);
        spigot(base, "growth.glowberry-modifier", GameKeys.GLOW_BERRY_PERCENT, world, null, 100);
        Object tnt = a.val(SPIGOT, base + "max-tnt-per-tick");
        if (tnt != null) {   // Spigot 기본 100 은 옮기지 않는다(바닐라는 제한이 없다)
            Long n = Analyzer.asLong(tnt);
            if (world == null && n != null && n == 100) {
                a.keptDefault(SPIGOT, base + "max-tnt-per-tick", tnt, "furnace.yml " + GameKeys.MAX_TNT_PER_TICK.path(), "-1", Lang.t("paperimport.tnt-limit"));
            } else {
                put(SPIGOT, base + "max-tnt-per-tick", tnt, GameKeys.MAX_TNT_PER_TICK, world, null, tnt, -1, inherited("max-tnt-per-tick", world));
            }
        }
        for (String[] row : SEEDS) {
            Object v = a.val(SPIGOT, base + "seed-" + row[0]);
            if (v == null) continue;
            GameKey key = GameKeys.byPath("seeds." + row[0]);
            if (isDefaultWord(v)) a.keptDefault(SPIGOT, base + "seed-" + row[0], v, "furnace.yml " + key.path(), "-1", Lang.t("paperimport.game-default"));
            else put(SPIGOT, base + "seed-" + row[0], v, key, world, null, v, row[1] == null ? null : Integer.valueOf(row[1]), inherited("seed-" + row[0], world));
        }
        if (world != null) worldRanges(base, world);
    }

    private void spigot(String base, String key, GameKey k, String world, String type, Object def) {
        Object v = a.val(SPIGOT, base + key);
        if (v != null) put(SPIGOT, base + key, v, k, world, type, v, def, inherited(key, world));
    }

    /** 월드 칸이 물려받는 default 칸의 값(없거나 default 칸 자신이면 null). */
    private Object inherited(String key, String world) {
        if (world == null) return null;
        ConfigSection d = a.docs.get(SPIGOT);
        String path = SPIGOT_WORLDS + "default." + key;
        return d.contains(path, true) ? d.get(path) : null;
    }

    /** 활성 범위·추적 거리·합치기·밀기의 월드별 값(default 칸은 furnace.properties 로 옮긴다). */
    private void worldRanges(String base, String world) {
        for (String[] k : EntityActivationSettings.INT_KEYS) range(base, "entity-activation-range." + k[0], "entity-activation-range." + k[0].replace('.', '-'), world);
        for (String[] k : EntityActivationSettings.BOOL_KEYS) range(base, "entity-activation-range." + k[0], "entity-activation-range." + k[0], world);
        for (String[] k : EntityHandleSettings.TRACKING_KEYS) range(base, "entity-tracking-range." + k[0], "entity-tracking-range." + k[0], world);
        range(base, "merge-radius.item", "merge-radius.item", world);
        range(base, "merge-radius.exp", "merge-radius.exp", world);
        range(base, "max-entity-collisions", "collisions.max-entity-collisions", world);
    }

    private void range(String base, String key, String furnaceKey, String world) {
        GameKey k = GameKeys.byPath(furnaceKey);
        if (k == null) return;
        Object v = a.val(SPIGOT, base + key);
        if (v != null) put(SPIGOT, base + key, v, k, world, null, v, k.defaultValue(), inherited(key, world));
    }

    // ------------------------------------------------------------------ paper-world-defaults.yml 의 나머지

    private void paperRest() {
        for (String side : new String[] {"creative", "non-player"}) {
            String path = SPAWNING + side + "-arrow-despawn-rate";
            GameKey k = side.equals("creative") ? GameKeys.CREATIVE_ARROW_DESPAWN : GameKeys.MOB_ARROW_DESPAWN;
            Object v = a.val(PAPER, path);
            if (v == null) continue;
            if (isDefaultWord(v)) a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), "-2", Lang.t("paperimport.game-default"));
            else put(PAPER, path, v, k, null, null, v, -2, null);
        }
        Object move = a.val(PAPER, "hopper.disable-move-event");
        if (move != null) {
            Boolean b = Analyzer.asBool(move);
            put(PAPER, "hopper.disable-move-event", move, GameKeys.HOPPER_MOVE_EVENT, null, null, b == null ? move : !b, true, null);
        }
        Object occluding = a.val(PAPER, "hopper.ignore-occluding-blocks");
        if (occluding != null) put(PAPER, "hopper.ignore-occluding-blocks", occluding, GameKeys.HOPPER_IGNORE_OCCLUDED, null, null, occluding, false, null);
        for (String[] m : PAPER_MOBS) {
            GameKey k = GameKeys.byPath(m[1]);
            Object v = a.val(PAPER, m[0]);
            if (v == null) continue;
            if (isDefaultWord(v)) a.keptDefault(PAPER, m[0], v, "furnace.yml " + k.path(), String.valueOf(k.defaultValue()), Lang.t("paperimport.game-default"));
            else put(PAPER, m[0], v, k, null, null, v, k.defaultValue(), null);
        }
        paper("environment.disable-thunder", GameKeys.DISABLE_THUNDER, false);
        paper("environment.disable-ice-and-snow", GameKeys.DISABLE_ICE_AND_SNOW, false);
        paper("environment.fire-tick-delay", GameKeys.FIRE_TICK_DELAY, 30);
        paper("spawn.keep-spawn-loaded", GameKeys.KEEP_SPAWN_LOADED, true);
        paper("spawn.allow-using-signs-inside-spawn-protection", GameKeys.SPAWN_PROTECTION_SIGNS, false);
        for (GameKey k : GameKeys.all()) {   // 남의 장비 정보 가리기
            if (!k.path().startsWith("item-obfuscation.")) continue;
            String path = "anticheat.obfuscation.items." + k.path().substring("item-obfuscation.".length());
            Object v = a.val(PAPER, path);
            if (v == null) continue;
            if (Boolean.TRUE.equals(v)) put(PAPER, path, v, k, null, null, true, null, null);
            else a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), "false", Lang.t("paperimport.game-default"));
        }
        for (GameKey k : GameKeys.all()) {   // 엑스레이 막기: 이름이 Paper anticheat.anti-xray 와 같다
            if (!k.path().startsWith("anti-xray.")) continue;
            String path = "anticheat." + k.path();
            Object v = a.val(PAPER, path);
            if (v != null) put(PAPER, path, v, k, null, null, v, k.defaultValue(), null);
        }
        for (String k : new String[] {"disable-unloaded-chunk-enderpearl-exploit", "prevent-tnt-from-moving-in-water", "split-overstacked-loot",
                "fix-items-merging-through-walls", "falling-block-height-nerf", "tnt-entity-height-nerf"}) same("fixes." + k, "fixes." + k);
        for (String k : new String[] {"only-players-collide", "allow-vehicle-collisions", "fix-climbing-bypassing-cramming-rule"}) {
            same("collisions." + k, "collisions." + k);
        }
        for (String k : new String[] {"item-frame-cursor-limit", "item-frame-cursor-update-interval"}) same("maps." + k, "maps." + k);
        for (String k : new String[] {"disable-end-credits", "max-leash-distance", "disable-sprint-interruption-on-attack", "shield-blocking-delay",
                "disable-relative-projectile-velocity"}) same("misc." + k, "misc." + k);
        same("entities.tracking-range-y.enabled", "entity-tracking-range.y-enabled");
        for (String[] m : new String[][] {{"player", "players"}, {"animal", "animals"}, {"monster", "monsters"}, {"misc", "misc"},
                {"display", "display"}, {"other", "other"}}) same("entities.tracking-range-y." + m[0], "entity-tracking-range.y-" + m[1]);
        altItems();
        behaviours();
        featureSeeds();
        growthAndTimers();
        saveLimits();
        environment();
    }

    /** 몹·스폰 동작과 청크·엔티티 틱 스위치. */
    private void behaviours() {
        String b = "entities.behavior.";
        for (String k : new String[] {"allow-spider-world-border-climbing", "parrots-are-unaffected-by-player-movement", "should-remove-dragon",
                "spawner-nerfed-mobs-should-jump", "experience-merge-max-value"}) same(b + k, "mobs." + k);
        same(b + "mobs-can-always-pick-up-loot.zombies", "mobs.zombies-always-pick-up-loot");
        same(b + "mobs-can-always-pick-up-loot.skeletons", "mobs.skeletons-always-pick-up-loot");
        same("entities.entities-target-with-follow-range", "mobs.entities-target-with-follow-range");
        same("entities.sniffer.hatch-time", "mobs.sniffer-hatch-ticks");
        same("entities.sniffer.boosted-hatch-time", "mobs.sniffer-boosted-hatch-ticks");
        doorBreaking(b + "door-breaking-difficulty");

        paper(b + "phantoms-spawn-attempt-min-seconds", GameKeys.PHANTOM_ATTEMPT_MIN, 60);
        paper(b + "phantoms-spawn-attempt-max-seconds", GameKeys.PHANTOM_ATTEMPT_MAX, 119);
        paper(b + "pillager-patrols.spawn-delay.per-player", GameKeys.PATROL_DELAY_PER_PLAYER, false);
        paper(b + "pillager-patrols.start.per-player", GameKeys.PATROL_START_PER_PLAYER, false);
        for (String k : new String[] {"all-chunks-are-slime-chunks", "count-all-mobs-for-spawning", "iron-golems-can-spawn-in-air"}) {
            same(SPAWNING + k, "mob-spawning." + k);
        }
        same(SPAWNING + "disable-mob-spawner-spawn-egg-transformation", "mob-spawning.disable-spawner-spawn-egg-transformation");
        same(SPAWNING + "skeleton-horse-thunder-spawn-chance", "mob-spawning.skeleton-horse-thunder-chance");
        same(SPAWNING + "slime-spawn-height.slime-chunk.maximum", "mob-spawning.slime-chunk-max-height");
        same(SPAWNING + "slime-spawn-height.surface-biome.minimum", "mob-spawning.slime-swamp-min-height");
        same(SPAWNING + "slime-spawn-height.surface-biome.maximum", "mob-spawning.slime-swamp-max-height");
        same(SPAWNING + "wateranimal-spawn-height.minimum", "mob-spawning.water-animal-min-height");
        same(SPAWNING + "wateranimal-spawn-height.maximum", "mob-spawning.water-animal-max-height");

        same("entities.armor-stands.tick", "entity-ticking.armor-stands");
        same("entities.armor-stands.do-collision-entity-lookups", "entity-ticking.armor-stand-collision-lookups");
        same("chunks.fixed-chunk-inhabited-time", "misc.fixed-chunk-inhabited-time");
        same("chunks.prevent-moving-into-unloaded-chunks", "misc.prevent-moving-into-unloaded-chunks");
        same("misc.show-sign-click-command-failure-msgs-to-player", "misc.show-sign-click-command-failure-msgs-to-player");
        same("misc.update-pathfinding-on-block-update", "misc.update-pathfinding-on-block-update");
    }

    /** door-breaking-difficulty.&lt;몹> 목록 → 가장 낮은 난이도 하나. 바닐라와 같은 몹은 적지 않는다. */
    /** paper feature-seeds.features(configured feature 이름: 씨앗) → seeds.features. */
    private void featureSeeds() {
        ConfigSection d = a.docs.get(PAPER);
        ConfigSection features = d == null ? null : d.getSection("feature-seeds.features");
        if (features == null) return;
        StringBuilder out = new StringBuilder();
        for (String name : features.keys(false)) {
            if (!(a.val(PAPER, "feature-seeds.features." + name) instanceof Number n)) continue;
            if (!out.isEmpty()) out.append(',');
            out.append(name).append('=').append(n.longValue());
        }
        if (!out.isEmpty()) put(PAPER, "feature-seeds.features", out.toString(), GameKeys.FEATURE_SEEDS, null, null, out.toString(), null, null);
    }

    private void doorBreaking(String base) {
        ConfigSection d = a.docs.get(PAPER);
        ConfigSection types = d == null ? null : d.getSection(base);
        if (types == null) return;
        List<String> order = List.of("easy", "normal", "hard");
        for (String type : types.keys(false)) {
            String path = base + "." + type;
            Object v = a.val(PAPER, path);
            if (!(v instanceof List<?> list)) continue;
            int min = order.size();   // 빈 목록 = 안 부순다
            for (Object o : list) {
                String name = String.valueOf(o).strip().toLowerCase(Locale.ROOT);
                int i = name.equals("peaceful") ? 0 : order.indexOf(name);
                if (i >= 0) min = Math.min(min, i);
            }
            String value = min < order.size() ? order.get(min) : "never";
            String vanilla = type.endsWith("vindicator") ? "normal" : "hard";
            if (value.equals(vanilla)) a.keptDefault(PAPER, path, v, "furnace.yml " + GameKeys.DOOR_BREAKING.path(), "default", Lang.t("paperimport.game-default"));
            else put(PAPER, path, v, GameKeys.DOOR_BREAKING, null, type, value, null, null);
        }
    }

    /** 자라는 키·몹 스폰 밝기·tick-rates·낚시. */
    private void growthAndTimers() {
        paper("max-growth-height.cactus", GameKeys.CACTUS_HEIGHT, 3);
        paper("max-growth-height.reeds", GameKeys.CANE_HEIGHT, 3);
        paper("max-growth-height.bamboo.max", GameKeys.BAMBOO_MAX_HEIGHT, 16);
        paper("max-growth-height.bamboo.min", GameKeys.BAMBOO_MIN_HEIGHT, 11);
        clamped(SPAWNING + "monster-spawn-max-light-level", GameKeys.MONSTER_BLOCK_LIGHT, -1, 15);

        Object spawner = a.val(PAPER, "tick-rates.mob-spawner");
        if (spawner != null) {   // Paper 의 -1 은 멈춤, furnace.yml 은 0
            Long n = Analyzer.asLong(spawner);
            put(PAPER, "tick-rates.mob-spawner", spawner, GameKeys.SPAWNER_TICKS, null, null, n != null && n < 0 ? (Object) 0 : spawner, 1, null);
        }
        paper("tick-rates.container-update", GameKeys.CONTAINER_UPDATE, 1);
        Object grass = a.val(PAPER, "tick-rates.grass-spread");
        if (grass != null) {   // N 틱마다 한 번 = 100/N %, 1 미만은 번지지 않는다
            Long n = Analyzer.asLong(grass);
            if (n == null) a.ignored(PAPER, "tick-rates.grass-spread", grass, Lang.t("paperimport.not-number"));
            else put(PAPER, "tick-rates.grass-spread", grass, GameKeys.CHANGE_SPEED, null, "grass_block", n < 1 ? 0 : 100.0 / n, 100, null);
        }
        unlessNegative("tick-rates.sensor.villager.secondarypoisensor", GameKeys.VILLAGER_WORK_BLOCKS, 40);
        unlessNegative("tick-rates.behavior.villager.validatenearbypoi", GameKeys.VILLAGER_POI_CHECK, 1);

        paper("fishing-time-range.minimum", GameKeys.FISHING_MIN_WAIT, 100);
        paper("fishing-time-range.maximum", GameKeys.FISHING_MAX_WAIT, 600);
    }

    /** -1 은 "바닐라 주기". */
    private void unlessNegative(String path, GameKey k, int def) {
        Object v = a.val(PAPER, path);
        if (v == null) return;
        Long n = Analyzer.asLong(v);
        if (n != null && n < 0) a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), String.valueOf(def), Lang.t("paperimport.game-default"));
        else put(PAPER, path, v, k, null, null, v, def, null);
    }

    private void saveLimits() {
        String base = "chunks.entity-per-chunk-save-limit";
        ConfigSection d = a.docs.get(PAPER);
        ConfigSection types = d == null ? null : d.getSection(base);
        if (types == null) return;
        for (String type : types.keys(false)) {
            String path = base + "." + type;
            Object v = a.val(PAPER, path);
            if (v != null) put(PAPER, path, v, GameKeys.ENTITY_SAVE_LIMIT, null, type, v, -1, null);
        }
    }

    /** environment.* 의 차원문·살얼음·보물 지도·용암 옆 물·폭발 밀림·네더 천장·기반암. */
    private void environment() {
        String e = "environment.";
        clamped(e + "portal-search-radius", GameKeys.PORTAL_SEARCH, 128, PortalForcer.MAX_SEARCH);
        clamped(e + "portal-create-radius", GameKeys.PORTAL_CREATE, 16, 64);
        paper(e + "portal-search-vanilla-dimension-scaling", GameKeys.PORTAL_SCALE, true);
        paper(e + "frosted-ice.enabled", GameKeys.FROSTED_ICE_MELTS, true);
        paper(e + "frosted-ice.delay.min", GameKeys.FROSTED_ICE_MIN, 20);
        paper(e + "frosted-ice.delay.max", GameKeys.FROSTED_ICE_MAX, 40);
        paper(e + "treasure-maps.enabled", GameKeys.TREASURE_MAPS, true);
        paper(e + "treasure-maps.find-already-discovered.villager-trade", GameKeys.TREASURE_TRADE_FOUND, false);
        String loot = e + "treasure-maps.find-already-discovered.loot-tables";
        Object found = a.val(PAPER, loot);
        if (found != null) {
            Boolean b = Analyzer.asBool(found);
            Object v = b != null ? (b ? "allow" : "skip") : isDefaultWord(found) ? "loot-table" : found;
            put(PAPER, loot, found, GameKeys.TREASURE_LOOT_FOUND, null, null, v, "loot-table", null);
        }
        paper(e + "water-over-lava-flow-speed", GameKeys.WATER_BY_LAVA_TICKS, 5);
        String knock = e + "disable-explosion-knockback";
        Object off = a.val(PAPER, knock);
        if (off != null) {
            if (Boolean.TRUE.equals(Analyzer.asBool(off))) put(PAPER, knock, off, GameKeys.EXPLOSION_KNOCKBACK, null, "player", 0, null, null);
            else a.keptDefault(PAPER, knock, off, "furnace.yml " + GameKeys.EXPLOSION_KNOCKBACK.path(), "100", Lang.t("paperimport.game-default"));
        }
        String roof = e + "nether-ceiling-void-damage-height";
        Object height = a.val(PAPER, roof);
        if (height != null) {   // "disabled"(옛 설정은 0) = 끔
            Long n = Analyzer.asLong(height);
            boolean disabled = height instanceof String s && s.strip().equalsIgnoreCase("disabled") || n != null && n <= 0;
            put(PAPER, roof, height, GameKeys.NETHER_ROOF_DAMAGE, null, null, disabled ? (Object) (-1) : height, -1, null);
        }
        paper(e + "generate-flat-bedrock", GameKeys.FLAT_BEDROCK, false);
    }

    /** max 를 넘는 값은 max 로 줄여 옮기고 그렇게 했다고 적는다. */
    private void clamped(String path, GameKey k, int def, int max) {
        Object v = a.val(PAPER, path);
        if (v == null) return;
        Long n = Analyzer.asLong(v);
        if (n != null && n > max) put(PAPER, path, v, k, null, null, max, def, null, Lang.t("paperimport.clamped", max));
        else put(PAPER, path, v, k, null, null, v, def, null);
    }

    /** Paper 월드 값 하나를 같은 뜻의 furnace.yml 키에. "disabled"·"default" 는 끔(높이 2048, 추적 -1). */
    private void same(String path, String furnaceKey) {
        GameKey k = GameKeys.byPath(furnaceKey);
        Object v = a.val(PAPER, path);
        if (v == null) return;
        if (v instanceof String s && (s.strip().equalsIgnoreCase("disabled") || s.strip().equalsIgnoreCase("default"))) {
            a.keptDefault(PAPER, path, v, "furnace.yml " + k.path(), String.valueOf(k.defaultValue()), Lang.t("paperimport.game-default"));
        } else {
            put(PAPER, path, v, k, null, null, v, k.defaultValue(), null);
        }
    }

    private void paper(String path, GameKey k, Object def) {
        Object v = a.val(PAPER, path);
        if (v != null) put(PAPER, path, v, k, null, null, v, def, null);
    }

    /** 아이템별 사라지는 시간. Paper 처럼 월드 값보다 앞선다(furnace.yml 도 종류별 값이 월드 값보다 앞선다). */
    private void altItems() {
        String base = SPAWNING + "alt-item-despawn-rate";
        Object enabled = a.val(PAPER, base + ".enabled");
        if (!Boolean.TRUE.equals(enabled == null ? null : Analyzer.asBool(enabled))) {
            a.group(Kind.DEFAULT, PAPER, base, "", Lang.t("paperimport.alt-item-disabled"));
            return;
        }
        ConfigSection items = a.docs.get(PAPER).getSection(base + ".items");
        if (items == null) return;
        for (String item : items.keys(false)) {
            String path = base + ".items." + item;
            Object v = a.val(PAPER, path);
            if (v != null) put(PAPER, path, v, GameKeys.ITEM_DESPAWN, null, item, v, null, null);
        }
    }

    // ------------------------------------------------------------------ 한 값

    private static boolean isDefaultWord(Object v) { return v instanceof String s && s.strip().equalsIgnoreCase("default"); }

    /**
     * 원본 칸(file·path = raw)의 값 value 를 k(world·type)에 옮기기로 한다. up(default 칸 값)이 있으면 그것과, 없으면 def 와 같을 때는 적지 않는다.
     * def 가 null 이면 늘 적는다.
     */
    private void put(String file, String path, Object raw, GameKey k, String world, String type, Object value, Object def, Object up) {
        put(file, path, raw, k, world, type, value, def, up, Lang.t("paperimport.game"));
    }

    private void put(String file, String path, Object raw, GameKey k, String world, String type, Object value, Object def, Object up, String note) {
        Object v, same;
        try {
            v = k.parse(value);
            Object from = up != null ? up : def;
            same = from == null ? null : parseOr(k, from, def);
        } catch (IllegalArgumentException e) {
            a.ignored(file, path, raw, e.getMessage());
            return;
        }
        String where = (world == null ? "" : " @" + world) + (type == null ? "" : " [" + type + "]");
        String target = "furnace.yml " + k.path() + where + "=" + text(v);
        String old = world != null || k.legacy() == null && k.legacyTyped() == null ? null
                : type == null ? k.legacy() : k.legacyTyped() == null ? null : k.legacyTyped() + type;
        if (old != null && a.existing.containsKey(old)) {
            a.add(Kind.KEPT, file, path, raw, old, Lang.t("paperimport.kept-existing", old));
        } else if (Objects.equals(v, same)) {
            a.add(Kind.DEFAULT, file, path, raw, target, Lang.t("paperimport.game-default"));
        } else if (!taken.add(k.path() + where)) {
            a.add(Kind.KEPT, file, path, raw, target, Lang.t("paperimport.kept-earlier", k.path() + where));
        } else {
            a.game.add(new PaperConfigImport.GameImport(a.entries.size(), new GameSettings.Edit(k.path(), world, type, v)));
            a.add(Kind.IMPORTED, file, path, raw, target, note);
        }
    }

    private static Object parseOr(GameKey k, Object from, Object def) {
        try {
            return k.parse(from);
        } catch (IllegalArgumentException e) {
            return def == null ? null : k.parse(def);
        }
    }

    private static String text(Object v) {
        return v instanceof Double d && d == Math.rint(d) ? Long.toString(d.longValue()) : String.valueOf(v);
    }
}
