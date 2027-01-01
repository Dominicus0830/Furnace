package org.bukkit.craftbukkit.scoreboard;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.RenderType;
import org.domi.furnace.api.internal.ScoreboardInternals;
import org.domi.furnace.compat.CompatInternals;

/**
 * Paper CraftCriteria 와 같은 동작: 서버가 켜질 때부터 있는 기준은 이름마다 객체 하나, 나머지는 부를 때마다 새 객체(같음은 이름으로). 모르는 이름은
 * dummy 기준으로 동작하되 이름은 받은 그대로.
 */
public final class CraftCriteria implements Criteria {

    /** 처음부터 있는 기준(이름 → 기준). 플러그인이 리플렉션으로 읽어 기준 목록으로 쓴다(SkBee). */
    static final Map<String, CraftCriteria> DEFAULTS;
    static final CraftCriteria DUMMY;

    static {
        ImmutableMap.Builder<String, CraftCriteria> defaults = ImmutableMap.builder();
        for (ScoreboardInternals.Criteria c : bridge().defaultCriteria()) defaults.put(c.name(), new CraftCriteria(c.name(), c));
        DEFAULTS = defaults.build();
        DUMMY = DEFAULTS.get("dummy");
    }

    final ScoreboardInternals.Criteria criteria;
    final String bukkitName;

    private CraftCriteria(String bukkitName, ScoreboardInternals.Criteria criteria) {
        this.bukkitName = bukkitName;
        this.criteria = criteria;
    }

    /** Paper: 서버가 모르는 이름은 dummy 로 동작한다. */
    private CraftCriteria(String bukkitName) { this(bukkitName, DUMMY.criteria); }

    private CraftCriteria(net.minecraft.world.scores.criteria.ObjectiveCriteria criteria) {
        this(criteria.getName(), java.util.Objects.requireNonNull(bridge().criteria(criteria.getName()), criteria.getName()));
    }

    private static ScoreboardInternals bridge() { return CompatInternals.get().scoreboards(); }

    static CraftCriteria getFromNMS(ScoreboardInternals.Objective objective) { return getFromBukkit(objective.criteria()); }

    static CraftCriteria getFromNMS(net.minecraft.world.scores.Objective objective) { return getFromBukkit(objective.getCriteria().getName()); }

    /** Paper getFromBukkit: 아는 기준이면 그 기준, 아니면 dummy 로 동작하는 그 이름. */
    public static CraftCriteria getFromBukkit(String name) {
        CraftCriteria known = DEFAULTS.get(name);
        if (known != null) return known;
        ScoreboardInternals.Criteria c = bridge().criteria(name);
        return c != null ? new CraftCriteria(c.name(), c) : new CraftCriteria(name, DUMMY.criteria);
    }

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
