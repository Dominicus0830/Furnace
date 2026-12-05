package net.minecraft.world.scores.criteria;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;

/**
 * 점수판 기준 shim(Mojang 이름). 머리는 잠금 파일, 빠진 멤버는 전체 껍데기 합치기가 덧붙인다(12-05 — 패킷 빈 채움 shim 에서 옮김).
 * 이름 있는 기준·캐시는 바닐라 1.21.1 그대로(12-05 점수판 다리). 통계 기준({@code 종류:값})은 서버 기준 표로 이름을 확인해 이름만 같은 기준을
 * 캐시에 넣는다 — 바닐라는 {@code Stat} 하위 객체를 돌려준다(통계 계층은 아직 shim 이 없다, 노트 2026-12-05-scoreboard).
 */
class ObjectiveCriteria {

    public static final Map<String, ObjectiveCriteria> CRITERIA_CACHE = new HashMap<>();
    private static final Map<String, ObjectiveCriteria> CUSTOM_CRITERIA = new HashMap<>();
    public static final ObjectiveCriteria DUMMY = registerCustom("dummy");
    public static final ObjectiveCriteria TRIGGER = registerCustom("trigger");
    public static final ObjectiveCriteria DEATH_COUNT = registerCustom("deathCount");
    public static final ObjectiveCriteria KILL_COUNT_PLAYERS = registerCustom("playerKillCount");
    public static final ObjectiveCriteria KILL_COUNT_ALL = registerCustom("totalKillCount");
    public static final ObjectiveCriteria HEALTH = registerCustom("health", true, RenderType.HEARTS);
    public static final ObjectiveCriteria FOOD = registerCustom("food", true, RenderType.INTEGER);
    public static final ObjectiveCriteria AIR = registerCustom("air", true, RenderType.INTEGER);
    public static final ObjectiveCriteria ARMOR = registerCustom("armor", true, RenderType.INTEGER);
    public static final ObjectiveCriteria EXPERIENCE = registerCustom("xp", true, RenderType.INTEGER);
    public static final ObjectiveCriteria LEVEL = registerCustom("level", true, RenderType.INTEGER);
    public static final ObjectiveCriteria[] TEAM_KILL = byColor("teamkill.");
    public static final ObjectiveCriteria[] KILLED_BY_TEAM = byColor("killedByTeam.");

    private final String name;
    private final boolean readOnly;
    private final RenderType renderType;

    private static ObjectiveCriteria[] byColor(String prefix) {
        // 바닐라는 색 16개를 BLACK..WHITE 차례로 적는다(ChatFormatting 상수 0~15 와 같다)
        ObjectiveCriteria[] out = new ObjectiveCriteria[16];
        for (int i = 0; i < 16; i++) out[i] = registerCustom(prefix + ChatFormatting.values()[i].getName());
        return out;
    }

    private static ObjectiveCriteria registerCustom(String name, boolean readOnly, RenderType renderType) {
        ObjectiveCriteria c = new ObjectiveCriteria(name, readOnly, renderType);
        CUSTOM_CRITERIA.put(name, c);
        return c;
    }

    private static ObjectiveCriteria registerCustom(String name) { return registerCustom(name, false, RenderType.INTEGER); }

    /** 생성기 전용 생성자(바닐라에 없음 — 껍데기 하위 클래스가 부른다). 이름 없는 기준이라 캐시에 넣지 않는다. */
    protected ObjectiveCriteria(org.domi.furnace.compat.nms.ShimCtor tag) {
        this.name = null;
        this.readOnly = false;
        this.renderType = RenderType.INTEGER;
    }

    protected ObjectiveCriteria(String name) { this(name, false, RenderType.INTEGER); }

    protected ObjectiveCriteria(String name, boolean readOnly, RenderType renderType) {
        this.name = name;
        this.readOnly = readOnly;
        this.renderType = renderType;
        CRITERIA_CACHE.put(name, this);
    }

    public static Set<String> getCustomCriteriaNames() { return CUSTOM_CRITERIA.keySet(); }

    public static Optional<ObjectiveCriteria> byName(String name) {
        ObjectiveCriteria c = CRITERIA_CACHE.get(name);
        if (c != null) return Optional.of(c);
        if (name.indexOf(':') < 0) return Optional.empty();
        var known = org.domi.furnace.api.internal.Internals.get().scoreboards().criteria(name);
        if (known == null) return Optional.empty();
        synchronized (CRITERIA_CACHE) {
            ObjectiveCriteria ex = CRITERIA_CACHE.get(known.name());
            return Optional.of(ex != null ? ex : new ObjectiveCriteria(known.name()));
        }
    }

    public String getName() { return name; }

    public boolean isReadOnly() { return readOnly; }

    public RenderType getDefaultRenderType() { return renderType; }

    /** 바닐라 표시 꼴(상수 순서·이름은 바닐라). */
    public enum RenderType implements net.minecraft.util.StringRepresentable {
        INTEGER("integer"),
        HEARTS("hearts");

        private final String id;

        RenderType(String id) { this.id = id; }

        public String getId() { return id; }

        @Override
        public String getSerializedName() { return id; }

        public static RenderType byId(String id) {
            for (RenderType r : values()) if (r.id.equals(id)) return r;
            return INTEGER;
        }
    }
}
