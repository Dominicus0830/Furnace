// 이름 고르기: 정확한 이름 > 별표가 든 모양(글자가 많이 정해진 쪽) > "#묶음". 월드 이름과 종류 이름이 같은 규칙을 쓴다.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** specificity: 클수록 좁다(이긴다). */
record Selector(String text, Mode mode, int specificity) {

    enum Mode { EXACT, WILDCARD, GROUP }

    /** 월드 이름은 대소문자까지 그대로 본다. */
    static Selector world(String text) {
        return text.indexOf('*') >= 0 ? new Selector(text, Mode.WILDCARD, literals(text)) : new Selector(text, Mode.EXACT, Integer.MAX_VALUE);
    }

    /** 종류 이름: 소문자로, 이름 공간이 없으면 minecraft: 를 붙인다(몹 묶음 칸은 이름 공간이 없다). */
    static Selector type(TypeScope scope, String raw) {
        String t = raw.strip().toLowerCase(Locale.ROOT);
        if (t.startsWith("#")) return new Selector(t, Mode.GROUP, -1);
        if (scope != TypeScope.CATEGORY && t.indexOf(':') < 0) t = "minecraft:" + t;
        return t.indexOf('*') >= 0 ? new Selector(t, Mode.WILDCARD, literals(t)) : new Selector(t, Mode.EXACT, Integer.MAX_VALUE);
    }

    private static int literals(String t) {
        int n = 0;
        for (int i = 0; i < t.length(); i++) if (t.charAt(i) != '*') n++;
        return n;
    }

    boolean matches(String name) {
        return switch (mode) {
            case EXACT -> text.equals(name);
            case WILDCARD -> glob(text, name);
            case GROUP -> false;
        };
    }

    boolean matchesType(TypeScope scope, int id, String name) {
        return mode == Mode.GROUP ? text.substring(1).equals(scope.groupOf(id)) : matches(name);
    }

    /** 이 고르기가 가리키는 번호들. */
    List<Integer> ids(TypeScope scope) {
        List<Integer> out = new ArrayList<>();
        for (int id = 0; ; id++) {
            String n = scope.nameOf(id);
            if (n == null) return out;
            if (matchesType(scope, id, n)) out.add(id);
        }
    }

    /** '*' 만 있는 모양 맞추기(되돌아가는 자리를 하나만 기억하므로 길이에 비례한다). */
    static boolean glob(String pattern, String s) {
        int p = 0, i = 0, star = -1, mark = 0;
        while (i < s.length()) {
            if (p < pattern.length() && pattern.charAt(p) == '*') {
                star = p++;
                mark = i;
            } else if (p < pattern.length() && pattern.charAt(p) == s.charAt(i)) {
                p++;
                i++;
            } else if (star >= 0) {
                p = star + 1;
                i = ++mark;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }

    /** 사람에게 보일 꼴(minecraft: 는 뗀다). */
    String shown() { return text.startsWith("minecraft:") ? text.substring(10) : text; }
}
