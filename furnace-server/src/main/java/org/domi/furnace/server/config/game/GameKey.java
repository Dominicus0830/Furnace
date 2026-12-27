// furnace.yml 의 키 하나: 묶음·이름·값 종류·기본값·범위. 만드는 곳은 GameKeys 하나뿐이다.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntFunction;
import org.domi.furnace.server.i18n.Lang;

public final class GameKey {

    /** TICKS 는 정수이되 "30s"·"5m"·"1h" 로도 적을 수 있다. */
    public enum Kind { BOOL, INT, TICKS, DOUBLE, CHOICE, TEXT, LIST }

    final int index;
    final GameGroup group;
    final String name;
    final Kind kind;
    final Object def;
    final double min, max;
    final List<String> choices;
    final TypeScope scope;
    final IntFunction<Object> typeDefault;
    final boolean typedOnly, live;
    final String legacy, legacyTyped, legacyWorlds, help;

    GameKey(int index, Builder b) {
        this.index = index;
        this.group = b.group;
        this.name = b.name;
        this.kind = b.kind;
        this.def = b.def;
        this.min = b.min;
        this.max = b.max;
        this.choices = b.choices;
        this.scope = b.scope;
        this.typeDefault = b.typeDefault;
        this.typedOnly = b.typedOnly;
        this.live = b.live;
        this.legacy = b.legacy;
        this.legacyTyped = b.legacyTyped;
        this.legacyWorlds = b.legacyWorlds;
        this.help = b.help;
    }

    /** "묶음.이름" — 명령·플러그인 API·오류 문구가 쓰는 이름. */
    public String path() { return group.name() + "." + name; }

    public String name() { return name; }

    public GameGroup group() { return group; }

    public Kind kind() { return kind; }

    /** 종류별 칸, 없으면 null. */
    public TypeScope scope() { return scope; }

    /** 서버를 끄지 않고 바꿀 수 있는가. */
    public boolean live() { return live; }

    /** 종류별 칸 안에만 적는 키인가(묶음에 바로 적지 않는다). */
    public boolean typedOnly() { return typedOnly; }

    public List<String> choices() { return choices; }

    public Object defaultValue() { return def; }

    /** furnace.properties 의 옛 키(없으면 null). furnace.yml 보다 아래 층이다. */
    public String legacy() { return legacy; }

    /** 종류별 옛 키의 앞머리(뒤에 종류 이름이 붙는다, 없으면 null). */
    public String legacyTyped() { return legacyTyped; }

    /** 그 종류의 기본값(종류마다 다르지 않으면 {@link #defaultValue()}). */
    public Object defaultFor(int typeId) { return typeDefault == null ? def : typeDefault.apply(typeId); }

    /** 설명 문구 키(furnace-lang). */
    public String helpKey() { return help != null ? help : "game.help." + path(); }

    /** 범위를 사람에게 보일 글(글자·목록이면 빈 글). */
    public String range(String lang) {
        return switch (kind) {
            case BOOL -> "true, false";
            case CHOICE -> String.join(", ", choices);
            case INT, TICKS, DOUBLE -> min <= Integer.MIN_VALUE ? "" : max >= (kind == Kind.DOUBLE ? Double.MAX_VALUE : Integer.MAX_VALUE)
                    ? Lang.in(lang, "game.range.min", show(num(min))) : Lang.in(lang, "game.range.between", show(num(min)), show(num(max)));
            case TEXT, LIST -> "";
        };
    }

    private Object num(double v) { return kind == Kind.DOUBLE ? (Object) v : (Object) (int) v; }

    /** 값을 파일·명령에 적는 꼴로. */
    public static String show(Object v) {
        if (v instanceof Double d) return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf(d.longValue()) : String.valueOf(d);
        if (v instanceof List<?> l) {
            StringBuilder sb = new StringBuilder("[");
            for (Object o : l) sb.append(sb.length() > 1 ? ", " : "").append(o);
            return sb.append(']').toString();
        }
        return String.valueOf(v);
    }

    /** 값 풀기. 틀리면 이유를 담은 IllegalArgumentException(서버 언어). */
    public Object parse(Object raw) {
        if (raw == null) throw new IllegalArgumentException(Lang.t("game.bad.empty"));
        if (kind == Kind.LIST) {
            List<String> out = new ArrayList<>();
            if (raw instanceof List<?> l) {
                for (Object o : l) out.add(String.valueOf(o).strip());
            } else {
                String s = String.valueOf(raw).strip();
                if (s.startsWith("[") && s.endsWith("]")) s = s.substring(1, s.length() - 1);
                for (String p : s.split(",")) if (!p.isBlank()) out.add(p.strip());
            }
            return List.copyOf(out);
        }
        if (raw instanceof List<?> || raw instanceof org.domi.furnace.api.config.ConfigSection) throw new IllegalArgumentException(Lang.t("game.bad.not-single"));
        String s = String.valueOf(raw).strip();
        switch (kind) {
            case BOOL -> {
                if (s.equalsIgnoreCase("true")) return Boolean.TRUE;
                if (s.equalsIgnoreCase("false")) return Boolean.FALSE;
                throw new IllegalArgumentException(Lang.t("game.bad.bool", s));
            }
            case CHOICE -> {
                String c = s.toLowerCase(Locale.ROOT);
                if (choices.contains(c)) return c;
                throw new IllegalArgumentException(Lang.t("game.bad.choice", s, String.join(", ", choices)));
            }
            case TEXT -> { return s; }
            default -> {
                double v;
                try {
                    v = kind == Kind.TICKS ? ticks(s) : Double.parseDouble(s);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(Lang.t(kind == Kind.TICKS ? "game.bad.ticks" : "game.bad.number", s));
                }
                if (Double.isNaN(v) || kind != Kind.DOUBLE && v != Math.rint(v)) throw new IllegalArgumentException(Lang.t("game.bad.integer", s));
                if (v < min || v > max) throw new IllegalArgumentException(Lang.t("game.bad.range", s, range(Lang.language())));
                return num(v);
            }
        }
    }

    private static double ticks(String s) {
        String t = s.toLowerCase(Locale.ROOT);
        int unit = switch (t.isEmpty() ? ' ' : t.charAt(t.length() - 1)) {
            case 't' -> 1;
            case 's' -> 20;
            case 'm' -> 20 * 60;
            case 'h' -> 20 * 60 * 60;
            case 'd' -> 20 * 60 * 60 * 24;
            default -> 0;
        };
        return unit == 0 ? Double.parseDouble(t) : Double.parseDouble(t.substring(0, t.length() - 1).strip()) * unit;
    }

    @Override public String toString() { return path(); }

    /** 키 만들기({@link GameKeys} 안에서만 쓴다). */
    static final class Builder {
        final GameGroup group;
        final String name;
        final Kind kind;
        final Object def;
        double min = Integer.MIN_VALUE, max = Integer.MAX_VALUE;
        List<String> choices = List.of();
        TypeScope scope;
        IntFunction<Object> typeDefault;
        boolean typedOnly, live = true;
        String legacy, legacyTyped, legacyWorlds, help;

        Builder(GameGroup group, String name, Kind kind, Object def) {
            this.group = group;
            this.name = name;
            this.kind = kind;
            this.def = def;
            if (kind == Kind.DOUBLE) max = Double.MAX_VALUE;
        }

        Builder range(double lo, double hi) { min = lo; max = hi; return this; }

        Builder atLeast(double lo) { min = lo; return this; }

        Builder choices(String... c) { choices = List.of(c); return this; }

        /** 묶음의 종류별 칸에서도 정할 수 있다. */
        Builder by(TypeScope s) { scope = s; return this; }

        /** 종류별 칸에만 적는다. */
        Builder onlyBy(TypeScope s) { scope = s; typedOnly = true; return this; }

        /** 종류마다 다른 기본값. */
        Builder typeDefault(IntFunction<Object> f) { typeDefault = f; return this; }

        /** 다시 켜야 적용된다. */
        Builder restart() { live = false; return this; }

        /** furnace.properties 의 같은 뜻 키(계속 읽는다). */
        Builder legacy(String key) { legacy = key; return this; }

        /** furnace.properties 의 "<접두><월드 이름>"(default = 나머지 월드) 키. 시야·시뮬레이션 거리에만 — 2~32 밖은 알리고 잘라 읽는다. */
        Builder legacyWorlds(String prefix) { legacyWorlds = prefix; return this; }

        /** furnace.properties 의 "<접두><종류>" 키. */
        Builder legacyTyped(String prefix) { legacyTyped = prefix; return this; }

        /** 설명 문구가 이미 있으면 그 키(furnace.properties 에서 온 설정). */
        Builder help(String langKey) { help = langKey; return this; }

        GameKey add() { return GameKeys.add(this); }
    }
}
