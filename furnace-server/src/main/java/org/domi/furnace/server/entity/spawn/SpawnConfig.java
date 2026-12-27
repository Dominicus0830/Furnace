// furnace.properties 의 자연 스폰 상한 키 점검 — 잘못된 값은 켤 때 막고, 위험한 값·모르는 종류는 경고한다.
//   spawn.limit.<종류>         월드 상한(청크 289 칸당 마릿수, 0 이면 그 종류는 새로 스폰되지 않는다)
//   spawn.player-limit.<종류>  플레이어별 상한(그 플레이어 128칸 안의 같은 종류 수가 이보다 적어야 스폰)
// <종류>: monster, creature, ambient, axolotls, underground_water_creature, water_creature, water_ambient.
// 값을 쓰는 곳은 여기가 아니라 게임 설정 키 mob-spawning.limit·player-limit 다(같은 키를 furnace.yml 이 월드별로 덮는다).
package org.domi.furnace.server.entity.spawn;

import org.domi.furnace.server.i18n.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

public final class SpawnConfig {

    /** 한 종류 상한의 범위(너무 큰 값은 틱 비용이 폭주한다). */
    public static final int MAX_CAP = 10_000;
    /** 바닐라의 이 배수를 넘으면 시작 로그에 경고한다. */
    public static final int WARN_FACTOR = 3;

    private SpawnConfig() {}

    /** 설정에 올 수 있는 종류 이름. MISC 는 자연 스폰이 없다. */
    public static boolean spawns(MobCategory c) { return c != MobCategory.MISC; }

    /** furnace.properties 에 있을 수 있는 키(설정 점검·오타 경고용). */
    public static Set<String> knownKeys() {
        List<String> keys = new ArrayList<>();
        for (MobCategory c : MobCategory.values()) {
            if (!spawns(c)) continue;
            keys.add("spawn.limit." + c.key());
            keys.add("spawn.player-limit." + c.key());
        }
        return Set.copyOf(keys);
    }

    /** 잘못된 값(숫자가 아님·범위 밖)은 IllegalArgumentException. 위험한 값·모르는 종류는 warn 으로 알린다. */
    public static void check(Properties props, Consumer<String> warn) {
        for (MobCategory c : MobCategory.values()) {
            if (!spawns(c)) continue;
            checkOne(props, "spawn.limit." + c.key(), c, warn);
            checkOne(props, "spawn.player-limit." + c.key(), c, warn);
        }
        for (String k : props.stringPropertyNames()) {
            if ((k.startsWith("spawn.limit.") || k.startsWith("spawn.player-limit.")) && !knownKeys().contains(k)) {
                warn.accept(Lang.t("cfg.spawn-unknown-key", k, "monster, creature, ambient, axolotls, underground_water_creature, water_creature, water_ambient"));
            }
        }
    }

    private static void checkOne(Properties props, String key, MobCategory c, Consumer<String> warn) {
        String v = props.getProperty(key);
        if (v == null) return;
        int n;
        try {
            n = Integer.parseInt(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v), e);
        }
        if (n < 0 || n > MAX_CAP) throw new IllegalArgumentException(Lang.t("cfg.out-of-range", key, n, 0, MAX_CAP));
        if (n == 0) warn.accept(Lang.t(key.contains("player") ? "cfg.spawn-zero-player" : "cfg.spawn-zero", key, c.key()));
        if (n > c.max() * WARN_FACTOR) {
            warn.accept(Lang.t("cfg.spawn-high", key, n, c.max(), WARN_FACTOR));
        }
    }
}
