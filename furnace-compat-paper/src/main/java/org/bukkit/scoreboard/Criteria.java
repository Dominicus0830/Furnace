package org.bukkit.scoreboard;

import org.bukkit.Bukkit;

/**
 * 점수판 기준(Paper 와 같은 상수 — 서버에서 이름으로 찾는다). 통계 기준은 {@link #statistic(org.bukkit.Statistic)} 등(Paper 와 같은 이름 규칙).
 */
public interface Criteria {
    Criteria DUMMY = Bukkit.getScoreboardCriteria("dummy");
    Criteria TRIGGER = Bukkit.getScoreboardCriteria("trigger");
    Criteria DEATH_COUNT = Bukkit.getScoreboardCriteria("deathCount");
    Criteria PLAYER_KILL_COUNT = Bukkit.getScoreboardCriteria("playerKillCount");
    Criteria TOTAL_KILL_COUNT = Bukkit.getScoreboardCriteria("totalKillCount");
    Criteria HEALTH = Bukkit.getScoreboardCriteria("health");
    Criteria FOOD = Bukkit.getScoreboardCriteria("food");
    Criteria AIR = Bukkit.getScoreboardCriteria("air");
    Criteria ARMOR = Bukkit.getScoreboardCriteria("armor");
    Criteria XP = Bukkit.getScoreboardCriteria("xp");
    Criteria LEVEL = Bukkit.getScoreboardCriteria("level");
    Criteria TEAM_KILL_BLACK = Bukkit.getScoreboardCriteria("teamkill.black");
    Criteria TEAM_KILL_DARK_BLUE = Bukkit.getScoreboardCriteria("teamkill.dark_blue");
    Criteria TEAM_KILL_DARK_GREEN = Bukkit.getScoreboardCriteria("teamkill.dark_green");
    Criteria TEAM_KILL_DARK_AQUA = Bukkit.getScoreboardCriteria("teamkill.dark_aqua");
    Criteria TEAM_KILL_DARK_RED = Bukkit.getScoreboardCriteria("teamkill.dark_red");
    Criteria TEAM_KILL_DARK_PURPLE = Bukkit.getScoreboardCriteria("teamkill.dark_purple");
    Criteria TEAM_KILL_GOLD = Bukkit.getScoreboardCriteria("teamkill.gold");
    Criteria TEAM_KILL_GRAY = Bukkit.getScoreboardCriteria("teamkill.gray");
    Criteria TEAM_KILL_DARK_GRAY = Bukkit.getScoreboardCriteria("teamkill.dark_gray");
    Criteria TEAM_KILL_BLUE = Bukkit.getScoreboardCriteria("teamkill.blue");
    Criteria TEAM_KILL_GREEN = Bukkit.getScoreboardCriteria("teamkill.green");
    Criteria TEAM_KILL_AQUA = Bukkit.getScoreboardCriteria("teamkill.aqua");
    Criteria TEAM_KILL_RED = Bukkit.getScoreboardCriteria("teamkill.red");
    Criteria TEAM_KILL_LIGHT_PURPLE = Bukkit.getScoreboardCriteria("teamkill.light_purple");
    Criteria TEAM_KILL_YELLOW = Bukkit.getScoreboardCriteria("teamkill.yellow");
    Criteria TEAM_KILL_WHITE = Bukkit.getScoreboardCriteria("teamkill.white");
    Criteria KILLED_BY_TEAM_BLACK = Bukkit.getScoreboardCriteria("killedByTeam.black");
    Criteria KILLED_BY_TEAM_DARK_BLUE = Bukkit.getScoreboardCriteria("killedByTeam.dark_blue");
    Criteria KILLED_BY_TEAM_DARK_GREEN = Bukkit.getScoreboardCriteria("killedByTeam.dark_green");
    Criteria KILLED_BY_TEAM_DARK_AQUA = Bukkit.getScoreboardCriteria("killedByTeam.dark_aqua");
    Criteria KILLED_BY_TEAM_DARK_RED = Bukkit.getScoreboardCriteria("killedByTeam.dark_red");
    Criteria KILLED_BY_TEAM_DARK_PURPLE = Bukkit.getScoreboardCriteria("killedByTeam.dark_purple");
    Criteria KILLED_BY_TEAM_GOLD = Bukkit.getScoreboardCriteria("killedByTeam.gold");
    Criteria KILLED_BY_TEAM_GRAY = Bukkit.getScoreboardCriteria("killedByTeam.gray");
    Criteria KILLED_BY_TEAM_DARK_GRAY = Bukkit.getScoreboardCriteria("killedByTeam.dark_gray");
    Criteria KILLED_BY_TEAM_BLUE = Bukkit.getScoreboardCriteria("killedByTeam.blue");
    Criteria KILLED_BY_TEAM_GREEN = Bukkit.getScoreboardCriteria("killedByTeam.green");
    Criteria KILLED_BY_TEAM_AQUA = Bukkit.getScoreboardCriteria("killedByTeam.aqua");
    Criteria KILLED_BY_TEAM_RED = Bukkit.getScoreboardCriteria("killedByTeam.red");
    Criteria KILLED_BY_TEAM_LIGHT_PURPLE = Bukkit.getScoreboardCriteria("killedByTeam.light_purple");
    Criteria KILLED_BY_TEAM_YELLOW = Bukkit.getScoreboardCriteria("killedByTeam.yellow");
    Criteria KILLED_BY_TEAM_WHITE = Bukkit.getScoreboardCriteria("killedByTeam.white");

    /** 바닐라 기준 이름(통계는 {@code minecraft.종류:minecraft.값}). */
    String getName();

    boolean isReadOnly();

    RenderType getDefaultRenderType();

    /** Paper {@code create}: 모르는 이름이면 dummy 처럼 동작하는 그 이름의 기준. */
    static Criteria create(String name) { return Bukkit.getScoreboardCriteria(name); }

    /** Paper: 블록·아이템 통계 기준(캔 블록·부순·만든·쓴·주운·버린 수). 그 밖 통계면 {@link #statistic(org.bukkit.Statistic)} 로. */
    static Criteria statistic(org.bukkit.Statistic statistic, org.bukkit.Material material) {
        check(statistic != null, "statistic must not be null");
        check(material != null, "material must not be null");
        org.bukkit.Statistic.Type type = statistic.getType();
        check(type == org.bukkit.Statistic.Type.BLOCK || type == org.bukkit.Statistic.Type.ITEM, "statistic type must be either BLOCK or ITEM, given %s", type);
        check(type != org.bukkit.Statistic.Type.BLOCK || material.isBlock(), "statistic type is BLOCK but got non-block Material, %s", material);
        check(type != org.bukkit.Statistic.Type.ITEM || material.isItem(), "statistic type is ITEM but got non-item Material, %s", material);
        String key = material.getKey().getKey();
        if (type == org.bukkit.Statistic.Type.BLOCK) {
            if (statistic == org.bukkit.Statistic.MINE_BLOCK) return Bukkit.getScoreboardCriteria("minecraft.mined:minecraft." + key);
        } else {
            if (statistic == org.bukkit.Statistic.BREAK_ITEM) return Bukkit.getScoreboardCriteria("minecraft.broken:minecraft." + key);
            if (statistic == org.bukkit.Statistic.CRAFT_ITEM) return Bukkit.getScoreboardCriteria("minecraft.crafted:minecraft." + key);
            if (statistic == org.bukkit.Statistic.USE_ITEM) return Bukkit.getScoreboardCriteria("minecraft.used:minecraft." + key);
            if (statistic == org.bukkit.Statistic.PICKUP) return Bukkit.getScoreboardCriteria("minecraft.picked_up:minecraft." + key);
            if (statistic == org.bukkit.Statistic.DROP) return Bukkit.getScoreboardCriteria("minecraft.dropped:minecraft." + key);
        }
        return statistic(statistic);
    }

    /** Paper: 엔티티 통계 기준(죽인·죽은 수). */
    static Criteria statistic(org.bukkit.Statistic statistic, org.bukkit.entity.EntityType entityType) {
        check(statistic != null, "statistic must not be null");
        check(entityType != null, "entityType must not be null");
        check(statistic.getType() == org.bukkit.Statistic.Type.ENTITY, "statistic type must be ENTITY, given %s", statistic.getType());
        String key = entityType.getKey().getKey();
        if (statistic == org.bukkit.Statistic.KILL_ENTITY) return Bukkit.getScoreboardCriteria("minecraft.killed:minecraft." + key);
        if (statistic == org.bukkit.Statistic.ENTITY_KILLED_BY) return Bukkit.getScoreboardCriteria("minecraft.killed_by:minecraft." + key);
        return statistic(statistic);
    }

    /** Paper: 통계 기준(서버가 정한 이름 — UnsafeValues.getStatisticCriteriaKey). */
    static Criteria statistic(org.bukkit.Statistic statistic) {
        check(statistic != null, "statistic must not be null");
        return Bukkit.getScoreboardCriteria(Bukkit.getUnsafe().getStatisticCriteriaKey(statistic));
    }

    /** Guava Preconditions.checkArgument 과 같은 예외·문구. */
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    private static void check(boolean ok, String template, Object arg) {
        if (!ok) throw new IllegalArgumentException(template.replace("%s", String.valueOf(arg)));
    }
}
