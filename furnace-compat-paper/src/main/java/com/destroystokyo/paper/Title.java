package com.destroystokyo.paper;

import java.util.Collection;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Paper 의 낡은 제목 묶음(BungeeCord 글). 몸통·문구·기본 시간(20·200·20 틱)은 Paper API 와 같다. */
@Deprecated
public final class Title {

    public static final int DEFAULT_FADE_IN = 20;
    public static final int DEFAULT_STAY = 200;
    public static final int DEFAULT_FADE_OUT = 20;

    private final BaseComponent[] title;
    private final BaseComponent[] subtitle;
    private final int fadeIn;
    private final int stay;
    private final int fadeOut;

    public Title(BaseComponent title) { this(title, null); }

    public Title(BaseComponent[] title) { this(title, null); }

    public Title(String title) { this(title, null); }

    public Title(BaseComponent title, BaseComponent subtitle) { this(title, subtitle, DEFAULT_FADE_IN, DEFAULT_STAY, DEFAULT_FADE_OUT); }

    public Title(BaseComponent[] title, BaseComponent[] subtitle) { this(title, subtitle, DEFAULT_FADE_IN, DEFAULT_STAY, DEFAULT_FADE_OUT); }

    public Title(String title, String subtitle) { this(title, subtitle, DEFAULT_FADE_IN, DEFAULT_STAY, DEFAULT_FADE_OUT); }

    public Title(BaseComponent title, BaseComponent subtitle, int fadeIn, int stay, int fadeOut) {
        this(new BaseComponent[] {notNull(title, "title")}, subtitle == null ? null : new BaseComponent[] {subtitle}, fadeIn, stay, fadeOut);
    }

    public Title(BaseComponent[] title, BaseComponent[] subtitle, int fadeIn, int stay, int fadeOut) {
        nonNegative(fadeIn, "Negative fadeIn: %s");
        nonNegative(stay, "Negative stay: %s");
        nonNegative(fadeOut, "Negative fadeOut: %s");
        this.title = notNull(title, "title");
        this.subtitle = subtitle;
        this.fadeIn = fadeIn;
        this.stay = stay;
        this.fadeOut = fadeOut;
    }

    public Title(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        this(TextComponent.fromLegacyText(notNull(title, "title")), subtitle == null ? null : TextComponent.fromLegacyText(subtitle), fadeIn, stay, fadeOut);
    }

    public BaseComponent[] getTitle() { return title; }

    public BaseComponent[] getSubtitle() { return subtitle; }

    public int getFadeIn() { return fadeIn; }

    public int getStay() { return stay; }

    public int getFadeOut() { return fadeOut; }

    public void send(Player player) { player.sendTitle(this); }

    public void send(Collection<? extends Player> players) {
        for (Player p : players) p.sendTitle(this);
    }

    public void send(Player[] players) {
        for (Player p : players) p.sendTitle(this);
    }

    public void broadcast() { send(Bukkit.getOnlinePlayers()); }

    public static Builder builder() { return new Builder(); }

    /** Guava Preconditions.checkNotNull 과 같은 예외(NullPointerException, 문구 그대로). */
    private static <T> T notNull(T v, String message) {
        if (v == null) throw new NullPointerException(message);
        return v;
    }

    private static void nonNegative(int v, String template) {
        if (v < 0) throw new IllegalArgumentException(template.replace("%s", String.valueOf(v)));
    }

    public static final class Builder {
        private BaseComponent[] title;
        private BaseComponent[] subtitle;
        private int fadeIn = DEFAULT_FADE_IN;
        private int stay = DEFAULT_STAY;
        private int fadeOut = DEFAULT_FADE_OUT;

        public Builder() {}

        public Builder title(BaseComponent title) { return title(new BaseComponent[] {notNull(title, "title")}); }

        public Builder title(BaseComponent[] title) {
            this.title = notNull(title, "title");
            return this;
        }

        public Builder title(String title) { return title(TextComponent.fromLegacyText(notNull(title, "title"))); }

        public Builder subtitle(BaseComponent subtitle) { return subtitle(subtitle == null ? null : new BaseComponent[] {subtitle}); }

        public Builder subtitle(BaseComponent[] subtitle) {
            this.subtitle = subtitle;
            return this;
        }

        public Builder subtitle(String subtitle) { return subtitle(subtitle == null ? null : TextComponent.fromLegacyText(subtitle)); }

        public Builder fadeIn(int fadeIn) {
            nonNegative(fadeIn, "Negative fadeIn: %s");
            this.fadeIn = fadeIn;
            return this;
        }

        public Builder stay(int stay) {
            nonNegative(stay, "Negative stay: %s");
            this.stay = stay;
            return this;
        }

        public Builder fadeOut(int fadeOut) {
            nonNegative(fadeOut, "Negative fadeOut: %s");
            this.fadeOut = fadeOut;
            return this;
        }

        public Title build() {
            if (title == null) throw new IllegalStateException("Title not specified");
            return new Title(title, subtitle, fadeIn, stay, fadeOut);
        }
    }
}
