// 전리품 상자 재충전(Paper "replenishable lootables", paper-world-defaults.yml lootables.*). 기본값은 Paper 1.21.1 과 같다.
// auto-replenish 가 꺼져 있으면(기본) 상자는 바닐라처럼 처음 열 때 한 번만 채워진다 — 저장 꼴만 Paper 와 같게 바뀐다
// (표가 남은 용기도 아이템을 쓴다). 켜면 표를 지우지 않고 refresh-min~max 뒤 다른 플레이어가 열 때 다시 채운다.
package org.domi.furnace.server.config;

import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Consumer;
import org.domi.furnace.server.i18n.Lang;

/**
 * @param autoReplenish          다시 채우기 켜기(Paper 기본 false)
 * @param restrictPlayerReloot   한 번 털어 간 플레이어는 다시 채운 상자를 못 턴다(기본 true)
 * @param restrictPlayerRelootSeconds 위 제한이 풀리는 시간(초). {@link #DISABLED}(-1) = 영영 못 턴다(Paper "disabled", 기본)
 * @param resetSeedOnFill        채울 때마다 씨앗을 0(무작위)으로(기본 true)
 * @param maxRefills             다시 채우는 횟수 상한. -1 = 무한(기본)
 * @param refreshMinSeconds      다음 채우기까지 최소(기본 12h)
 * @param refreshMaxSeconds      최대(기본 2d)
 * @param retainUnlootedShulkerBoxLootTableOnNonPlayerBreak 한 번도 안 채운 셜커 상자를 플레이어 아닌 것이 부수면 표를 아이템에 남긴다(기본 true = 바닐라)
 */
public record LootableSettings(boolean autoReplenish, boolean restrictPlayerReloot, long restrictPlayerRelootSeconds,
                               boolean resetSeedOnFill, int maxRefills, long refreshMinSeconds, long refreshMaxSeconds,
                               boolean retainUnlootedShulkerBoxLootTableOnNonPlayerBreak) {

    public static final String PREFIX = "lootables.";
    public static final String AUTO_REPLENISH = PREFIX + "auto-replenish";
    public static final String RESTRICT_RELOOT = PREFIX + "restrict-player-reloot";
    public static final String RESTRICT_RELOOT_TIME = PREFIX + "restrict-player-reloot-time";
    public static final String RESET_SEED = PREFIX + "reset-seed-on-fill";
    public static final String MAX_REFILLS = PREFIX + "max-refills";
    public static final String REFRESH_MIN = PREFIX + "refresh-min";
    public static final String REFRESH_MAX = PREFIX + "refresh-max";
    public static final String RETAIN_SHULKER = PREFIX + "retain-unlooted-shulker-box-loot-table-on-non-player-break";

    /** restrictPlayerRelootSeconds 의 "disabled". */
    public static final long DISABLED = -1L;

    /** Paper 1.21.1 WorldConfiguration.Lootables 기본값(Paper-config-files.patch). */
    public static final LootableSettings DEFAULT = new LootableSettings(false, true, DISABLED, true, -1,
            durationSeconds("12h"), durationSeconds("2d"), true);

    private static volatile LootableSettings current = DEFAULT;

    public static LootableSettings current() { return current; }

    public static void install(LootableSettings s) { current = s == null ? DEFAULT : s; }

    /** 키(접두 뒤)·종류·기본값 글자·설명 키 — OptionKeys·설정 파일 설명이 쓴다. */
    public static final String[][] KEYS = {
            {"auto-replenish", "ON/OFF", "false", "cfg.help.lootables.auto-replenish"},
            {"restrict-player-reloot", "ON/OFF", "true", "cfg.help.lootables.restrict-player-reloot"},
            {"restrict-player-reloot-time", "text", "disabled", "cfg.help.lootables.restrict-player-reloot-time"},
            {"reset-seed-on-fill", "ON/OFF", "true", "cfg.help.lootables.reset-seed-on-fill"},
            {"max-refills", "number", "-1", "cfg.help.lootables.max-refills"},
            {"refresh-min", "text", "12h", "cfg.help.lootables.refresh-min"},
            {"refresh-max", "text", "2d", "cfg.help.lootables.refresh-max"},
            {"retain-unlooted-shulker-box-loot-table-on-non-player-break", "ON/OFF", "true", "cfg.help.lootables.retain-unlooted-shulker"},
    };

    public static LootableSettings load(Path file, Consumer<String> warn) { return fromProperties(FurnaceProps.read(file), warn); }

    public static LootableSettings fromProperties(Properties p, Consumer<String> warn) {
        LootableSettings d = DEFAULT;
        boolean auto = bool(p, AUTO_REPLENISH, d.autoReplenish);
        boolean restrict = bool(p, RESTRICT_RELOOT, d.restrictPlayerReloot);
        String rt = p.getProperty(RESTRICT_RELOOT_TIME);
        long relootSec = rt == null || "disabled".equalsIgnoreCase(rt.strip()) ? d.restrictPlayerRelootSeconds : durationSeconds(rt);
        boolean reset = bool(p, RESET_SEED, d.resetSeedOnFill);
        int max = num(p, MAX_REFILLS, d.maxRefills);
        String mn = p.getProperty(REFRESH_MIN);
        String mx = p.getProperty(REFRESH_MAX);
        long min = mn == null ? d.refreshMinSeconds : durationSeconds(mn);
        long maxSec = mx == null ? d.refreshMaxSeconds : durationSeconds(mx);
        if (maxSec < min) throw new IllegalArgumentException(Lang.t("cfg.invalid-value", REFRESH_MAX, mx, Lang.t("cfg.expect-refresh-max")));
        boolean retain = bool(p, RETAIN_SHULKER, d.retainUnlootedShulkerBoxLootTableOnNonPlayerBreak);
        LootableSettings s = new LootableSettings(auto, restrict, relootSec, reset, max, min, maxSec, retain);
        if (warn != null && auto) warn.accept(Lang.t("config.lootables-replenish-on", AUTO_REPLENISH + "=true"));
        return s;
    }

    /**
     * Paper Duration.getSeconds: 빈칸을 지우고 마지막 글자를 단위(d·h·m, 그 밖은 초)로, 숫자·'-'·'.' 밖의 글자를 지운 나머지를 실수로 읽는다
     * (못 읽으면 0). 결과는 int 로 자른다.
     */
    public static long durationSeconds(String text) {
        String str = text.replace(" ", "");
        if (str.isEmpty()) return 0;
        char unit = str.charAt(str.length() - 1);
        str = str.replaceAll("[^-\\d.]", "");
        double num;
        try {
            num = Double.parseDouble(str);
        } catch (Exception e) {
            num = 0D;
        }
        switch (unit) {
            case 'd' -> num *= (double) 60 * 60 * 24;
            case 'h' -> num *= (double) 60 * 60;
            case 'm' -> num *= 60;
            default -> { }
        }
        return (int) num;
    }

    private static boolean bool(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        v = v.strip();
        if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) {
            throw new IllegalArgumentException(Lang.t("cfg.invalid-bool", key, v));
        }
        return Boolean.parseBoolean(v);
    }

    private static int num(Properties p, String key, int def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v));
        }
    }
}
