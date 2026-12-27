// 서버 다시 읽기를 조각으로 나눈 것 — /reload 와 Bukkit Server.reload() 가 쓴다.
//   config     server.properties 를 다시 읽어 바로 적용되는 키는 적용하고, 다시 시작해야 하는 키는 알린다. furnace.properties 는 바뀐 키를 알린다
//              (plugins.log-level.* 만 바로 적용 — 나머지는 기동 때 구조를 만드는 값이라 다시 시작해야 한다).
//              furnace.yml(게임 설정)은 다시 켜야 하는 키만 빼고 모두 바로 적용한다. 틀린 값은 이유를 알리고 옛 값을 지킨다.
//   datapacks  바닐라 /reload 와 같다(데이터 팩 다시 찾기 + 읽기).
//   plugins    PluginManager.reloadAll — 모두 끄고 plugins/ 를 다시 훑어 켠다.
//   all        Paper CraftServer.reload 순서: 설정 → 데이터 팩 → 플러그인 → ServerLoadEvent(다시 읽기).
package org.domi.furnace.server;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import org.domi.furnace.server.config.ConfigDump;
import org.domi.furnace.server.config.FurnaceProps;
import org.domi.furnace.server.config.ServerProperties;

public final class ServerReload {

    private ServerReload() {}

    /**
     * 다시 읽으면 바로 적용되는 server.properties 키: 쓰는 곳이 매번 {@code settings().get()} 으로 읽거나(pvp 등) {@link #config} 가 옮긴다(motd·difficulty).
     * 나머지(포트·시야 거리·월드 이름·white-list 등)는 기동 때 한 번 읽어 구조를 만들므로 다시 시작해야 적용된다.
     */
    static final Set<String> LIVE_SERVER_KEYS = Set.of("motd", "difficulty", "pvp", "allow-flight", "spawn-monsters", "spawn-animals",
            "spawn-npcs", "spawn-protection", "op-permission-level", "function-permission-level", "force-gamemode", "enable-command-block",
            "broadcast-rcon-to-ops", "player-idle-timeout", "enforce-whitelist", "entity-broadcast-range-percentage", "max-chained-neighbor-updates");

    /** 설정 다시 읽기 결과: 바로 적용한 키, 다시 시작해야 적용되는 키(파일 이름:키), 틀려서 옛 값을 지킨 것·경고. */
    public record ConfigResult(List<String> applied, List<String> needRestart, List<String> problems) {}

    /** /reload config — 전역 스레드에서 부른다. */
    public static ConfigResult config(ServerCore core, Path furnaceProps) {
        List<String> applied = new ArrayList<>();
        List<String> restart = new ArrayList<>();
        ServerProperties before = core.settings().get();
        ServerProperties after = core.settings().reload();
        for (String key : changedKeys(before.cloneProperties(), after.cloneProperties())) {
            if (LIVE_SERVER_KEYS.contains(key)) applied.add("server.properties:" + key);
            else restart.add("server.properties:" + key);
        }
        if (!Objects.equals(before.motd, after.motd)) {
            try {
                core.motdRaw(after.motd);
            } catch (IllegalStateException notUpYet) {
                // 네트워크 전이면 MOTD 는 server.properties 새 값을 그대로 읽는다
            }
        }
        core.pvpSetting(null);
        core.allowFlight(null);   // Paper reload: 플러그인이 바꾼 값도 파일 값으로 되돌아간다
        if (before.difficulty != after.difficulty) core.setDifficulty(after.difficulty, true);
        // Paper reload: 밴 목록 두 개를 파일에서 다시 읽는다
        core.lists().reloadBans();
        ConfigDump.Snapshot start = ConfigDump.snapshot();
        if (start != null) {
            Properties now = FurnaceProps.read(furnaceProps);
            for (String key : changedKeys(start.effective(), now)) {
                if (key.startsWith("plugins.log-level.")) {
                    String plugin = key.substring("plugins.log-level.".length());
                    String v = now.getProperty(key, "INFO");
                    try {
                        if (core.plugins().plugins().plugin(plugin) != null) core.plugins().plugins().setLogLevel(plugin, java.util.logging.Level.parse(v.toUpperCase(java.util.Locale.ROOT)));
                        applied.add("furnace.properties:" + key);
                        continue;
                    } catch (IllegalArgumentException ignored) {
                        // 잘못된 수준 이름 — 기동 때처럼 알리기만 한다
                    }
                }
                restart.add("furnace.properties:" + key);
            }
        }
        var game = org.domi.furnace.server.config.game.GameSettings.current().reload();
        for (String slot : game.applied()) applied.add("furnace.yml:" + slot);
        for (String slot : game.needRestart()) restart.add("furnace.yml:" + slot);
        List<String> problems = new ArrayList<>(game.problems());
        problems.addAll(game.warnings());
        return new ConfigResult(applied, restart, problems);
    }

    /** 두 Properties 에서 값이 다르거나 한쪽에만 있는 키(이름 순). */
    static List<String> changedKeys(Properties a, Properties b) {
        Set<String> keys = new TreeSet<>(a.stringPropertyNames());
        keys.addAll(b.stringPropertyNames());
        List<String> out = new ArrayList<>();
        for (String k : keys) if (!Objects.equals(a.getProperty(k), b.getProperty(k))) out.add(k);
        return out;
    }

    /** /reload datapacks — 바닐라 ReloadCommand 와 같다. 끝나면 완료. cause 는 Paper 처럼 명령이면 COMMAND, 전체 다시 읽기(Bukkit reload)면 PLUGIN. */
    public static CompletableFuture<Void> dataPacks(ServerCore core, org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause cause) {
        var m = core.dataPacks();
        if (m == null) return CompletableFuture.completedFuture(null);
        return m.reload(m.discoverNewPacks(m.repository().selectedIds()), ForkJoinPool.commonPool(), cause);
    }

    /** /reload confirm·Server.reload() — 설정 → 데이터 팩 → 플러그인 → ServerLoadEvent(다시 읽기). 전역 스레드에서 부른다. */
    public static CompletableFuture<ConfigResult> all(ServerCore core, Path furnaceProps) {
        ConfigResult cfg = config(core, furnaceProps);
        return dataPacks(core, org.domi.furnace.api.event.server.DataPacksReloadedEvent.Cause.PLUGIN)
                .thenCompose(v -> core.plugins().plugins().reloadAll())
                .thenApply(names -> {
                    core.events().call(new org.domi.furnace.api.event.server.ServerLoadEvent(true));
                    return cfg;
                });
    }
}
