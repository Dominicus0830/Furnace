package org.bukkit.craftbukkit.scoreboard;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.RenderType;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.compat.CompatInternals;

/**
 * Paper CraftCriteria 와 같은 동작: 이름마다 객체 하나(같은 이름이면 같은 객체 — Bukkit {@code Criteria.TRIGGER} 를 {@code ==} 로 견준다), 모르는 이름은
 * dummy 기준으로 동작하되 이름은 받은 그대로.
 */
public final class CraftCriteria implements Criteria {

    private static final Map<String, CraftCriteria> CACHE = new ConcurrentHashMap<>();

    final ScoreboardInternals.Criteria criteria;
    final String bukkitName;

    private CraftCriteria(String bukkitName, ScoreboardInternals.Criteria criteria) {
        this.bukkitName = bukkitName;
        this.criteria = criteria;
    }

    private static ScoreboardInternals bridge() { return CompatInternals.get().scoreboards(); }

    static CraftCriteria getFromNMS(ScoreboardInternals.Objective objective) { return getFromNMS(objective.criteria()); }

    private static CraftCriteria getFromNMS(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            ScoreboardInternals.Criteria c = bridge().criteria(n);
            return new CraftCriteria(n, c != null ? c : dummy());
        });
    }

    /** Paper getFromBukkit: 아는 기준이면 그 기준, 아니면 dummy 로 동작하는 그 이름. */
    public static CraftCriteria getFromBukkit(String name) {
        CraftCriteria known = CACHE.get(name);
        if (known != null) return known;
        ScoreboardInternals.Criteria c = bridge().criteria(name);
        if (c != null) return getFromNMS(c.name());
        return new CraftCriteria(name, dummy());   // Paper 도 모르는 이름은 매번 새 객체(같음은 이름으로)
    }

    private static ScoreboardInternals.Criteria dummy() { return bridge().criteria("dummy"); }

    static String render(RenderType type) { return type == RenderType.HEARTS ? "hearts" : "integer"; }

    static RenderType render(String id) { return "hearts".equals(id) ? RenderType.HEARTS : RenderType.INTEGER; }

    @Override
    public String getName() { return bukkitName; }

    @Override
    public boolean isReadOnly() { return criteria.readOnly(); }

    @Override
    public RenderType getDefaultRenderType() { return render(criteria.renderType()); }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof CraftCriteria other)) return false;
        return other.bukkitName.equals(bukkitName);
    }

    @Override
    public int hashCode() { return bukkitName.hashCode() ^ CraftCriteria.class.hashCode(); }
}
