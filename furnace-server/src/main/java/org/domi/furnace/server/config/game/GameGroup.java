// furnace.yml 의 묶음 하나. 보통은 enabled 스위치가 "이 묶음에 적은 값을 쓸지"이고, 꺼짐에 이미 뜻이 있는 묶음(feature)은 enabled 가 평범한 키다.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class GameGroup {

    public static final String SWITCH = "enabled";

    private final String name;
    private final boolean feature;
    final List<GameKey> keys = new ArrayList<>();

    GameGroup(String name, boolean feature) {
        this.name = name;
        this.feature = feature;
    }

    public String name() { return name; }

    /** enabled 가 기능 자체를 켜고 끄는 묶음인가(엑스레이 막기처럼). */
    public boolean feature() { return feature; }

    public List<GameKey> keys() { return java.util.Collections.unmodifiableList(keys); }

    /** 이 묶음이 받는 종류별 칸들. */
    public Set<TypeScope> scopes() {
        EnumSet<TypeScope> s = EnumSet.noneOf(TypeScope.class);
        for (GameKey k : keys) if (k.scope != null) s.add(k.scope);
        return s;
    }

    /** 그 이름의 종류별 칸, 이 묶음에 없으면 null. */
    TypeScope scope(String section) {
        for (TypeScope s : scopes()) if (s.section().equals(section)) return s;
        return null;
    }

    public String helpKey() { return "game.group." + name; }

    @Override public String toString() { return name; }
}
