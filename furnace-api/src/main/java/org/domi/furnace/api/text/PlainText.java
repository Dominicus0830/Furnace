// 평문 렌더링(바닐라 Component.getString): 번역은 Translators, 선택자와 키 바인딩은 적힌 글자 그대로, 점수·NBT 는 해석 전이라 빈 문자열.
package org.domi.furnace.api.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class PlainText {

    private PlainText() {}

    static void append(Text t, StringBuilder sb, Locale locale) {
        switch (t.content()) {
            case Content.Literal l -> sb.append(l.text());
            case Content.Translatable tr -> {
                List<String> args = new ArrayList<>(tr.args().size());
                for (Object a : tr.args()) {
                    if (a instanceof Text at) {
                        StringBuilder s = new StringBuilder();
                        append(at, s, locale);
                        args.add(s.toString());
                    } else {
                        args.add(String.valueOf(a));
                    }
                }
                sb.append(Translators.format(tr.key(), tr.fallback(), args, locale));
            }
            // 서버의 KeybindResolver 기본값은 키 이름을 글자로 돌려준다(번역은 클라이언트만 한다).
            case Content.Keybind k -> sb.append(k.keybind());
            case Content.Score s -> { }
            case Content.Selector s -> sb.append(s.pattern());
            case Content.Nbt n -> { }
            case Content.Sprite sp -> sb.append(sp.description());
            case Content.PlayerHead ph -> sb.append(ph.description());
        }
        for (Text c : t.children()) append(c, sb, locale);
    }
}
