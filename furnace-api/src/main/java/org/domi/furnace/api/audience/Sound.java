// 플레이어에게 들려줄 소리. 소리 이름(리소스 id)·분류·크기·높이로 이루어진다.
// 분류는 클라이언트 음량 슬라이더가 따르는 묶음이다.
package org.domi.furnace.api.audience;

import java.util.Objects;

public record Sound(String key, Source source, float volume, float pitch) {

    /** 바닐라 SoundSource(선언 순서 = 네트워크 번호). */
    public enum Source { MASTER, MUSIC, RECORD, WEATHER, BLOCK, HOSTILE, NEUTRAL, PLAYER, AMBIENT, VOICE, UI }

    public Sound {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(source, "source");
        if (!isValidKey(key)) throw new IllegalArgumentException("invalid sound name: " + key);
        if (!(volume >= 0.0F) || Float.isInfinite(volume)) throw new IllegalArgumentException("volume must be at least 0: " + volume);
        if (!(pitch >= 0.0F && pitch <= 2.0F)) throw new IllegalArgumentException("pitch must be 0~2: " + pitch);
    }

    /** 바닐라 클라이언트가 소리 이름을 읽는 길이 상한(readUtf(32767), 생략한 minecraft: 를 붙인 뒤). */
    private static final int MAX_KEY_LENGTH = 32767;

    /**
     * 리소스 id 로 쓸 수 있는 이름인가(바닐라 ResourceLocation 규칙: 소문자·숫자·_ . - 와 경로의 /, 이름공간은 생략 가능).
     * 생략한 이름공간 minecraft: 을 붙여 32767 자를 넘으면 안 된다(넘으면 클라이언트가 접속을 끊는다).
     */
    public static boolean isValidKey(String key) {
        if (key == null) return false;
        int len = key.length() + (key.indexOf(':') < 0 ? "minecraft:".length() : 0);
        if (len > MAX_KEY_LENGTH) return false;
        int colon = key.indexOf(':');
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '.' || c == '-' || c == '/' && i > colon || i == colon && i > 0;
            if (!ok) return false;
        }
        return key.length() > colon + 1;
    }

    /** 크기 1, 높이 1. */
    public static Sound sound(String key, Source source) { return new Sound(key, source, 1.0F, 1.0F); }

    public static Sound sound(String key, Source source, float volume, float pitch) { return new Sound(key, source, volume, pitch); }
}
