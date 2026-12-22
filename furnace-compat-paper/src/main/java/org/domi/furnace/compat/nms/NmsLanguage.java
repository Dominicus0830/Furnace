package org.domi.furnace.compat.nms;

import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import org.domi.furnace.api.text.Translators;

/** 바닐라 Language.loadDefault 가 만드는 언어: 서버의 en_us 글. 바닐라처럼 %d·%.2f 꼴 자리는 %s 로 고쳐 준다. */
public final class NmsLanguage extends Language {

    private static final Pattern UNSUPPORTED_FORMAT = Pattern.compile("%(\\d+\\$)?[\\d.]*[df]");

    @Override
    public String getOrDefault(String key, String fallback) {
        String text = Translators.translate(key, Translators.SERVER_LOCALE);
        if (text == null) return fallback;
        return text.indexOf('%') < 0 ? text : UNSUPPORTED_FORMAT.matcher(text).replaceAll("%$1s");
    }

    @Override
    public boolean has(String key) { return Translators.translate(key, Translators.SERVER_LOCALE) != null; }

    @Override
    public boolean isDefaultRightToLeft() { return false; }

    @Override
    public FormattedCharSequence getVisualOrder(FormattedText text) {
        return sink -> text.visit((style, s) -> StringDecomposer.iterateFormatted(s, style, sink) ? Optional.empty() : FormattedText.STOP_ITERATION, Style.EMPTY).isPresent();
    }
}
