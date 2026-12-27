// furnace.yml 의 키 표. 여기에 한 줄 더하면 파일 만들기·설명 주석(ko/en)·월드별·종류별 값·명령·다시 읽기·플러그인 API 가 모두 따라온다.
//
// 새 키를 넣는 법:
//   1. 묶음이 없으면 group("이름") 으로 만든다. enabled 스위치는 저절로 생긴다(끄면 그 묶음에 적은 값을 무시하고 기본 동작).
//      꺼짐에 이미 뜻이 있는 기능 묶음은 feature("이름") 으로 만들고 enabled 를 키로 직접 넣는다.
//   2. 키 한 줄을 넣는다. 기본값은 아무것도 안 적은 서버의 지금 동작이어야 한다.
//   3. furnace-lang 의 en·ko 에 game.group.<묶음>, game.help.<묶음>.<키> 를 넣는다(GameKeysTest 가 빠진 것을 잡는다).
//   4. 쓰는 곳은 level.game().i(GameKeys.키) 처럼 읽는다. 값은 월드마다 미리 풀어 둔 배열이라 자주 도는 길에서 읽어도 된다.
//      한 동작에서 여러 번 읽으면 GameValues 를 지역 변수에 담아 쓴다(도는 중에 값이 바뀌어도 한 동작은 한 벌로 끝난다).
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.config.game.GameKey.Builder;
import org.domi.furnace.server.config.game.GameKey.Kind;

public final class GameKeys {

    private GameKeys() {}

    private static final Map<String, GameGroup> GROUPS = new LinkedHashMap<>();
    private static final List<GameKey> KEYS = new ArrayList<>();
    private static final Map<String, GameKey> BY_PATH = new LinkedHashMap<>();

    // ------------------------------------------------------------------ items: 땅에 떨어진 아이템

    private static final GameGroup ITEMS = group("items");

    /** 떨어진 아이템이 사라지는 나이(틱), -1 이면 사라지지 않는다. */
    public static final GameKey ITEM_DESPAWN = ticks(ITEMS, "despawn-ticks", 6000).atLeast(-1).by(TypeScope.ITEM).add();

    // ------------------------------------------------------------------ anti-xray: 엑스레이 막기(이름·기본값은 Paper anticheat.anti-xray)

    private static final GameGroup ANTI_XRAY = feature("anti-xray");
    private static final org.domi.furnace.server.world.AntiXraySettings XRAY = org.domi.furnace.server.world.AntiXraySettings.DEFAULT;

    public static final GameKey ANTI_XRAY_ENABLED = bool(ANTI_XRAY, "enabled", XRAY.enabled()).add();
    public static final GameKey ANTI_XRAY_ENGINE_MODE = integer(ANTI_XRAY, "engine-mode", XRAY.engineMode()).range(1, 3).add();
    public static final GameKey ANTI_XRAY_MAX_HEIGHT = integer(ANTI_XRAY, "max-block-height", XRAY.maxBlockHeight()).range(-2048, 2048).add();
    public static final GameKey ANTI_XRAY_UPDATE_RADIUS = integer(ANTI_XRAY, "update-radius", XRAY.updateRadius()).atLeast(0).add();
    public static final GameKey ANTI_XRAY_LAVA = bool(ANTI_XRAY, "lava-obscures", XRAY.lavaObscures()).add();
    public static final GameKey ANTI_XRAY_PERMISSION = bool(ANTI_XRAY, "use-permission", XRAY.usePermission()).add();
    public static final GameKey ANTI_XRAY_HIDDEN = list(ANTI_XRAY, "hidden-blocks", XRAY.hiddenBlocks()).add();
    public static final GameKey ANTI_XRAY_REPLACEMENT = list(ANTI_XRAY, "replacement-blocks", XRAY.replacementBlocks()).add();

    // ------------------------------------------------------------------ 만들기

    private static GameGroup group(String name) { return newGroup(name, false); }

    private static GameGroup feature(String name) { return newGroup(name, true); }

    private static GameGroup newGroup(String name, boolean feature) {
        GameGroup g = new GameGroup(name, feature);
        if (GROUPS.put(name, g) != null) throw new IllegalStateException("duplicate group: " + name);
        return g;
    }

    private static Builder bool(GameGroup g, String name, boolean def) { return new Builder(g, name, Kind.BOOL, def); }

    private static Builder integer(GameGroup g, String name, int def) { return new Builder(g, name, Kind.INT, def); }

    private static Builder ticks(GameGroup g, String name, int def) { return new Builder(g, name, Kind.TICKS, def); }

    private static Builder number(GameGroup g, String name, double def) { return new Builder(g, name, Kind.DOUBLE, def); }

    private static Builder choice(GameGroup g, String name, String def, String... all) { return new Builder(g, name, Kind.CHOICE, def).choices(all); }

    private static Builder text(GameGroup g, String name, String def) { return new Builder(g, name, Kind.TEXT, def); }

    private static Builder list(GameGroup g, String name, List<String> def) { return new Builder(g, name, Kind.LIST, def); }

    static GameKey add(Builder b) {
        GameKey k = new GameKey(KEYS.size(), b);
        if (BY_PATH.put(k.path(), k) != null) throw new IllegalStateException("duplicate key: " + k.path());
        KEYS.add(k);
        b.group.keys.add(k);
        return k;
    }

    // ------------------------------------------------------------------ 찾기

    public static List<GameKey> all() { return Collections.unmodifiableList(KEYS); }

    public static java.util.Collection<GameGroup> groups() { return Collections.unmodifiableCollection(GROUPS.values()); }

    /** 묶음, 없으면 null. */
    public static GameGroup group(CharSequence name) { return GROUPS.get(name.toString()); }

    /** "묶음.키", 없으면 null. */
    public static GameKey byPath(String path) { return BY_PATH.get(path); }

    static int count() { return KEYS.size(); }
}
