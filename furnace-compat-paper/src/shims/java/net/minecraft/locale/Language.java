package net.minecraft.locale;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/**
 * 번역 글의 출처(Mojang 이름 shim, 12-22). 처음에는 서버의 en_us 글이고, {@link #inject} 로 바꾸면 NMS 글({@code TranslatableContents})이 그 언어로 풀린다.
 * JSON 읽기(loadFromJson)는 Paper 몸통 그대로다.
 */
class Language {

    public static final String DEFAULT = "en_us";

    private static volatile Language instance = new org.domi.furnace.compat.nms.NmsLanguage();

    public Language() {}

    public static Language getInstance() { return instance; }

    public static void inject(Language language) { instance = language; }

    public String getOrDefault(String key) { return getOrDefault(key, key); }

    public abstract String getOrDefault(String key, String fallback);

    public abstract boolean has(String key);

    public abstract boolean isDefaultRightToLeft();

    public abstract FormattedCharSequence getVisualOrder(FormattedText text);
}
