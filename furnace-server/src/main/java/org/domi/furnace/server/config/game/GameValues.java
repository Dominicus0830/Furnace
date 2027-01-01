// 월드 하나의 furnace.yml 값을 미리 풀어 둔 불변 한 벌. 읽기는 배열 한 칸이라 틱마다 도는 길에서 써도 된다.
// 값이 바뀌면 새 한 벌을 만들어 갈아 끼우므로 여러 region 이 동시에 읽어도 반쯤 바뀐 모습은 보이지 않는다.
package org.domi.furnace.server.config.game;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import org.domi.furnace.server.config.EntityActivationSettings;
import org.domi.furnace.server.config.EntityHandleSettings;

public final class GameValues {

    private final int[] ints;          // BOOL(0/1)·INT·TICKS
    private final double[] doubles;    // DOUBLE
    private final Object[] objects;    // CHOICE·TEXT·LIST
    private final int[][] typedInts;   // 종류별 값(정한 것이 없고 기본값도 종류마다 같으면 null)
    private final double[][] typedDoubles;
    private final Object[][] typedObjects;

    /** 아무것도 정하지 않은 값(월드가 없는 레벨·시험). */
    public static final GameValues DEFAULT = defaults();

    /** furnace.yml·플러그인이 정한 것이 있을 때만. 없으면 null 이고 furnace.properties 로 켠 서버 값을 그대로 쓴다. */
    private EntityActivationSettings activation;
    private EntityHandleSettings handles;

    private GameValues(int n) {
        ints = new int[n];
        doubles = new double[n];
        objects = new Object[n];
        typedInts = new int[n][];
        typedDoubles = new double[n][];
        typedObjects = new Object[n][];
    }

    /** base[키 번호] = 바탕값, typed[키 번호] = 종류 번호별 값(없으면 null). */
    static GameValues of(Object[] base, Object[][] typed) {
        GameValues v = new GameValues(base.length);
        for (GameKey k : GameKeys.all()) {
            int i = k.index;
            Object b = base[i];
            Object[] t = typed[i];
            switch (k.kind) {
                case BOOL, INT, TICKS -> {
                    v.ints[i] = asInt(b);
                    if (t != null) v.typedInts[i] = Arrays.stream(t).mapToInt(GameValues::asInt).toArray();
                }
                case DOUBLE -> {
                    v.doubles[i] = ((Number) b).doubleValue();
                    if (t != null) v.typedDoubles[i] = Arrays.stream(t).mapToDouble(o -> ((Number) o).doubleValue()).toArray();
                }
                default -> {
                    v.objects[i] = b;
                    v.typedObjects[i] = t;
                }
            }
        }
        return v;
    }

    /** 정한 묶음의 값을 옛 설정 모양으로 풀어 둔다. 아직 내보내지 않은 새 한 벌에만 부른다. */
    GameValues withEntitySettings(boolean activationSet, boolean handlesSet) {
        activation = activationSet ? EntityActivationSettings.fromProperties(asProperties(GameKeys.ACTIVATION_GROUPS), null) : null;
        handles = handlesSet ? EntityHandleSettings.fromProperties(asProperties(GameKeys.HANDLE_GROUPS), null) : null;
        return this;
    }

    private Properties asProperties(Set<GameGroup> groups) {
        Properties p = new Properties();
        for (GameGroup g : groups) for (GameKey k : g.keys) if (k.legacy != null) p.setProperty(k.legacy, GameKey.show(value(k, -1)));
        return p;
    }

    /** 이 월드의 엔티티 활성 범위. */
    public EntityActivationSettings activation() {
        EntityActivationSettings s = activation;
        return s != null ? s : EntityActivationSettings.current();
    }

    /** 이 월드의 추적 거리·합치기·밀기. */
    public EntityHandleSettings handles() {
        EntityHandleSettings s = handles;
        return s != null ? s : EntityHandleSettings.current();
    }

    /** 종류 번호별 값 배열, 종류별로 정한 것이 없으면 null. 고치지 말 것. */
    public int[] byType(GameKey k) { return typedInts[k.index]; }

    private static GameValues defaults() {
        Object[] base = new Object[GameKeys.count()];
        Object[][] typed = new Object[base.length][];
        for (GameKey k : GameKeys.all()) {
            base[k.index] = k.def;
            typed[k.index] = typeDefaults(k);
        }
        return of(base, typed);
    }

    /** 종류마다 다른 기본값을 펼친 배열, 없으면 null. */
    static Object[] typeDefaults(GameKey k) {
        if (k.typeDefault == null) return null;
        Object[] t = new Object[k.scope.names().size()];
        for (int i = 0; i < t.length; i++) t[i] = k.typeDefault.apply(i);
        return t;
    }

    private static int asInt(Object o) { return o instanceof Boolean b ? (b ? 1 : 0) : ((Number) o).intValue(); }

    public boolean bool(GameKey k) { return ints[k.index] != 0; }

    public int i(GameKey k) { return ints[k.index]; }

    public double d(GameKey k) { return doubles[k.index]; }

    public String text(GameKey k) { return (String) objects[k.index]; }

    @SuppressWarnings("unchecked")
    public List<String> list(GameKey k) { return (List<String>) objects[k.index]; }

    /** 그 종류(아이템·블록·엔티티 종류 번호, 몹 묶음 순번)의 값. */
    public int i(GameKey k, int type) {
        int[] t = typedInts[k.index];
        return t != null && type >= 0 && type < t.length ? t[type] : ints[k.index];
    }

    public boolean bool(GameKey k, int type) { return i(k, type) != 0; }

    public double d(GameKey k, int type) {
        double[] t = typedDoubles[k.index];
        return t != null && type >= 0 && type < t.length ? t[type] : doubles[k.index];
    }

    public String text(GameKey k, int type) {
        Object[] t = typedObjects[k.index];
        return (String) (t != null && type >= 0 && type < t.length ? t[type] : objects[k.index]);
    }

    /** 종류를 묻지 않고 꺼낸 값(type 이 음수면 바탕값). 자주 도는 길에서는 위의 것을 쓴다. */
    public Object value(GameKey k, int type) {
        return switch (k.kind()) {
            case BOOL -> type < 0 ? bool(k) : bool(k, type);
            case INT, TICKS -> type < 0 ? i(k) : i(k, type);
            case DOUBLE -> type < 0 ? d(k) : d(k, type);
            default -> {
                Object[] t = typedObjects[k.index];
                yield t != null && type >= 0 && type < t.length ? t[type] : objects[k.index];
            }
        };
    }

    /** 종류별로 정한 값이 하나라도 있는가(없으면 종류를 묻지 않고 넘어가도 된다). */
    public boolean typed(GameKey k) { return typedInts[k.index] != null || typedDoubles[k.index] != null || typedObjects[k.index] != null; }

    /** 다시 켜야 적용되는 키만 boot 의 값으로 되돌린다. 아직 내보내지 않은 새 한 벌에만 부른다. */
    GameValues keepingRestartKeys(GameValues boot) {
        for (GameKey k : GameKeys.all()) {
            if (k.live) continue;
            int i = k.index;
            ints[i] = boot.ints[i];
            doubles[i] = boot.doubles[i];
            objects[i] = boot.objects[i];
            typedInts[i] = boot.typedInts[i];
            typedDoubles[i] = boot.typedDoubles[i];
            typedObjects[i] = boot.typedObjects[i];
        }
        return this;
    }

    /** 두 벌에서 이 키의 값이 같은가. */
    boolean same(GameKey k, GameValues o) {
        int i = k.index;
        return ints[i] == o.ints[i] && Double.compare(doubles[i], o.doubles[i]) == 0 && Objects.equals(objects[i], o.objects[i])
                && Arrays.equals(typedInts[i], o.typedInts[i]) && Arrays.equals(typedDoubles[i], o.typedDoubles[i])
                && Arrays.equals(typedObjects[i], o.typedObjects[i]);
    }
}
