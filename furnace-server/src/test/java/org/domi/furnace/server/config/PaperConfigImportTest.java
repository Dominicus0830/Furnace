// Paper/Spigot 설정 가져오기: 대응 키 옮기기, 이미 있는 키 보존, 기본값 건너뛰기, 못 옮긴 키 보고.
package org.domi.furnace.server.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import org.domi.furnace.server.config.PaperConfigImport.Entry;
import org.domi.furnace.server.config.PaperConfigImport.Kind;
import org.domi.furnace.server.config.PaperConfigImport.Result;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameSettings;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.config.game.TypeScope;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.ConnectionLimits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PaperConfigImportTest {

    private static void write(Path dir, String rel, String text) throws Exception {
        Path p = dir.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
    }

    private static final String BUKKIT = """
            # This is the main configuration file for Bukkit.
            settings:
              allow-end: true
              warn-on-overload: true
              permissions-file: permissions.yml
              update-folder: update
              plugin-profiling: false
              connection-throttle: 4000
              query-plugins: true
              deprecated-verbose: default
              shutdown-message: Server closed
              minimum-api: none
              use-map-color-cache: true
            spawn-limits:
              monsters: 70
              animals: 10
              water-animals: 5
              water-ambient: 20
              water-underground-creature: 5
              axolotls: 5
              ambient: 15
            chunk-gc:
              period-in-ticks: 600
            ticks-per:
              animal-spawns: 400
              monster-spawns: 1
              water-spawns: 1
              water-ambient-spawns: 1
              water-underground-creature-spawns: 1
              axolotl-spawns: 1
              ambient-spawns: 1
              autosave: 12000
            aliases: now-in-commands.yml
            """;

    private static final String SPIGOT = """
            config-version: 12
            settings:
              debug: false
              bungeecord: true
              timeout-time: 90
              restart-on-crash: true
              restart-script: ./start.sh
              netty-threads: 4
              attribute:
                maxHealth:
                  max: 2048.0
              sample-count: 12
              player-shuffle: 0
              user-cache-size: 1000
              save-user-cache-on-stop-only: false
              moved-wrongly-threshold: 0.0625
              moved-too-quickly-multiplier: 10.0
              log-villager-deaths: true
              log-named-deaths: true
            messages:
              whitelist: You are not whitelisted on this server!
              unknown-command: Unknown command. Type "/help" for help.
              server-full: The server is full!
              outdated-client: Outdated client! Please use {0}
              outdated-server: Outdated server! I'm still on {0}
              restart: Server is restarting
            commands:
              tab-complete: 0
              send-namespaced: true
              log: true
              spam-exclusions:
              - /skill
              silent-commandblock-console: false
              replace-commands:
              - setblock
            world-settings:
              default:
                view-distance: 6
                simulation-distance: default
                mob-spawn-range: 6
                growth:
                  cactus-modifier: 100
                  cane-modifier: 100
                entity-activation-range:
                  animals: 32
                  monsters: 32
                  water: 16
                  villagers: 32
                  flying-monsters: 32
            """;

    private static final String PAPER_GLOBAL = """
            _version: 29
            proxies:
              bungee-cord:
                online-mode: true
              proxy-protocol: true
              velocity:
                enabled: false
                online-mode: true
                secret: ''
            chunk-system:
              io-threads: 6
              worker-threads: -1
            item-validation:
              display-name: 4000
              loc-name: 8192
              lore-line: 8192
              resolve-selectors-in-books: false
              book:
                author: 8192
                page: 16384
                title: 8192
            spam-limiter:
              incoming-packet-threshold: 150
              tab-spam-limit: 500
            packet-limiter:
              kick-message: <red><lang:disconnect.exceeded_packet_rate>
              all-packets:
                action: KICK
                interval: 7.0
                max-packet-rate: 500.0
            logging:
              log-player-ip-addresses: false
            watchdog:
              early-warning-every: 5000
            chunk-loading-basic:
              player-max-chunk-send-rate: 60.0
              target-player-chunk-send-rate: 100.0
            unsupported-settings:
              allow-piston-duplication: false
              allow-headless-pistons: false
            some-future-feature:
              enabled: true
              mode: fast
            """;

    private static final String PAPER_WORLD = """
            _version: 30
            chunks:
              auto-save-interval: default
              delay-chunk-unloads-by: 30s
              max-auto-save-chunks-per-tick: 24
              prevent-moving-into-unloaded-chunks: false
            anti-xray:
              enabled: false
            entities:
              spawning:
                spawn-limits:
                  monsters: 70
            """;

    private static Result run(Path dir, Properties existing) {
        return PaperConfigImport.analyze(PaperConfigImport.detect(dir), existing);
    }

    private static void all(Path dir) throws Exception {
        write(dir, "bukkit.yml", BUKKIT);
        write(dir, "spigot.yml", SPIGOT);
        write(dir, "config/paper-global.yml", PAPER_GLOBAL);
        write(dir, "config/paper-world-defaults.yml", PAPER_WORLD);
    }

    private static List<Entry> of(Result r, Kind k) {
        return r.entries().stream().filter(e -> e.kind() == k).toList();
    }

    private static boolean has(Result r, Kind k, String file, String key) {
        return r.entries().stream().anyMatch(e -> e.kind() == k && e.file().equals(file) && e.key().equals(key));
    }

    @Test
    void mapsEquivalentKeysAndSkipsPaperDefaults(@TempDir Path dir) throws Exception {
        all(dir);
        Result r = run(dir, new Properties());

        assertEquals("true", r.toWrite().get("bungeecord"));
        assertEquals("true", r.toWrite().get("proxy-protocol"));
        assertEquals("6", r.toWrite().get("io-threads"));
        assertEquals("12000", r.toWrite().get("autosave-ticks"), "paper 는 default 라 bukkit.yml ticks-per.autosave 를 따른다");
        assertEquals("600", r.toWrite().get("chunk-eviction-grace-ticks"), "30s = 600틱");
        assertEquals("6", r.toWrite().get("view-distance.default"), "spigot.yml world-settings.default.view-distance(simulation-distance 는 default 라 안 쓴다)");
        assertEquals("4000", r.toWrite().get("limits.item.display-name"));
        assertEquals("150", r.toWrite().get("limits.use-window-ms"));
        // Paper 기본값과 같은 것은 옮기지 않고 DEFAULT 로만 남긴다
        assertFalse(r.toWrite().containsKey("limits.item.lore-line"));
        assertFalse(r.toWrite().containsKey("limits.item.book-page"));
        assertFalse(r.toWrite().containsKey("limits.item.book-author"));
        assertFalse(r.toWrite().containsKey("limits.item.item-name"));
        assertTrue(has(r, Kind.DEFAULT, "paper-global.yml", "item-validation.lore-line"));
        assertTrue(has(r, Kind.DEFAULT, "paper-global.yml", "item-validation.book.page"));
        // 옮기지 않는 키는 쓰지 않는다
        assertEquals(List.of("autosave-ticks", "bungeecord", "chunk-eviction-grace-ticks", "io-threads", "limits.item.display-name", "limits.use-window-ms", "proxy-protocol", "view-distance.default"),
                r.toWrite().keySet().stream().sorted().toList());
    }

    /** bukkit.yml settings.permissions-file · paper-global misc.load-permissions-yml-before-plugins → 호환 계층 권한 파일 키. 기본과 같으면 옮기지 않는다. */
    @Test
    void importsPermissionsFileSettings(@TempDir Path dir) throws Exception {
        write(dir, "bukkit.yml", """
                settings:
                  permissions-file: perms/server.yml
                """);
        write(dir, "config/paper-global.yml", """
                misc:
                  load-permissions-yml-before-plugins: false
                """);
        Result r = run(dir, new Properties());
        assertEquals("perms/server.yml", r.toWrite().get("plugins.compat.permissions-file"));
        assertEquals("false", r.toWrite().get("plugins.compat.permissions-before-plugins"));

        write(dir, "bukkit.yml", """
                settings:
                  permissions-file: permissions.yml
                """);
        write(dir, "config/paper-global.yml", """
                misc:
                  load-permissions-yml-before-plugins: true
                """);
        Result d = run(dir, new Properties());
        assertFalse(d.toWrite().containsKey("plugins.compat.permissions-file"));
        assertFalse(d.toWrite().containsKey("plugins.compat.permissions-before-plugins"));
        assertTrue(has(d, Kind.DEFAULT, "bukkit.yml", "settings.permissions-file"));
        assertTrue(has(d, Kind.DEFAULT, "paper-global.yml", "misc.load-permissions-yml-before-plugins"));
    }

    @Test
    void importsSpigotActivationRange(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    entity-activation-range:
                      animals: 16
                      monsters: 32
                      raiders: 32
                      tick-inactive-villagers: false
                      wake-up-inactive:
                        animals-max-per-tick: 2
                  nether:
                    entity-activation-range:
                      monsters: 8
                """);
        Result r = run(dir, new Properties());
        assertEquals("16", r.toWrite().get("entity-activation-range.animals"));
        assertEquals("32", r.toWrite().get("entity-activation-range.raiders"));
        assertEquals("false", r.toWrite().get("entity-activation-range.tick-inactive-villagers"));
        assertEquals("2", r.toWrite().get("entity-activation-range.wake-up-inactive.animals-max-per-tick"));
        assertEquals("16", r.toWrite().get("entity-activation-range.villagers"), "villagers 키 없는 Spigot 파일: 주민은 animals 범위");
        assertFalse(r.toWrite().containsKey("entity-activation-range.water"), "water 키 없는 Spigot 파일: 물 동물은 animals 범위(16) — Furnace 기본과 같다");
        assertEquals("16", r.toWrite().get("entity-activation-range.flying-monsters"), "flying-monsters 키 없는 Spigot 파일: 가스트·팬텀은 misc 범위(Spigot 기본 16)");
        assertFalse(r.toWrite().containsKey("entity-activation-range.monsters"), "기본과 같은 값은 옮기지 않는다");
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "world-settings.default.entity-activation-range.monsters"));
        assertTrue(has(r, Kind.IMPORTED, "spigot.yml", "world-settings.nether.entity-activation-range.monsters"), "월드별 값은 furnace.yml 로");
    }

    /** 엔티티 손잡이(T-122): Paper 1.20.1 기본(2.5·3.0·48/48/48/32)은 Furnace 기본이라 안 옮기고, 바꾼 값만 옮긴다. */
    @Test
    void importsEntityHandles(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    merge-radius:
                      item: 4.0
                      exp: -1.0
                    max-entity-collisions: 4
                    entity-tracking-range:
                      players: 128
                      animals: 48
                      monsters: 48
                      misc: 32
                      display: 128
                      other: 96
                  nether:
                    entity-tracking-range:
                      players: 32
                """);
        Result r = run(dir, new Properties());
        assertEquals("4", r.toWrite().get("merge-radius.item"));
        assertEquals("-1", r.toWrite().get("merge-radius.exp"), "끈 값은 기본(3)과 달라 옮긴다");
        assertEquals("4", r.toWrite().get("collisions.max-entity-collisions"), "paper-world-defaults 가 없으면 옛 spigot.yml 키");
        assertEquals("128", r.toWrite().get("entity-tracking-range.players"));
        assertEquals("96", r.toWrite().get("entity-tracking-range.other"));
        assertFalse(r.toWrite().containsKey("entity-tracking-range.animals"), "Paper 기본과 같다");
        assertFalse(r.toWrite().containsKey("entity-tracking-range.misc"), "Paper 기본과 같다");
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "world-settings.default.entity-tracking-range.display"));
        assertTrue(has(r, Kind.IMPORTED, "spigot.yml", "world-settings.nether.entity-tracking-range.players"), "월드별 값은 furnace.yml 로");
    }

    @Test
    void paperWorldCollisionsWinAndZeroStaysZero(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    merge-radius:
                      item: 2.5
                      exp: 3.0
                    max-entity-collisions: 4
                """);
        write(dir, "config/paper-world-defaults.yml", """
                _version: 31
                collisions:
                  max-entity-collisions: -1
                  only-players-collide: false
                """);
        Result r = run(dir, new Properties());
        assertEquals("0", r.toWrite().get("collisions.max-entity-collisions"), "Paper 의 0 이하는 '밀지 않음' — Furnace -1(제한 없음)과 뜻이 달라 0 으로");
        assertFalse(r.toWrite().containsKey("merge-radius.item"));
        assertFalse(r.toWrite().containsKey("merge-radius.exp"));
        assertTrue(has(r, Kind.IGNORED, "spigot.yml", "world-settings.default.max-entity-collisions"));
        assertTrue(has(r, Kind.DEFAULT, "paper-world-defaults.yml", "collisions.only-players-collide"));
    }

    @Test
    void playerCrammingDamageImportsAndLegacyNegativeCollisionsIgnored(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    max-entity-collisions: -1
                """);
        write(dir, "config/paper-world-defaults.yml", """
                _version: 31
                collisions:
                  allow-player-cramming-damage: true
                """);
        Result r = run(dir, new Properties());
        assertEquals("true", r.toWrite().get("collisions.allow-player-cramming-damage"), "켜 둔 서버는 바닐라처럼 플레이어도 피해");
        assertFalse(r.toWrite().containsKey("collisions.max-entity-collisions"), "Paper 도 옛 키 음수는 무시하고 기본 8");
        assertTrue(has(r, Kind.IGNORED, "spigot.yml", "world-settings.default.max-entity-collisions"));

        Path d2 = dir.resolve("b");
        java.nio.file.Files.createDirectories(d2);
        write(d2, "config/paper-world-defaults.yml", """
                _version: 31
                collisions:
                  allow-player-cramming-damage: false
                """);
        Result r2 = run(d2, new Properties());
        assertFalse(r2.toWrite().containsKey("collisions.allow-player-cramming-damage"), "Furnace 기본(Paper false)과 같다");
        assertTrue(has(r2, Kind.DEFAULT, "paper-world-defaults.yml", "collisions.allow-player-cramming-damage"));
    }

    /** 기본값만 적힌 순수 Spigot 파일: 물 동물은 animals(32), 가스트·팬텀은 misc(16) 범위 — Furnace 기본(16·32)과 달라 옮긴다. 주민은 32 로 같아 옮기지 않는다(PR #326 검토 R8). */
    @Test
    void pureSpigotDefaultsMapPaperOnlyKinds(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    entity-activation-range:
                      animals: 32
                      monsters: 32
                      raiders: 48
                      misc: 16
                """);
        Result r = run(dir, new Properties());
        assertEquals("32", r.toWrite().get("entity-activation-range.water"));
        assertEquals("16", r.toWrite().get("entity-activation-range.flying-monsters"));
        assertFalse(r.toWrite().containsKey("entity-activation-range.villagers"), "Furnace 기본(32)과 같다");
        assertFalse(r.toWrite().containsKey("entity-activation-range.animals"));
    }

    /** Paper 가 만든 spigot.yml 은 기본값(villagers: 32)도 적어 둔다 — animals 만 바꾼 Paper 서버의 주민 범위는 32 로 남아야 한다(PR #326 검토 R1). */
    @Test
    void importedPaperSpigotYmlKeepsVillagerRange(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    entity-activation-range:
                      animals: 16
                      monsters: 24
                      water: 16
                      villagers: 32
                      flying-monsters: 32
                """);
        Result r = run(dir, new Properties());
        assertFalse(r.toWrite().containsKey("entity-activation-range.villagers"));
        assertFalse(r.toWrite().containsKey("entity-activation-range.water"));
        assertFalse(r.toWrite().containsKey("entity-activation-range.flying-monsters"));
        Properties furnace = new Properties();
        furnace.putAll(r.toWrite());
        EntityActivationSettings s = EntityActivationSettings.fromProperties(furnace, w -> {});
        assertEquals(16, s.animals());
        assertEquals(32, s.villagers());
    }

    /** T-219·T-222: bukkit.yml worlds.<기본 세 월드>.generator·biome-provider → world-generator.<차원>…, 다른 이름은 world-generator.name.<이름>…. */
    @Test
    void importsDefaultWorldGenerators(@TempDir Path dir) throws Exception {
        write(dir, "bukkit.yml", """
                worlds:
                  survival:
                    generator: Terra:default
                  survival_nether:
                    biome-provider: ' Biomes '
                  survival_the_end:
                    generator: ''
                  world:
                    generator: Other
                """);
        Result r = PaperConfigImport.analyze(PaperConfigImport.detect(dir), new Properties(), "survival");
        assertEquals("Terra:default", r.toWrite().get("world-generator.overworld"));
        assertEquals("Biomes", r.toWrite().get("world-biome-provider.the_nether"));
        assertFalse(r.toWrite().containsKey("world-generator.the_end"));
        assertTrue(has(r, Kind.IMPORTED, "bukkit.yml", "worlds.survival.generator"));
        assertTrue(has(r, Kind.IGNORED, "bukkit.yml", "worlds.survival_the_end.generator"));
        assertEquals("Other", r.toWrite().get("world-generator.name.world"), "level-name 이 survival 이면 world 는 추가 월드 이름(T-222)");
        assertTrue(has(r, Kind.IMPORTED, "bukkit.yml", "worlds.world.generator"));
    }

    /** T-222: 추가 월드 이름 — 점·빈칸·숫자 값·중첩 경로, 쓰기 때 키 이스케이프. */
    @Test
    void importsNamedWorldGenerators(@TempDir Path dir) throws Exception {
        write(dir, "bukkit.yml", """
                worlds:
                  Arena World:
                    generator: Terra:arena
                    biome-provider: 7
                  a:
                    b:
                      generator: Nested
                  "dotted.name":
                    generator: Dotted
                  empty:
                    generator: ''
                  other:
                    something: 1
                """);
        Result r = PaperConfigImport.analyze(PaperConfigImport.detect(dir), new Properties(), "survival");
        assertEquals("Terra:arena", r.toWrite().get("world-generator.name.Arena World"));
        assertEquals("7", r.toWrite().get("world-biome-provider.name.Arena World"), "Bukkit getString 처럼 숫자도 글자로");
        assertEquals("Nested", r.toWrite().get("world-generator.name.a.b"), "점이 든 이름은 중첩 칸으로 적혀도 같은 이름(MemorySection 경로)");
        assertEquals("Dotted", r.toWrite().get("world-generator.name.dotted.name"), "따옴표 친 점 든 키도 같은 이름");
        assertFalse(r.toWrite().containsKey("world-generator.name.empty"));
        assertTrue(has(r, Kind.IGNORED, "bukkit.yml", "worlds.empty.generator"));
        assertTrue(has(r, Kind.UNSUPPORTED, "bukkit.yml", "worlds.other.something"));
        // 쓴 파일을 다시 읽으면 같은 이름(키 이스케이프)
        Properties back = new Properties();
        back.load(new java.io.StringReader(PaperConfigImport.escapeKey("world-generator.name.Arena World") + "=x"));
        assertEquals("x", back.getProperty("world-generator.name.Arena World"));
        // 파일에 쓰고 서버 설정으로 다시 읽는다(한글 이름은 \\uXXXX 로 적혀야 읽힌다)
        write(dir, "bukkit.yml", "worlds:\n  '월드 1':\n    generator: Korean\n");
        Result k = PaperConfigImport.analyze(PaperConfigImport.detect(dir), new Properties(), "world");
        assertEquals("Korean", k.toWrite().get("world-generator.name.월드 1"));
        Path file = dir.resolve("furnace.properties");
        Files.writeString(file, PaperConfigImport.escapeKey("world-generator.name.월드 1") + "=" + PaperConfigImport.escapeValue("Korean") + "\n"
                + PaperConfigImport.escapeKey("world-generator.name.Arena World") + "=Terra\\:arena\n", StandardCharsets.ISO_8859_1);
        var settings = org.domi.furnace.server.world.WorldSettings.load(file);
        assertEquals("Korean", settings.generatorByName("월드 1"));
        assertEquals("Terra:arena", settings.generatorByName("Arena World"));
    }

    @Test
    void importsMessagesLimitsAndBlockUpdates(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", """
                messages:
                  whitelist: '&c화이트리스트'
                  server-full: The server is full!
                settings:
                  attribute:
                    maxHealth:
                      max: 100000.0
                  moved-too-quickly-multiplier: 20.0
                  moved-wrongly-threshold: 0.0625
                """);
        write(dir, "bukkit.yml", "settings:\n  allow-end: false\n  shutdown-message: \"Bye\\nnow\"\n");
        write(dir, "config/paper-global.yml", "block-updates:\n  disable-noteblock-updates: true\n  disable-tripwire-updates: false\n"
                + "unsupported-settings:\n  allow-piston-duplication: true\n");
        write(dir, "config/paper-world-defaults.yml", "entities:\n  behavior:\n    player-insomnia-start-ticks: 24000\n"
                + "fixes:\n  fix-curing-zombie-villager-discount-exploit: false\n");
        Result r = run(dir, new Properties());
        assertEquals("&c화이트리스트", r.toWrite().get("messages.whitelist"));
        assertEquals("100000", r.toWrite().get("attribute.max-health.max"));
        assertEquals("false", r.toWrite().get("allow-end"));
        assertEquals("Bye\\nnow", r.toWrite().get("shutdown-message"));
        assertEquals("true", r.toWrite().get("block-updates.disable-noteblock-updates"));
        assertFalse(r.toWrite().containsKey("messages.server-full"), "기본과 같은 값은 옮기지 않는다");
        assertFalse(r.toWrite().containsKey("block-updates.disable-tripwire-updates"));
        assertEquals("20", r.toWrite().get("moved-too-quickly-multiplier"));
        assertFalse(r.toWrite().containsKey("moved-wrongly-threshold"));
        assertEquals("true", r.toWrite().get("unsupported-settings.allow-piston-duplication"));
        assertEquals("24000", r.toWrite().get("entities.behavior.player-insomnia-start-ticks"));
        assertEquals("false", r.toWrite().get("fixes.fix-curing-zombie-villager-discount-exploit"));
    }

    @Test
    void gameValuesGoToFurnaceYml(@TempDir Path dir) throws Exception {
        write(dir, "bukkit.yml", """
                spawn-limits:
                  monsters: 40
                  animals: 10
                  ambient: 3
                ticks-per:
                  animal-spawns: 200
                  monster-spawns: -1
                """);
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    item-despawn-rate: 3000
                    arrow-despawn-rate: 600
                    hopper-amount: 1
                    thunder-chance: 5000
                    nerf-spawner-mobs: true
                    seed-village: 999
                    seed-igloo: 14357618
                    seed-stronghold: default
                    hunger:
                      combat-exhaustion: 0.0
                      swim-multiplier: 0.01
                    ticks-per:
                      hopper-transfer: 16
                    mob-spawn-range: 12
                    growth:
                      wheat-modifier: 200
                      sapling-modifier: 50
                      cactus-modifier: 100
                    entity-activation-range:
                      animals: 16
                  world_nether:
                    item-despawn-rate: 3000
                    mob-spawn-range: 4
                    merge-radius:
                      item: 4.0
                    entity-activation-range:
                      animals: 16
                      monsters: 48
                """);
        write(dir, "config/paper-world-defaults.yml", """
                entities:
                  spawning:
                    spawn-limits:
                      monster: 30
                      creature: -1
                    despawn-ranges:
                      monster: {hard: 96, soft: 32}
                    creative-arrow-despawn-rate: default
                    non-player-arrow-despawn-rate: 100
                    alt-item-despawn-rate:
                      enabled: true
                      items: {cobblestone: 300}
                  behavior:
                    disable-player-crits: true
                    piglins-guard-chests: true
                    pillager-patrols:
                      spawn-delay: {ticks: 6000}
                    zombie-villager-infection-chance: -1.0
                  mob-effects:
                    immune-to-wither-effect: {wither: false}
                fixes:
                  falling-block-height-nerf: 300
                  tnt-entity-height-nerf: disabled
                maps:
                  item-frame-cursor-limit: 128
                misc:
                  shield-blocking-delay: 0
                anticheat:
                  anti-xray:
                    enabled: true
                    engine-mode: 2
                    hidden-blocks: [diamond_ore]
                environment:
                  fire-tick-delay: 60
                  disable-thunder: false
                hopper:
                  disable-move-event: true
                  ignore-occluding-blocks: false
                """);
        write(dir, "furnace.yml", "hoppers:\n  transfer-ticks: 20\n");
        Result r = PaperConfigImport.analyzeAndApply(dir, dir.resolve("furnace.properties"), dir.resolve("report.md"));

        var s = GameSettings.load(dir.resolve("furnace.yml"), new Properties(), x -> {}, w -> fail(w));
        GameValues world = s.holder("world").get(), nether = s.holder("world_nether").get();
        int monster = MobCategory.MONSTER.ordinal(), creature = MobCategory.CREATURE.ordinal(), ambient = MobCategory.AMBIENT.ordinal();
        assertEquals(300, world.i(GameKeys.FALLING_BLOCK_HEIGHT));
        assertEquals(2048, world.i(GameKeys.TNT_HEIGHT));
        assertEquals(128, world.i(GameKeys.MAP_FRAME_CURSOR_LIMIT));
        assertEquals(0, world.i(GameKeys.SHIELD_BLOCKING_DELAY));
        assertTrue(world.bool(GameKeys.ANTI_XRAY_ENABLED));
        assertEquals(2, world.i(GameKeys.ANTI_XRAY_ENGINE_MODE));
        assertEquals(30, world.i(GameKeys.SPAWN_LIMIT, monster), "Paper 월드 값이 bukkit.yml 보다 먼저다");
        assertEquals(3, world.i(GameKeys.SPAWN_LIMIT, ambient));
        assertEquals(200, world.i(GameKeys.SPAWN_INTERVAL, creature));
        assertEquals(1, world.i(GameKeys.SPAWN_INTERVAL, monster));
        int stone = ItemContext.id("minecraft:item", "minecraft:stone"), cobble = ItemContext.id("minecraft:item", "minecraft:cobblestone");
        assertEquals(3000, world.i(GameKeys.ITEM_DESPAWN, stone));
        assertEquals(300, nether.i(GameKeys.ITEM_DESPAWN, cobble));
        assertEquals(600, world.i(GameKeys.ARROW_DESPAWN));
        assertEquals(100, world.i(GameKeys.MOB_ARROW_DESPAWN));
        assertEquals(20, world.i(GameKeys.HOPPER_TRANSFER), "furnace.yml 에 이미 정한 값은 그대로");
        assertFalse(world.bool(GameKeys.HOPPER_MOVE_EVENT));
        assertEquals(8, world.i(GameKeys.SPAWN_RANGE), "12 는 8 로 줄이면 바닐라와 같다");
        assertEquals(4, nether.i(GameKeys.SPAWN_RANGE));
        assertTrue(has(r, Kind.KEPT, "spigot.yml", "world-settings.default.ticks-per.hopper-transfer"));
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "world-settings.world_nether.item-despawn-rate"), "default 칸과 같은 월드 값");
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "world-settings.world_nether.entity-activation-range.animals"));
        assertTrue(has(r, Kind.IMPORTED, "spigot.yml", "world-settings.world_nether.entity-activation-range.monsters"));
        assertTrue(has(r, Kind.IMPORTED, "spigot.yml", "world-settings.world_nether.merge-radius.item"));
        assertEquals(0.0, world.d(GameKeys.COMBAT_EXHAUSTION));
        assertEquals(0.01, world.d(GameKeys.SWIM_EXHAUSTION));
        assertEquals(5000, nether.i(GameKeys.THUNDER_CHANCE));
        assertEquals(60, world.i(GameKeys.FIRE_TICK_DELAY));
        assertTrue(world.bool(GameKeys.NERF_SPAWNER_MOBS));
        assertTrue(world.bool(GameKeys.NO_CRITS));
        assertTrue(world.bool(GameKeys.PIGLINS_GUARD_CHESTS));
        assertFalse(world.bool(GameKeys.WITHER_WITHER_IMMUNE));
        assertEquals(6000, world.i(GameKeys.PATROL_DELAY));
        assertEquals(999, nether.i(GameKeys.SEED_VILLAGE));
        assertEquals(-1, world.i(GameKeys.SEED_IGLOO), "Spigot 기본 시드는 적지 않는다");
        String yml = Files.readString(dir.resolve("furnace.yml"));
        assertTrue(yml.contains("minecraft:wheat") || yml.contains("wheat"), yml);
        assertTrue(of(r, Kind.IGNORED).stream().noneMatch(e -> e.target().startsWith("furnace.yml")), () -> of(r, Kind.IGNORED).toString());
    }

    @Test
    void paperServerWideExtrasGoToProperties(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", """
                messages:
                  no-permission: "<red>권한이 <bold>없다</bold>"
                  use-display-name-in-quit-message: false
                  kick:
                    connection-throttle: Connection throttled! Please wait before reconnecting.
                    flying-player: "<hover:show_text:x>fly"
                commands:
                  time-command-affects-all-worlds: true
                  suggest-player-names-when-null-tab-completions: true
                misc:
                  compression-level: default
                  use-alternative-luck-formula: true
                player-auto-save: {rate: 6000, max-per-tick: -1}
                console: {has-all-permissions: true}
                """);
        write(dir, "spigot.yml", """
                settings:
                  netty-threads: 4
                  user-cache-size: 200
                  save-user-cache-on-stop-only: true
                stats:
                  forced-stats: {"minecraft:jump": 3, "minecraft:damage_dealt": 0}
                commands: {tab-complete: -1, send-namespaced: false}
                advancements:
                  disabled: ["minecraft:story/root", "custom"]
                """);
        write(dir, "bukkit.yml", """
                settings: {warn-on-overload: false, query-plugins: true, minimum-api: "1.16"}
                """);
        Result r = run(dir, new Properties());
        var w = r.toWrite();
        assertEquals("&c권한이 &l없다&r", w.get("messages.no-permission"));
        assertEquals("false", w.get("messages.use-display-name-in-quit-message"));
        assertEquals("true", w.get("commands.time-command-affects-all-worlds"));
        assertEquals("true", w.get("misc.use-alternative-luck-formula"));
        assertEquals("6000", w.get("player-auto-save.rate"));
        assertEquals("true", w.get("console.has-all-permissions"));
        assertEquals("200", w.get("user-cache-size"));
        assertEquals("true", w.get("save-user-cache-on-stop-only"));
        assertEquals("minecraft:jump=3,minecraft:damage_dealt=0", w.get("stats.forced-stats"));
        assertEquals("false", w.get("warn-on-overload"));
        assertEquals("1.16", w.get("minimum-api"));
        assertEquals("false", w.get("commands.tab-complete"));
        assertEquals("false", w.get("commands.send-namespaced"));
        assertEquals("minecraft:story/root,custom", w.get("advancements.disabled"));
        for (String kept : new String[] {"messages.kick.connection-throttle", "misc.compression-level", "netty-threads",
                "commands.suggest-player-names-when-null-tab-completions", "query.plugins"}) {
            assertFalse(w.containsKey(kept), kept);
        }
        assertTrue(has(r, Kind.MANUAL, "paper-global.yml", "messages.kick.flying-player"));
    }

    @Test
    void paperPacketOverridesGoToProperties(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", """
                packet-limiter:
                  all-packets: {action: KICK, interval: 7.0, max-packet-rate: 500.0}
                  overrides:
                    ServerboundPlaceRecipePacket: {action: DROP, interval: 4.0, max-packet-rate: 5.0}
                    ServerboundCommandSuggestionPacket: {action: DROP, interval: 2.0, max-packet-rate: 10.0}
                    ServerboundChatCommandPacket: {action: KICK, interval: 1.0, max-packet-rate: 3.5}
                """);
        Result r = run(dir, new Properties());
        assertEquals("ServerboundCommandSuggestionPacket=10/2/drop,ServerboundChatCommandPacket=3.5/1/kick",
                r.toWrite().get("limits.packet-overrides"));
        assertTrue(of(r, Kind.MANUAL).isEmpty(), () -> of(r, Kind.MANUAL).toString());
    }

    @Test
    void paperFeatureSeedsGoToFurnaceYml(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-world-defaults.yml", """
                feature-seeds:
                  generate-random-seeds-for-all-features: false
                  features:
                    minecraft:ore_diamond: 12345
                    ore_iron: -7
                """);
        PaperConfigImport.analyzeAndApply(dir, dir.resolve("furnace.properties"), dir.resolve("report.md"));
        var s = GameSettings.load(dir.resolve("furnace.yml"), new Properties(), x -> {}, w -> fail(w));
        assertEquals("minecraft:ore_diamond=12345,ore_iron=-7", s.holder("world").get().text(GameKeys.FEATURE_SEEDS));
    }

    @Test
    void paperLootablesSpawnAndObfuscationAreImported(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-world-defaults.yml", """
                lootables: {auto-replenish: true, max-refills: 3, refresh-min: 1h, refresh-max: 2d, restrict-player-reloot: true}
                spawn: {keep-spawn-loaded: false, allow-using-signs-inside-spawn-protection: true}
                anticheat:
                  obfuscation:
                    items: {hide-durability: true, hide-itemmeta: false}
                """);
        write(dir, "config/paper-global.yml", """
                packet-limiter: {kick-message: "<red>slow down"}
                """);
        Result r = PaperConfigImport.analyzeAndApply(dir, dir.resolve("furnace.properties"), dir.resolve("report.md"));
        var w = r.toWrite();
        assertEquals("true", w.get("lootables.auto-replenish"));
        assertEquals("3", w.get("lootables.max-refills"));
        assertEquals("1h", w.get("lootables.refresh-min"));
        assertFalse(w.containsKey("lootables.refresh-max"));
        assertEquals("&cslow down", w.get("messages.kick.too-many-packets"));
        var s = GameSettings.load(dir.resolve("furnace.yml"), new Properties(), x -> {}, x -> fail(x));
        GameValues world = s.holder("world").get();
        assertFalse(world.bool(GameKeys.KEEP_SPAWN_LOADED));
        assertTrue(world.bool(GameKeys.SPAWN_PROTECTION_SIGNS));
        assertTrue(world.bool(GameKeys.OBFUSCATE_DURABILITY));
        assertFalse(world.bool(GameKeys.OBFUSCATE_META));
    }

    @Test
    void paperMobAndSpawnBehavioursGoToFurnaceYml(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-world-defaults.yml", """
                entities:
                  behavior:
                    should-remove-dragon: false
                    experience-merge-max-value: -1
                    mobs-can-always-pick-up-loot: {zombies: true, skeletons: false}
                    phantoms-spawn-attempt-min-seconds: 30
                    phantoms-spawn-attempt-max-seconds: 119
                    door-breaking-difficulty:
                      husk: [HARD]
                      zombie: [NORMAL, HARD]
                      vindicator: []
                  sniffer: {hatch-time: default, boosted-hatch-time: 6000}
                  spawning:
                    count-all-mobs-for-spawning: false
                    slime-spawn-height:
                      slime-chunk: {maximum: 40.0}
                      surface-biome: {minimum: 40.0, maximum: 70.0}
                    skeleton-horse-thunder-spawn-chance: default
                    wandering-trader: {spawn-chance-min: 40}
                  armor-stands: {tick: false, do-collision-entity-lookups: true}
                chunks:
                  prevent-moving-into-unloaded-chunks: true
                """);
        write(dir, "spigot.yml", """
                world-settings:
                  default:
                    max-tnt-per-tick: 100
                    wither-spawn-sound-radius: 64
                    hanging-tick-frequency: 100
                    growth: {glowberry-modifier: 200}
                """);
        Result r = PaperConfigImport.analyzeAndApply(dir, dir.resolve("furnace.properties"), dir.resolve("report.md"));

        var s = GameSettings.load(dir.resolve("furnace.yml"), new Properties(), x -> {}, w -> fail(w));
        GameValues world = s.holder("world").get();
        int zombie = EntityType.registryId("minecraft:zombie"), vindicator = EntityType.registryId("minecraft:vindicator");
        assertFalse(world.bool(GameKeys.SHOULD_REMOVE_DRAGON));
        assertTrue(world.bool(GameKeys.ZOMBIES_ALWAYS_LOOT));
        assertFalse(world.bool(GameKeys.SKELETONS_ALWAYS_LOOT));
        assertEquals(30, world.i(GameKeys.PHANTOM_ATTEMPT_MIN));
        assertEquals("normal", world.text(GameKeys.DOOR_BREAKING, zombie));
        assertEquals("never", world.text(GameKeys.DOOR_BREAKING, vindicator));
        assertEquals("default", world.text(GameKeys.DOOR_BREAKING, EntityType.registryId("minecraft:husk")));
        assertEquals(24000, world.i(GameKeys.SNIFFER_HATCH));
        assertEquals(6000, world.i(GameKeys.SNIFFER_BOOSTED_HATCH));
        assertFalse(world.bool(GameKeys.COUNT_ALL_MOBS));
        assertEquals(40, world.i(GameKeys.SLIME_SWAMP_MIN_Y));
        assertEquals(40, world.i(GameKeys.TRADER_CHANCE_MIN));
        assertFalse(world.bool(GameKeys.ARMOR_STAND_TICK));
        assertTrue(world.bool(GameKeys.NO_UNLOADED_MOVE));
        assertEquals(-1, world.i(GameKeys.MAX_TNT_PER_TICK), "Spigot 기본 100 은 옮기지 않는다");
        assertEquals(64, world.i(GameKeys.WITHER_SOUND_RADIUS));
        assertEquals(200, world.i(GameKeys.GLOW_BERRY_PERCENT));
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "world-settings.default.max-tnt-per-tick"));
    }

    @Test
    void paperWorldTimersAndEnvironmentGoToFurnaceYml(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-world-defaults.yml", """
                max-growth-height:
                  cactus: 5
                  reeds: 3
                  bamboo: {max: 20, min: 11}
                entities:
                  spawning:
                    monster-spawn-max-light-level: 99
                tick-rates:
                  mob-spawner: -1
                  container-update: 1
                  grass-spread: 4
                  sensor:
                    villager: {secondarypoisensor: 80}
                  behavior:
                    villager: {validatenearbypoi: -1}
                fishing-time-range: {minimum: 50, maximum: 600}
                chunks:
                  entity-per-chunk-save-limit: {arrow: 16, snowball: -1}
                environment:
                  portal-search-radius: 300
                  portal-create-radius: 16
                  portal-search-vanilla-dimension-scaling: false
                  frosted-ice:
                    enabled: false
                    delay: {min: 20, max: 80}
                  treasure-maps:
                    enabled: true
                    find-already-discovered: {loot-tables: false, villager-trade: true}
                  water-over-lava-flow-speed: 5
                  disable-explosion-knockback: true
                  nether-ceiling-void-damage-height: disabled
                  generate-flat-bedrock: true
                """);
        Result r = PaperConfigImport.analyzeAndApply(dir, dir.resolve("furnace.properties"), dir.resolve("report.md"));

        var s = GameSettings.load(dir.resolve("furnace.yml"), new Properties(), x -> {}, w -> fail(w));
        GameValues world = s.holder("world").get();
        assertEquals(5, world.i(GameKeys.CACTUS_HEIGHT));
        assertEquals(20, world.i(GameKeys.BAMBOO_MAX_HEIGHT));
        assertTrue(has(r, Kind.DEFAULT, "paper-world-defaults.yml", "max-growth-height.reeds"));
        int zombie = EntityType.registryId("minecraft:zombie"), arrow = EntityType.registryId("minecraft:arrow");
        int player = EntityType.registryId("minecraft:player");
        assertEquals(15, world.i(GameKeys.MONSTER_BLOCK_LIGHT, zombie), "15 를 넘는 밝기는 15");
        assertEquals(0, world.i(GameKeys.SPAWNER_TICKS), "Paper 의 -1(멈춤)은 0");
        assertEquals(25.0, world.d(GameKeys.CHANGE_SPEED, TypeScope.CHANGING.idOf("minecraft:grass_block")));
        assertEquals(80, world.i(GameKeys.VILLAGER_WORK_BLOCKS));
        assertTrue(has(r, Kind.DEFAULT, "paper-world-defaults.yml", "tick-rates.behavior.villager.validatenearbypoi"));
        assertEquals(50, world.i(GameKeys.FISHING_MIN_WAIT));
        assertEquals(16, world.i(GameKeys.ENTITY_SAVE_LIMIT, arrow));
        assertEquals(-1, world.i(GameKeys.ENTITY_SAVE_LIMIT, zombie));
        assertEquals(128, world.i(GameKeys.PORTAL_SEARCH));
        assertFalse(world.bool(GameKeys.PORTAL_SCALE));
        assertFalse(world.bool(GameKeys.FROSTED_ICE_MELTS));
        assertEquals(80, world.i(GameKeys.FROSTED_ICE_MAX));
        assertEquals("skip", world.text(GameKeys.TREASURE_LOOT_FOUND));
        assertTrue(world.bool(GameKeys.TREASURE_TRADE_FOUND));
        assertEquals(-1, world.i(GameKeys.WATER_BY_LAVA_TICKS), "Paper 기본 5 는 적지 않는다");
        assertEquals(0.0, world.d(GameKeys.EXPLOSION_KNOCKBACK, player));
        assertEquals(100.0, world.d(GameKeys.EXPLOSION_KNOCKBACK, zombie));
        assertEquals(-1, world.i(GameKeys.NETHER_ROOF_DAMAGE));
        assertTrue(world.bool(GameKeys.FLAT_BEDROCK));
        assertTrue(of(r, Kind.IGNORED).isEmpty(), () -> of(r, Kind.IGNORED).toString());
        assertTrue(of(r, Kind.UNSUPPORTED).isEmpty(), () -> of(r, Kind.UNSUPPORTED).toString());
    }

    @Test
    void levelNameComesFromServerProperties(@TempDir Path dir) throws Exception {
        assertEquals("world", PaperConfigImport.levelName(dir));
        write(dir, "server.properties", "level-name=survival\n");
        assertEquals("survival", PaperConfigImport.levelName(dir));
    }

    @Test
    void reportsManualUnsupportedAndUnknown(@TempDir Path dir) throws Exception {
        all(dir);
        Result r = run(dir, new Properties());

        // 직접 확인: 비슷한 기능이 있다
        assertTrue(has(r, Kind.MANUAL, "spigot.yml", "settings.timeout-time"));
        assertTrue(r.entries().stream().anyMatch(e -> e.key().equals("settings.timeout-time") && e.target().contains("max-tick-time=90000")));
        assertTrue(has(r, Kind.MANUAL, "paper-global.yml", "logging.log-player-ip-addresses"));
        assertTrue(r.entries().stream().anyMatch(e -> e.key().equals("chunk-loading-basic.player-max-chunk-send-rate") && e.target().equals("chunks-per-tick=3")));
        assertTrue(r.entries().stream().anyMatch(e -> e.kind() == Kind.IMPORTED && e.key().equals("world-settings.default.view-distance") && e.target().equals("view-distance.default=6")));
        assertTrue(has(r, Kind.MANUAL, "paper-global.yml", "proxies.bungee-cord.online-mode"));
        assertTrue(has(r, Kind.DEFAULT, "paper-global.yml", "packet-limiter.kick-message"), "Paper 기본 문구는 옮기지 않는다");
        // 대응 없음
        assertTrue(has(r, Kind.DEFAULT, "bukkit.yml", "spawn-limits.monsters"), "바닐라와 같은 상한은 적지 않는다");
        assertTrue(has(r, Kind.UNSUPPORTED, "spigot.yml", "messages.restart"));
        assertFalse(r.toWrite().containsKey("unsupported-settings.allow-piston-duplication"), "기본과 같은 값은 옮기지 않는다");
        assertTrue(has(r, Kind.UNSUPPORTED, "paper-world-defaults.yml", "anti-xray.enabled"));
        // 버전 표지는 무시
        assertTrue(has(r, Kind.IGNORED, "spigot.yml", "config-version"));
        assertTrue(has(r, Kind.IGNORED, "paper-global.yml", "_version"));
        // 어디에도 없는 키는 모르는 키로 묶는다
        assertTrue(has(r, Kind.UNKNOWN, "paper-global.yml", "some-future-feature.*"));
    }

    @Test
    void velocityBeatsBungeeAndSecretIsMasked(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", "settings:\n  bungeecord: true\n");
        write(dir, "config/paper-global.yml", """
                proxies:
                  velocity:
                    enabled: true
                    online-mode: true
                    secret: 's3cr3t=value: #x'
                """);
        Result r = run(dir, new Properties());
        assertEquals("s3cr3t=value: #x", r.toWrite().get("velocity-secret"));
        assertFalse(r.toWrite().containsKey("bungeecord"), "Velocity 와 BungeeCord 는 함께 켤 수 없다");
        assertTrue(has(r, Kind.MANUAL, "spigot.yml", "settings.bungeecord"));
        String report = PaperConfigImport.render(r, List.of());
        assertFalse(report.contains("s3cr3t"), "비밀키는 보고서에 적지 않는다");
        assertTrue(report.contains("velocity-secret=****"));
    }

    @Test
    void doesNotAddVelocityOnTopOfExistingBungeecord(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", "proxies:\n  velocity:\n    enabled: true\n    secret: abc\n");
        Properties existing = new Properties();
        existing.setProperty("bungeecord", "true");
        Result r = run(dir, existing);
        assertTrue(r.toWrite().isEmpty(), "함께 켜면 ConfigLoader 가 기동을 거부한다");
        assertTrue(has(r, Kind.MANUAL, "paper-global.yml", "proxies.velocity.secret"));
        // 실제로 쓰고 읽어 본다: 기동 가능한 상태가 유지된다
        Path props = dir.resolve("furnace.properties");
        Files.writeString(props, "bungeecord=true\n");
        PaperConfigImport.analyzeAndApply(dir, props, dir.resolve(PaperConfigImport.REPORT_FILE));
        assertTrue(ConfigLoader.load(props).bungeecord());
    }

    @Test
    void velocityKeptEvenWhenItsKeyExistsBlankStillBlocksBungeecord(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", "settings:\n  bungeecord: true\n");
        write(dir, "config/paper-global.yml", "proxies:\n  velocity:\n    enabled: true\n    secret: abc\n");
        Properties existing = new Properties();
        existing.setProperty("velocity-secret", "");
        Result r = run(dir, existing);
        assertFalse(r.toWrite().containsKey("bungeecord"), "Paper 가 Velocity 를 켰다면 BungeeCord 를 켜지 않는다");
    }

    @Test
    void parseErrorDoesNotLeakTheOffendingLine(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", "proxies:\n  velocity:\n    secret: TOPSECRETVALUE\n  bad: [unclosed\n");
        Result r = run(dir, new Properties());
        assertTrue(r.filesFailed().containsKey("paper-global.yml"));
        assertFalse(r.filesFailed().get("paper-global.yml").contains("TOPSECRET"));
    }

    @Test
    void appendKeepsExistingFileInPlace(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", "chunk-system:\n  io-threads: 6\n");
        Path real = dir.resolve("real.properties");
        Files.writeString(real, "a=1\n");
        Path link = dir.resolve("furnace.properties");
        Files.createSymbolicLink(link, real);
        PaperConfigImport.analyzeAndApply(dir, link, dir.resolve(PaperConfigImport.REPORT_FILE));
        assertTrue(Files.isSymbolicLink(link), "심볼릭 링크를 일반 파일로 바꾸지 않는다");
        assertTrue(Files.readString(real).contains("io-threads=6"));
    }

    @Test
    void defaultsAreNotManualNoise(@TempDir Path dir) throws Exception {
        write(dir, "spigot.yml", "settings:\n  timeout-time: 60\n");
        write(dir, "config/paper-global.yml", "proxies:\n  bungee-cord:\n    online-mode: true\nchunk-loading-basic:\n  player-max-chunk-send-rate: 75.0\n");
        Result r = run(dir, new Properties());
        assertTrue(of(r, Kind.MANUAL).isEmpty(), of(r, Kind.MANUAL).toString());
        assertTrue(has(r, Kind.DEFAULT, "spigot.yml", "settings.timeout-time"));
        assertTrue(has(r, Kind.IGNORED, "paper-global.yml", "proxies.bungee-cord.online-mode"), "프록시를 안 쓰면 안내하지 않는다");
    }

    @Test
    void velocityEnabledWithEmptySecretIsManual(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", "proxies:\n  velocity:\n    enabled: true\n    secret: ''\n");
        Result r = run(dir, new Properties());
        assertTrue(r.toWrite().isEmpty());
        assertTrue(has(r, Kind.MANUAL, "paper-global.yml", "proxies.velocity.secret"));
    }

    @Test
    void existingFurnaceKeysAreKept(@TempDir Path dir) throws Exception {
        all(dir);
        Properties existing = new Properties();
        existing.setProperty("io-threads", "2");
        existing.setProperty("velocity-secret", "already");
        Result r = run(dir, existing);
        assertFalse(r.toWrite().containsKey("io-threads"));
        assertTrue(has(r, Kind.KEPT, "paper-global.yml", "chunk-system.io-threads"));
        // furnace.properties 에 Velocity 비밀키가 이미 있으면 BungeeCord 는 옮기지 않는다(함께 켜면 기동 실패)
        assertFalse(r.toWrite().containsKey("bungeecord"));
    }

    @Test
    void writesFurnacePropertiesThatTheLoadersAccept(@TempDir Path dir) throws Exception {
        all(dir);
        Path props = dir.resolve("furnace.properties");
        String original = "# 내 설정\nview-distance=8\nplugins.fail-fast=true";   // 줄바꿈 없이 끝난다
        Files.writeString(props, original, StandardCharsets.UTF_8);

        Result r = PaperConfigImport.analyzeAndApply(dir, props, dir.resolve(PaperConfigImport.REPORT_FILE));
        assertNotNull(r);

        String text = Files.readString(props, StandardCharsets.UTF_8);
        assertTrue(text.startsWith(original + "\n"), "원래 내용은 그대로 두고 뒤에 덧붙인다");
        assertTrue(text.contains("# --- Imported from Paper/Spigot settings"));
        assertTrue(Files.isRegularFile(dir.resolve(PaperConfigImport.REPORT_FILE)));

        // 두 로더가 에러 없이 읽고 값이 들어간다
        Config cfg = ConfigLoader.load(props);
        assertTrue(cfg.bungeecord());
        assertEquals(6, cfg.ioThreads());
        assertEquals(12000, cfg.autosaveTicks());
        assertEquals(600, cfg.chunkEvictionGraceTicks());
        assertEquals(8, cfg.viewDistance(), "원래 있던 키는 그대로");
        ConnectionLimits limits = ConnectionLimits.load(props, s -> { });
        assertEquals(4000, limits.displayNameLength());
        assertEquals(0, limits.loreLineLength());
        assertTrue(limits.proxyProtocol());
    }

    @Test
    void escapesValuesSoPropertiesReadThemBack(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", """
                proxies:
                  velocity:
                    enabled: true
                    secret: ' a=b:c#d!e\\f 한글 '
                """);
        Path props = dir.resolve("furnace.properties");
        PaperConfigImport.analyzeAndApply(dir, props, dir.resolve(PaperConfigImport.REPORT_FILE));
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(props)) {
            p.load(in);
        }
        assertEquals("a=b:c#d!e\\f 한글", p.getProperty("velocity-secret"), "YAML 값은 앞뒤 공백을 자른 문자열이다");
    }

    @Test
    void doesNothingWithoutPaperFiles(@TempDir Path dir) throws Exception {
        Path props = dir.resolve("furnace.properties");
        assertNull(PaperConfigImport.analyzeAndApply(dir, props, dir.resolve(PaperConfigImport.REPORT_FILE)));
        assertFalse(Files.exists(props));
        assertFalse(Files.exists(dir.resolve(PaperConfigImport.REPORT_FILE)));
    }

    @Test
    void runsOnlyOnceAndForceRunsAgain(@TempDir Path dir) throws Exception {
        write(dir, "config/paper-global.yml", "chunk-system:\n  io-threads: 6\n");
        Path props = dir.resolve("furnace.properties");
        Path report = dir.resolve(PaperConfigImport.REPORT_FILE);
        PaperConfigImport.runIfNeeded(dir, props);
        assertTrue(Files.readString(props).contains("io-threads=6"));
        // 사용자가 값을 바꾼 뒤 다시 켜도 덮어쓰지 않는다(보고서가 있으니 건너뜀)
        Files.writeString(props, "io-threads=3\n");
        PaperConfigImport.runIfNeeded(dir, props);
        assertEquals("io-threads=3\n", Files.readString(props));
        // 보고서를 지우면 다시 하지만 이미 있는 키는 건드리지 않는다
        Files.delete(report);
        PaperConfigImport.runIfNeeded(dir, props);
        assertEquals("io-threads=3\n", Files.readString(props));
        assertTrue(Files.readString(report).contains("furnace.properties already has"));
        // off
        Files.delete(report);
        System.setProperty(PaperConfigImport.MODE_PROPERTY, "off");
        try {
            PaperConfigImport.runIfNeeded(dir, props);
            assertFalse(Files.exists(report));
            System.setProperty(PaperConfigImport.MODE_PROPERTY, "force");
            PaperConfigImport.runIfNeeded(dir, props);
            assertTrue(Files.exists(report));
            Files.writeString(report, "OLD");
            PaperConfigImport.runIfNeeded(dir, props);   // force 는 보고서가 있어도 다시 한다
            assertTrue(Files.readString(report).startsWith("Furnace - Paper/Spigot"), "보고서를 다시 썼다");
        } finally {
            System.clearProperty(PaperConfigImport.MODE_PROPERTY);
        }
    }

    @Test
    void brokenYamlIsReportedNotThrown(@TempDir Path dir) throws Exception {
        write(dir, "bukkit.yml", "settings:\n\t bad: [unclosed\n");
        write(dir, "spigot.yml", "settings:\n  bungeecord: true\n");
        Path props = dir.resolve("furnace.properties");
        PaperConfigImport.runIfNeeded(dir, props);   // 던지지 않는다
        assertTrue(Files.readString(props).contains("bungeecord=true"), "읽은 파일은 계속 처리한다");
        String report = Files.readString(dir.resolve(PaperConfigImport.REPORT_FILE));
        assertTrue(report.contains("Files that could not be read: bukkit.yml"));
    }

    @Test
    void legacyPaperYmlIsNoted(@TempDir Path dir) throws Exception {
        write(dir, "paper.yml", "settings:\n  velocity-support:\n    enabled: true\n");
        Path props = dir.resolve("furnace.properties");
        PaperConfigImport.runIfNeeded(dir, props);
        assertFalse(Files.exists(props));
        assertTrue(Files.readString(dir.resolve(PaperConfigImport.REPORT_FILE)).contains("before 1.19"));
    }

    @Test
    void parsesDurations() {
        assertEquals(200L, PaperConfigImport.durationTicks("10s"));
        assertEquals(2400L, PaperConfigImport.durationTicks("2m"));
        assertEquals(72000L, PaperConfigImport.durationTicks("1h"));
        assertNull(PaperConfigImport.durationTicks("1m 30s"), "복합 표기는 Paper 가 다르게 읽는다 — 읽지 않는다");
        assertNull(PaperConfigImport.durationTicks("500ms"), "밀리초 표기도 읽지 않는다");
        assertNull(PaperConfigImport.durationTicks("99999999999999999999999s"), "너무 큰 수도 던지지 않고 null");
        assertEquals(20L, PaperConfigImport.durationTicks("1"), "숫자만 있으면 초");
        assertNull(PaperConfigImport.durationTicks("soon"));
        assertNull(PaperConfigImport.durationTicks("10 parsecs"));
        assertNull(PaperConfigImport.durationTicks(""));
    }
}
